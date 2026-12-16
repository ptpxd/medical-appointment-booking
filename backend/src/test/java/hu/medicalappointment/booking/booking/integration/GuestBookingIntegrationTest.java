package hu.medicalappointment.booking.booking.integration;

import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.application.PendingBookingExpiry;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutboxDispatcher;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.application.NotificationInbox;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "spring.datasource.hikari.maximum-pool-size=20",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class GuestBookingIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 private static final Pattern LINK = Pattern.compile("https://booking\\.example\\.test(/bookings/\\w+)\\?id=([0-9a-f-]+)&token=([\\w-]+)");

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired GuestBookingService guestBookings;
 @Autowired EmailOutboxDispatcher emailDispatcher;
 @Autowired PendingBookingExpiry expiry;
 @Autowired EmailLinkSigner links;
 @Autowired NotificationInbox notifications;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID profile, service, slot;

 @BeforeEach
 void publishedProviderWithOpenSlot() {
  UUID owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  service = UUID.randomUUID();
  slot = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Teszt','4024 Debrecen, Piac utca 1.')", profile, owner);
  UUID category = jdbc.queryForObject("SELECT id FROM service_category WHERE predefined LIMIT 1", UUID.class);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Kontroll',30,'ACTIVE',?)", service, profile, category);
  slot = openSlot(1);
 }

 UUID openSlot(int daysAhead) {
  UUID id = UUID.randomUUID();
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,date_trunc('minute', now()) + make_interval(days => ?),"
      + "date_trunc('minute', now()) + make_interval(days => ?, mins => 30),'OPEN')",
      id, profile, service, daysAhead, daysAhead);
  return id;
 }

 String slotStatus(UUID id) { return jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, id); }
 String bookingStatus(UUID id) { return jdbc.queryForObject("SELECT status FROM booking WHERE id=?", String.class, id); }
 int events(String type, UUID booking) {
  return jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type=? AND payload->>'bookingId'=?", Integer.class, type, booking.toString());
 }

 /** Kiküldi a sorban álló leveleket, és visszaadja az utolsó levél törzsét. */
 String deliverLastMailTo(String recipient) throws Exception {
  clearInvocations(mail);
  emailDispatcher.dispatch();
  var body = ArgumentCaptor.forClass(String.class);
  verify(mail, org.mockito.Mockito.atLeastOnce()).send(any(), eq(recipient), anyString(), body.capture());
  return body.getValue();
 }

 @Test
 void anonymousVisitorRequestsConfirmsManagesAndCancels() throws Exception {
  mvc.perform(post("/bookings").with(csrf()).param("availabilitySlotId", slot.toString())
          .param("idempotencyKey", UUID.randomUUID().toString()).param("guestName", "Teszt Elek")
          .param("guestEmail", " Elek@Example.test ").param("privacyAccepted", "true"))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/bookings/requested"));
  UUID booking = jdbc.queryForObject("SELECT id FROM booking WHERE availability_slot_id=?", UUID.class, slot);
  assertThat(bookingStatus(booking)).isEqualTo("PENDING_CONFIRMATION");
  assertThat(slotStatus(slot)).isEqualTo("BOOKED");
  assertThat(events("BookingConfirmed", booking)).isZero();
  assertThat(jdbc.queryForObject("SELECT guest_email FROM booking WHERE id=?", String.class, booking)).isEqualTo("elek@example.test");

  String confirmMail = deliverLastMailTo("elek@example.test");
  assertThat(confirmMail).contains("Dr. Teszt", "Kontroll", "Teszt Elek");
  var confirmLink = LINK.matcher(confirmMail);
  assertThat(confirmLink.find()).isTrue();
  assertThat(confirmLink.group(1)).isEqualTo("/bookings/confirm");
  String confirmToken = confirmLink.group(3);

  // A hivatkozás megnyitása még nem erősít meg (a levelezők előnézete miatt).
  mvc.perform(get("/bookings/confirm").param("id", booking.toString()).param("token", confirmToken))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Foglalás megerősítése")));
  assertThat(bookingStatus(booking)).isEqualTo("PENDING_CONFIRMATION");
  // A megerősítő token nem használható kezelésre.
  mvc.perform(get("/bookings/manage").param("id", booking.toString()).param("token", confirmToken))
      .andExpect(status().isNotFound());

  mvc.perform(post("/bookings/confirm").with(csrf()).param("id", booking.toString()).param("token", confirmToken))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("/bookings/manage?id=*&token=*"));
  assertThat(bookingStatus(booking)).isEqualTo("CONFIRMED");
  assertThat(events("BookingConfirmed", booking)).isEqualTo(1);
  mvc.perform(post("/bookings/confirm").with(csrf()).param("id", booking.toString()).param("token", confirmToken))
      .andExpect(status().is3xxRedirection());
  assertThat(events("BookingConfirmed", booking)).isEqualTo(1);

  String manageMail = deliverLastMailTo("elek@example.test");
  var manageLink = LINK.matcher(manageMail);
  assertThat(manageLink.find()).isTrue();
  assertThat(manageLink.group(1)).isEqualTo("/bookings/manage");
  String manageToken = manageLink.group(3);
  mvc.perform(get("/bookings/manage").param("id", booking.toString()).param("token", manageToken))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Teszt Elek")))
      .andExpect(content().string(containsString("Megerősítve")));
  mvc.perform(get("/bookings/manage").param("id", booking.toString()).param("token", manageToken + "x"))
      .andExpect(status().isNotFound());

  mvc.perform(post("/bookings/manage/cancel").with(csrf()).param("id", booking.toString()).param("token", manageToken))
      .andExpect(status().is3xxRedirection());
  assertThat(bookingStatus(booking)).isEqualTo("CANCELLED");
  assertThat(slotStatus(slot)).isEqualTo("OPEN");
  assertThat(events("BookingCancelled", booking)).isEqualTo(1);
 }

 @Test
 void sameRequestIsIdempotentAndPendingRequestsAreLimitedPerEmail() {
  UUID key = UUID.randomUUID();
  var first = guestBookings.request(slot, key, "Anna", "anna@example.test", true);
  assertThat(guestBookings.request(slot, key, "Anna", "anna@example.test", true).getId()).isEqualTo(first.getId());
  UUID other = openSlot(2);
  assertThatThrownBy(() -> guestBookings.request(other, key, "Anna", "anna@example.test", true))
      .isInstanceOf(CreateBookingService.ConflictException.class);
  guestBookings.request(other, UUID.randomUUID(), "Anna", "anna@example.test", true);
  guestBookings.request(openSlot(3), UUID.randomUUID(), "Anna", "anna@example.test", true);
  assertThatThrownBy(() -> guestBookings.request(openSlot(4), UUID.randomUUID(), "Anna", "anna@example.test", true))
      .isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> guestBookings.request(openSlot(5), UUID.randomUUID(), "Béla", "nem-email", true))
      .isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> guestBookings.request(openSlot(6), UUID.randomUUID(), "Béla", "bela@example.test", false))
      .isInstanceOf(GuestBookingService.InvalidRequestException.class);
 }

 @Test
 void unconfirmedBookingExpiresAndCannotBeConfirmedLater() {
  var booking = guestBookings.request(slot, UUID.randomUUID(), "Cecil", "cecil@example.test", true);
  expiry.expireOverdue();
  assertThat(bookingStatus(booking.getId())).isEqualTo("PENDING_CONFIRMATION");
  jdbc.update("UPDATE booking SET confirmation_expires_at = now() - interval '1 minute' WHERE id=?", booking.getId());
  expiry.expireOverdue();
  assertThat(bookingStatus(booking.getId())).isEqualTo("EXPIRED");
  assertThat(slotStatus(slot)).isEqualTo("OPEN");
  String token = links.token(EmailLinkSigner.Purpose.BOOKING_CONFIRM, booking.getId());
  assertThatThrownBy(() -> guestBookings.confirm(booking.getId(), token))
      .isInstanceOf(GuestBookingService.ConfirmationFailedException.class);
  assertThat(events("BookingConfirmed", booking.getId())).isZero();
  // Lejárt foglalás megerősítő levele már nem megy ki.
  emailDispatcher.dispatch();
  assertThat(jdbc.queryForObject("SELECT status FROM email_outbox WHERE reference_id=?", String.class, booking.getId()))
      .isEqualTo("DISCARDED");
 }

 @Test
 void concurrentRequestsForOneSlotLeaveExactlyOneBooking() throws Exception {
  var start = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(16)) {
   var results = IntStream.range(0, 100).mapToObj(index -> executor.submit(() -> {
    start.await();
    try {
     guestBookings.request(slot, UUID.randomUUID(), "Vendég " + index, "guest" + index + "@example.test", true);
     return true;
    } catch (CreateBookingService.ConflictException | org.springframework.dao.DataIntegrityViolationException expected) {
     return false;
    }
   })).toList();
   start.countDown();
   int successes = 0;
   for (var result : results) if (result.get(60, TimeUnit.SECONDS)) successes++;
   assertThat(successes).isEqualTo(1);
  }
  assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE availability_slot_id=? AND status IN ('PENDING_CONFIRMATION','CONFIRMED')",
      Integer.class, slot)).isEqualTo(1);
 }

 @Test
 void manageLinkRequestOnlySendsForExistingBookingsAndGuestGetsNotifications() {
  guestBookings.requestManageLinks("nobody@example.test");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient_email='nobody@example.test'", Integer.class)).isZero();

  var booking = guestBookings.request(slot, UUID.randomUUID(), "Dóra", "dora@example.test", true);
  guestBookings.confirm(booking.getId(), links.token(EmailLinkSigner.Purpose.BOOKING_CONFIRM, booking.getId()));
  guestBookings.requestManageLinks("DORA@example.test");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient_email='dora@example.test' AND kind='BOOKING_LIST'",
      Integer.class)).isEqualTo(1);

  UUID confirmed = UUID.randomUUID(), cancelled = UUID.randomUUID();
  notifications.record(confirmed, booking.getId(), "BookingConfirmed");
  // A vendég megerősítéskor visszaigazoló levelet kap, ezért ott csak a szolgáltató kap értesítést.
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND recipient_email IS NOT NULL",
      Integer.class, confirmed)).isZero();
  notifications.record(cancelled, booking.getId(), "BookingCancelled");
  notifications.record(cancelled, booking.getId(), "BookingCancelled");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND recipient_email='dora@example.test'",
      Integer.class, cancelled)).isEqualTo(1);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=?", Integer.class, cancelled)).isEqualTo(2);
 }
}
