package hu.medicalappointment.booking.booking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.application.RescheduleBookingService;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutboxDispatcher;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.application.NotificationInbox;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationEventHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

/** Időpont-módosítás: oszthatatlanság, elutasítások, párhuzamosság, értesítés (spec 009, US2). */
@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "spring.datasource.hikari.maximum-pool-size=30",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class BookingRescheduleIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @Autowired GuestBookingService guestBookings;
 @Autowired RescheduleBookingService rescheduling;
 @Autowired CancelProviderBookingService cancellation;
 @Autowired EmailLinkSigner links;
 @Autowired EmailOutboxDispatcher emailDispatcher;
 @Autowired NotificationInbox notifications;
 @Autowired RecommendationEventHandler recommendations;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID owner, profile, service;
 int day = 1;
 int guest = 0;

 @BeforeEach
 void publishedProvider() {
  owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Módosító','4024 Debrecen, Piac utca 1.')", profile, owner);
  service = serviceOf(profile, "Kontroll");
 }

 UUID serviceOf(UUID providerId, String name) {
  UUID id = UUID.randomUUID();
  UUID category = jdbc.queryForObject("SELECT id FROM service_category WHERE predefined LIMIT 1", UUID.class);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,?,30,'ACTIVE',?)",
      id, providerId, name, category);
  return id;
 }

 /** Minden hívás új, nem átfedő jövőbeli időpontot ad (napi egy). */
 UUID openSlot() { return openSlot(profile, service); }

 UUID openSlot(UUID providerId, UUID serviceId) {
  UUID id = UUID.randomUUID();
  int days = day++;
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,date_trunc('minute', now()) + make_interval(days => ?),"
      + "date_trunc('minute', now()) + make_interval(days => ?, mins => 30),'OPEN')",
      id, providerId, serviceId, days, days);
  return id;
 }

 UUID confirmedBooking(UUID slotId) {
  String email = "guest" + (guest++) + "-" + UUID.randomUUID() + "@example.test";
  var booking = guestBookings.request(slotId, UUID.randomUUID(), "Vendég", email, true);
  guestBookings.confirm(booking.getId(), links.token(EmailLinkSigner.Purpose.BOOKING_CONFIRM, booking.getId()));
  return booking.getId();
 }

 String slotStatus(UUID id) { return jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, id); }
 UUID bookingSlot(UUID id) { return jdbc.queryForObject("SELECT availability_slot_id FROM booking WHERE id=?", UUID.class, id); }
 String bookingStatus(UUID id) { return jdbc.queryForObject("SELECT status FROM booking WHERE id=?", String.class, id); }

 /** Minden aktív foglalás slotja foglalt, és minden foglalt slothoz pontosan egy aktív foglalás tartozik. */
 void assertSlotBookingInvariant() {
  assertThat(jdbc.queryForObject("""
      SELECT count(*) FROM booking b JOIN availability_slot s ON s.id = b.availability_slot_id
      WHERE b.status IN ('PENDING_CONFIRMATION','CONFIRMED') AND s.status <> 'BOOKED' AND b.provider_profile_id = ?
      """, Integer.class, profile)).isZero();
  assertThat(jdbc.queryForObject("""
      SELECT count(*) FROM availability_slot s WHERE s.status = 'BOOKED' AND s.provider_profile_id = ?
        AND (SELECT count(*) FROM booking b WHERE b.availability_slot_id = s.id
             AND b.status IN ('PENDING_CONFIRMATION','CONFIRMED')) <> 1
      """, Integer.class, profile)).isZero();
 }

 @Test
 void rescheduleMovesBookingAtomicallyAndNotifies() throws Exception {
  UUID oldSlot = openSlot(), newSlot = openSlot();
  UUID booking = confirmedBooking(oldSlot);
  String manageToken = links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, booking);
  var oldStart = jdbc.queryForObject("SELECT starts_at FROM booking WHERE id=?", java.time.OffsetDateTime.class, booking);

  JsonNode view = json.readTree(mvc.perform(post("/api/guest-bookings/" + booking + "/reschedule")
          .header("X-Link-Token", manageToken).contentType(MediaType.APPLICATION_JSON)
          .content("{\"availabilitySlotId\":\"" + newSlot + "\"}"))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
  assertThat(view.path("status").asText()).isEqualTo("CONFIRMED");
  assertThat(view.path("previousStartsAt").isNull()).isFalse();
  assertThat(view.path("reschedulable").asBoolean()).isTrue();

  assertThat(bookingSlot(booking)).isEqualTo(newSlot);
  assertThat(slotStatus(oldSlot)).isEqualTo("OPEN");
  assertThat(slotStatus(newSlot)).isEqualTo("BOOKED");
  assertThat(jdbc.queryForObject("SELECT previous_starts_at FROM booking WHERE id=?", java.time.OffsetDateTime.class, booking))
      .isEqualTo(oldStart);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingRescheduled' AND payload->>'bookingId'=? AND payload->>'previousSlotId'=?",
      Integer.class, booking.toString(), oldSlot.toString())).isEqualTo(1);
  assertSlotBookingInvariant();

  // A kezelő jelsor továbbra is érvényes, és az új időpontot mutatja.
  mvc.perform(get("/api/guest-bookings/" + booking).header("X-Link-Token", manageToken))
      .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));

  String recipient = jdbc.queryForObject("SELECT guest_email FROM booking WHERE id=?", String.class, booking);
  // A közös adatbázisban más tesztek levelei is várakozhatnak; a kézbesítő egyszerre csak néhányat küld.
  jdbc.update("UPDATE email_outbox SET status='SENT' WHERE status='PENDING' AND NOT (kind='BOOKING_RESCHEDULED' AND reference_id=?)", booking);
  clearInvocations(mail);
  emailDispatcher.dispatch();
  var subject = ArgumentCaptor.forClass(String.class);
  var body = ArgumentCaptor.forClass(String.class);
  verify(mail, atLeastOnce()).send(any(), eq(recipient), subject.capture(), body.capture());
  assertThat(subject.getAllValues()).contains("Időpontja módosult");
  String text = body.getAllValues().get(subject.getAllValues().indexOf("Időpontja módosult"));
  assertThat(text).contains("Korábbi időpont:", "Dr. Módosító", "Kontroll", "/bookings/manage?id=" + booking);

  // Értesítés: a szolgáltató kap, a vendég nem (ő a levélsorból kapta); az ajánlási vetület elfogadja az eseményt.
  UUID event = UUID.randomUUID();
  notifications.record(event, booking, "BookingRescheduled");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND recipient_user_id=?", Integer.class, event, owner)).isEqualTo(1);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE event_id=? AND recipient_email IS NOT NULL", Integer.class, event)).isZero();
  assertThat(recommendations.handle(UUID.randomUUID(), booking, "BookingRescheduled")).isTrue();
 }

 @Test
 void rejectedReschedulesChangeNothing() throws Exception {
  UUID current = openSlot();
  UUID booking = confirmedBooking(current);
  UUID taken = openSlot();
  confirmedBooking(taken);
  UUID free = openSlot();
  UUID otherService = openSlot(profile, serviceOf(profile, "Másik"));
  UUID otherOwner = UUID.randomUUID(), otherProfile = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", otherOwner, otherOwner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Más','Cím')", otherProfile, otherOwner);
  UUID otherProvider = openSlot(otherProfile, serviceOf(otherProfile, "Kontroll"));
  UUID closed = openSlot();
  jdbc.update("UPDATE availability_slot SET status='CLOSED' WHERE id=?", closed);
  UUID past = UUID.randomUUID();
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,now() - interval '3 days', now() - interval '3 days' + interval '30 minutes','OPEN')", past, profile, service);

  var conflict = org.assertj.core.api.Assertions.catchThrowableOfType(CreateBookingService.ConflictException.class,
      () -> rescheduling.reschedule(booking, taken));
  assertThat(conflict.getAlternatives()).extracting(slot -> slot.getId()).contains(free).doesNotContain(current, taken, closed, past);
  assertThat(conflict.getAlternatives()).hasSizeLessThanOrEqualTo(5);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, closed)).isInstanceOf(CreateBookingService.ConflictException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, past)).isInstanceOf(CreateBookingService.ConflictException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, otherService)).isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, otherProvider)).isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, current)).isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, UUID.randomUUID())).isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, null)).isInstanceOf(GuestBookingService.InvalidRequestException.class);
  assertThat(bookingSlot(booking)).isEqualTo(current);
  assertThat(slotStatus(current)).isEqualTo("BOOKED");
  assertThat(slotStatus(free)).isEqualTo("OPEN");

  // Függő és lemondott foglalás nem módosítható.
  var pending = guestBookings.request(openSlot(), UUID.randomUUID(), "Függő", "pending@example.test", true);
  assertThatThrownBy(() -> rescheduling.reschedule(pending.getId(), free)).isInstanceOf(RescheduleBookingService.NotReschedulableException.class);
  cancellation.cancelForGuest(booking);
  assertThatThrownBy(() -> rescheduling.reschedule(booking, free)).isInstanceOf(RescheduleBookingService.NotReschedulableException.class);
  assertThat(slotStatus(free)).isEqualTo("OPEN");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingRescheduled' AND payload->>'bookingId'=?",
      Integer.class, booking.toString())).isZero();
  assertSlotBookingInvariant();

  // API: ütközés alternatívákkal, problem+json.
  UUID other = confirmedBooking(openSlot());
  mvc.perform(post("/api/guest-bookings/" + other + "/reschedule")
          .header("X-Link-Token", links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, other))
          .contentType(MediaType.APPLICATION_JSON).content("{\"availabilitySlotId\":\"" + taken + "\"}"))
      .andExpect(status().isConflict())
      .andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:conflict"))
      .andExpect(jsonPath("$.alternatives").isArray());
  mvc.perform(post("/api/guest-bookings/" + other + "/reschedule")
          .header("X-Link-Token", links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, other))
          .contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.errors[0].field").value("availabilitySlotId"));
 }

 @Test
 void concurrentReschedulesAndNewBookingsForOneSlotLeaveExactlyOneWinner() throws Exception {
  UUID target = openSlot();
  List<UUID> movers = new ArrayList<>();
  for (int i = 0; i < 25; i++) movers.add(confirmedBooking(openSlot()));
  List<UUID> originalSlots = movers.stream().map(this::bookingSlot).toList();
  List<Callable<Boolean>> tasks = new ArrayList<>();
  for (UUID mover : movers) tasks.add(() -> { rescheduling.reschedule(mover, target); return true; });
  for (int i = 0; i < 25; i++) {
   int index = i;
   tasks.add(() -> { guestBookings.request(target, UUID.randomUUID(), "Új " + index, "new" + index + "-" + UUID.randomUUID() + "@example.test", true); return true; });
  }
  var start = new CountDownLatch(1);
  int successes = 0;
  try (var executor = Executors.newFixedThreadPool(25)) {
   var futures = tasks.stream().map(task -> executor.submit(() -> {
    start.await();
    try {
     return task.call();
    } catch (CreateBookingService.ConflictException expected) {
     return false;
    }
   })).toList();
   start.countDown();
   for (var future : futures) if (future.get(60, TimeUnit.SECONDS)) successes++;
  }
  assertThat(successes).isEqualTo(1);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE availability_slot_id=? AND status IN ('PENDING_CONFIRMATION','CONFIRMED')",
      Integer.class, target)).isEqualTo(1);
  int moved = 0;
  for (int i = 0; i < movers.size(); i++) {
   UUID slotNow = bookingSlot(movers.get(i));
   if (slotNow.equals(target)) { moved++; continue; }
   assertThat(slotNow).isEqualTo(originalSlots.get(i));
   assertThat(slotStatus(originalSlots.get(i))).isEqualTo("BOOKED");
   assertThat(bookingStatus(movers.get(i))).isEqualTo("CONFIRMED");
  }
  assertThat(moved).isLessThanOrEqualTo(1);
  assertSlotBookingInvariant();
 }

 @Test
 void crossingReschedulesDoNotDeadlockAndRescheduleRacesWithCancel() throws Exception {
  for (int round = 0; round < 10; round++) {
   UUID a = openSlot(), b = openSlot();
   UUID first = confirmedBooking(a), second = confirmedBooking(b);
   var start = new CountDownLatch(1);
   try (var executor = Executors.newFixedThreadPool(2)) {
    var one = executor.submit(() -> { start.await(); return attempt(() -> rescheduling.reschedule(first, b)); });
    var two = executor.submit(() -> { start.await(); return attempt(() -> rescheduling.reschedule(second, a)); });
    start.countDown();
    // Mindkét cél foglalt: egyik sem sikerülhet, de holtpont (zárolási hiba) sem lehet.
    assertThat(one.get(30, TimeUnit.SECONDS)).isFalse();
    assertThat(two.get(30, TimeUnit.SECONDS)).isFalse();
   }
   assertThat(bookingSlot(first)).isEqualTo(a);
   assertThat(bookingSlot(second)).isEqualTo(b);

   UUID free = openSlot();
   var go = new CountDownLatch(1);
   try (var executor = Executors.newFixedThreadPool(2)) {
    var move = executor.submit(() -> { go.await(); return attempt(() -> rescheduling.reschedule(first, free)); });
    var cancel = executor.submit(() -> { go.await(); return attempt(() -> cancellation.cancelForGuest(first)); });
    go.countDown();
    move.get(30, TimeUnit.SECONDS);
    assertThat(cancel.get(30, TimeUnit.SECONDS)).isTrue();
   }
   assertThat(bookingStatus(first)).isEqualTo("CANCELLED");
   assertThat(slotStatus(a)).isEqualTo("OPEN");
   assertThat(slotStatus(free)).isEqualTo("OPEN");
   assertSlotBookingInvariant();
  }
 }

 /** Igaz, ha a művelet sikerült; hamis üzleti elutasításnál. Minden más hiba (pl. holtpont) a tesztet bukja. */
 private boolean attempt(Runnable action) {
  try {
   action.run();
   return true;
  } catch (CreateBookingService.ConflictException | RescheduleBookingService.NotReschedulableException expected) {
   return false;
  }
 }

 @Test
 void managePageOffersAndPerformsReschedule() throws Exception {
  UUID current = openSlot(), next = openSlot();
  UUID booking = confirmedBooking(current);
  String token = links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, booking);
  mvc.perform(get("/bookings/manage").param("id", booking.toString()).param("token", token))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Időpont módosítása")))
      .andExpect(content().string(containsString(next.toString())));
  mvc.perform(post("/bookings/manage/reschedule").with(csrf()).param("id", booking.toString()).param("token", token)
          .param("availabilitySlotId", next.toString()))
      .andExpect(status().is3xxRedirection())
      .andExpect(flash().attribute("successMessage", "Az időpontot módosítottuk. A visszaigazolást e-mailben is elküldtük."));
  assertThat(bookingSlot(booking)).isEqualTo(next);
  mvc.perform(get("/bookings/manage").param("id", booking.toString()).param("token", token))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Korábbi időpont")));

  UUID taken = openSlot();
  confirmedBooking(taken);
  mvc.perform(post("/bookings/manage/reschedule").with(csrf()).param("id", booking.toString()).param("token", token)
          .param("availabilitySlotId", taken.toString()))
      .andExpect(status().is3xxRedirection())
      .andExpect(flash().attribute("errorMessage", "Ez az időpont közben elkelt vagy már nem foglalható. Válasszon egy másikat."));
  assertThat(bookingSlot(booking)).isEqualTo(next);
  mvc.perform(post("/bookings/manage/reschedule").with(csrf()).param("id", booking.toString()).param("token", "hamis")
          .param("availabilitySlotId", current.toString()))
      .andExpect(status().isNotFound());
 }
}
