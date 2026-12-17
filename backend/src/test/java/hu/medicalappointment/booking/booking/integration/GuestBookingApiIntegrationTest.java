package hu.medicalappointment.booking.booking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutboxDispatcher;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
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
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A mobilkliens fiók nélküli foglalási útja kizárólag a gépi felületen (spec 009, US1). */
@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000",
    "booking.api.cors.allowed-origins=http://localhost:8081"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class GuestBookingApiIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 private static final Pattern CONFIRM_LINK =
     Pattern.compile("https://booking\\.example\\.test/bookings/confirm\\?id=([0-9a-f-]+)&token=([\\w-]+)");

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @Autowired EmailLinkSigner links;
 @Autowired EmailOutboxDispatcher emailDispatcher;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID profile, service, slot;

 @BeforeEach
 void publishedProviderWithOpenSlot() {
  UUID owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Api','4024 Debrecen, Piac utca 1.')", profile, owner);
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

 JsonNode body(MvcResult result) throws Exception {
  return json.readTree(result.getResponse().getContentAsByteArray());
 }

 MvcResult requestBooking(UUID slotId, UUID key, String name, String email) throws Exception {
  return mvc.perform(post("/api/guest-bookings").header("Idempotency-Key", key.toString())
      .contentType(MediaType.APPLICATION_JSON)
      .content(json.writeValueAsString(Map.of("availabilitySlotId", slotId, "guestName", name, "guestEmail", email,
          "privacyAccepted", true)))).andReturn();
 }

 String confirmTokenFromMail(String recipient) throws Exception {
  clearInvocations(mail);
  emailDispatcher.dispatch();
  var body = ArgumentCaptor.forClass(String.class);
  verify(mail, atLeastOnce()).send(any(), eq(recipient), anyString(), body.capture());
  var matcher = CONFIRM_LINK.matcher(body.getValue());
  assertThat(matcher.find()).isTrue();
  return matcher.group(2);
 }

 @Test
 void mobileClientBooksConfirmsReadsAndCancelsWithoutAccount() throws Exception {
  JsonNode services = body(mvc.perform(get("/api/providers/" + profile + "/services")).andExpect(status().isOk()).andReturn());
  assertThat(services.get(0).path("id").asText()).isEqualTo(service.toString());
  assertThat(services.get(0).path("name").asText()).isEqualTo("Kontroll");
  assertThat(services.get(0).has("providerProfileId")).isFalse();
  mvc.perform(get("/api/providers/" + profile + "/availability").param("serviceId", service.toString()))
      .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(slot.toString()));

  UUID key = UUID.randomUUID();
  MvcResult first = requestBooking(slot, key, "Teszt Elek", " Elek@Example.test ");
  assertThat(first.getResponse().getStatus()).isEqualTo(202);
  JsonNode accepted = body(first);
  UUID booking = UUID.fromString(accepted.path("bookingId").asText());
  assertThat(accepted.path("status").asText()).isEqualTo("PENDING_CONFIRMATION");
  assertThat(accepted.path("holdMinutes").asInt()).isEqualTo(30);
  assertThat(accepted.path("confirmationExpiresAt").asText()).isNotBlank();
  assertThat(slotStatus(slot)).isEqualTo("BOOKED");

  // Ugyanaz a kérés újra: ugyanaz a foglalás; ugyanaz a kulcs más tartalommal: ütközés.
  assertThat(body(requestBooking(slot, key, "Teszt Elek", "elek@example.test")).path("bookingId").asText())
      .isEqualTo(booking.toString());
  MvcResult reused = requestBooking(openSlot(2), key, "Teszt Elek", "elek@example.test");
  assertThat(reused.getResponse().getStatus()).isEqualTo(409);
  assertThat(body(reused).path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:conflict");

  String confirmToken = confirmTokenFromMail("elek@example.test");
  // A megerősítő jelsor nem használható kezelésre.
  mvc.perform(get("/api/guest-bookings/" + booking).header("X-Link-Token", confirmToken)).andExpect(status().isNotFound());

  JsonNode confirmed = body(mvc.perform(post("/api/guest-bookings/" + booking + "/confirm").header("X-Link-Token", confirmToken))
      .andExpect(status().isOk()).andReturn());
  assertThat(confirmed.at("/booking/status").asText()).isEqualTo("CONFIRMED");
  assertThat(confirmed.at("/booking/statusLabel").asText()).isEqualTo("Megerősítve");
  String manageToken = confirmed.path("manageToken").asText();
  assertThat(manageToken).isEqualTo(links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, booking));
  // Ismételt megerősítés: ugyanaz az eredmény, egy esemény.
  mvc.perform(post("/api/guest-bookings/" + booking + "/confirm").header("X-Link-Token", confirmToken)).andExpect(status().isOk());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingConfirmed' AND payload->>'bookingId'=?",
      Integer.class, booking.toString())).isEqualTo(1);

  JsonNode view = body(mvc.perform(get("/api/guest-bookings/" + booking).header("X-Link-Token", manageToken))
      .andExpect(status().isOk()).andReturn());
  assertThat(view.at("/provider/name").asText()).isEqualTo("Dr. Api");
  assertThat(view.at("/service/name").asText()).isEqualTo("Kontroll");
  assertThat(view.path("guestEmail").asText()).isEqualTo("elek@example.test");
  assertThat(view.path("cancellable").asBoolean()).isTrue();
  assertThat(view.path("reschedulable").asBoolean()).isTrue();
  assertThat(view.path("confirmationExpiresAt").isNull()).isTrue();
  assertThat(view.has("patientUserId")).isFalse();
  assertThat(view.has("payloadHash")).isFalse();
  assertThat(view.has("idempotencyKey")).isFalse();

  JsonNode cancelled = body(mvc.perform(delete("/api/guest-bookings/" + booking).header("X-Link-Token", manageToken))
      .andExpect(status().isOk()).andReturn());
  assertThat(cancelled.path("status").asText()).isEqualTo("CANCELLED");
  assertThat(cancelled.path("cancellable").asBoolean()).isFalse();
  assertThat(slotStatus(slot)).isEqualTo("OPEN");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingCancelled' AND payload->>'bookingId'=?",
      Integer.class, booking.toString())).isEqualTo(1);
  mvc.perform(delete("/api/guest-bookings/" + booking).header("X-Link-Token", manageToken))
      .andExpect(status().isConflict()).andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:conflict"));
 }

 @Test
 void forgedOrForeignTokensRevealNothing() throws Exception {
  UUID mine = UUID.fromString(body(requestBooking(slot, UUID.randomUUID(), "Anna", "anna@example.test")).path("bookingId").asText());
  UUID other = UUID.fromString(body(requestBooking(openSlot(3), UUID.randomUUID(), "Béla", "bela@example.test")).path("bookingId").asText());
  String otherToken = links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, other);
  for (String token : new String[] {"x", otherToken, links.token(EmailLinkSigner.Purpose.REVIEW_CONFIRM, mine)}) {
   MvcResult result = mvc.perform(get("/api/guest-bookings/" + mine).header("X-Link-Token", token))
       .andExpect(status().isNotFound()).andReturn();
   String text = result.getResponse().getContentAsString();
   assertThat(text).doesNotContain("anna@example.test", "bela@example.test", "Anna");
   assertThat(result.getResponse().getContentType()).startsWith("application/problem+json");
  }
  mvc.perform(get("/api/guest-bookings/" + mine)).andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:validation"));
  String ownToken = links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, mine);
  String own = mvc.perform(get("/api/guest-bookings/" + mine).header("X-Link-Token", ownToken))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  assertThat(own).contains("anna@example.test").doesNotContain("bela@example.test", "Béla");
 }

 @Test
 void publicEndpointsNeedNoCsrfButSessionEndpointsKeepIt() throws Exception {
  // A fenti hívások CSRF-token nélkül mentek; a munkamenetes API-n a CSRF továbbra is kötelező.
  MvcResult result = mvc.perform(post("/api/bookings").header("Idempotency-Key", UUID.randomUUID().toString())
      .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn();
  assertThat(result.getResponse().getStatus()).isIn(401, 403);
  assertThat(result.getResponse().getContentType()).startsWith("application/problem+json");
  mvc.perform(post("/api/guest-bookings/manage-links").contentType(MediaType.APPLICATION_JSON)
      .content("{\"email\":\"nobody@example.test\"}")).andExpect(status().isAccepted());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient_email='nobody@example.test'", Integer.class)).isZero();
 }

 @Test
 void corsAllowsOnlyConfiguredOrigins() throws Exception {
  mvc.perform(get("/api/providers/" + profile + "/services").header("Origin", "http://localhost:8081"))
      .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8081"))
      .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
  mvc.perform(options("/api/guest-bookings").header("Origin", "http://localhost:8081")
          .header("Access-Control-Request-Method", "POST")
          .header("Access-Control-Request-Headers", "content-type,idempotency-key"))
      .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8081"));
  mvc.perform(get("/api/providers/" + profile + "/services").header("Origin", "https://evil.example"))
      .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
  // A munkamenetes API-ra nincs CORS-engedély.
  mvc.perform(options("/api/bookings").header("Origin", "http://localhost:8081")
          .header("Access-Control-Request-Method", "POST"))
      .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
 }

 @Test
 void invalidInputGivesFieldErrorsAndTakenSlotGivesAlternatives() throws Exception {
  MvcResult invalid = mvc.perform(post("/api/guest-bookings").header("Idempotency-Key", UUID.randomUUID().toString())
      .contentType(MediaType.APPLICATION_JSON)
      .content("{\"availabilitySlotId\":\"" + slot + "\",\"guestName\":\"\",\"guestEmail\":\"rossz-email\",\"privacyAccepted\":true}"))
      .andExpect(status().isBadRequest()).andReturn();
  assertThat(invalid.getResponse().getContentType()).startsWith("application/problem+json");
  JsonNode problem = body(invalid);
  assertThat(problem.path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:validation");
  assertThat(problem.path("errors")).hasSize(2);
  assertThat(problem.at("/errors/0/field").asText()).isEqualTo("guestName");
  assertThat(problem.at("/errors/1/field").asText()).isEqualTo("guestEmail");
  assertThat(problem.at("/errors/1/message").asText()).isEqualTo("Adjon meg érvényes e-mail címet.");
  assertThat(slotStatus(slot)).isEqualTo("OPEN");

  mvc.perform(post("/api/guest-bookings").contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isBadRequest()).andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:validation"))
      .andExpect(jsonPath("$.detail").value("Hiányzó fejléc: Idempotency-Key."));
  mvc.perform(post("/api/guest-bookings").header("Idempotency-Key", UUID.randomUUID().toString())
          .contentType(MediaType.APPLICATION_JSON).content("{nem json"))
      .andExpect(status().isBadRequest()).andExpect(jsonPath("$.title").value("Érvénytelen kérés"));
  mvc.perform(get("/api/guest-bookings/nem-uuid").header("X-Link-Token", "x"))
      .andExpect(status().isBadRequest()).andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:validation"));

  UUID alternative = openSlot(5);
  requestBooking(slot, UUID.randomUUID(), "Első", "elso@example.test");
  MvcResult conflict = requestBooking(slot, UUID.randomUUID(), "Második", "masodik@example.test");
  assertThat(conflict.getResponse().getStatus()).isEqualTo(409);
  JsonNode conflictBody = body(conflict);
  assertThat(conflictBody.path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:conflict");
  assertThat(conflictBody.path("detail").asText()).isEqualTo("Ez az időpont már nem foglalható.");
  assertThat(conflictBody.at("/alternatives/0/id").asText()).isEqualTo(alternative.toString());
  assertThat(conflictBody.at("/alternatives/0/startsAt").asText()).isNotBlank();
  assertThat(conflictBody.at("/alternatives/0").has("status")).isFalse();
 }

 @Test
 void unknownOrUnpublishedProviderServicesAreNotFound() throws Exception {
  mvc.perform(get("/api/providers/" + UUID.randomUUID() + "/services")).andExpect(status().isNotFound())
      .andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:not-found"));
  jdbc.update("UPDATE provider_profile SET status='DRAFT' WHERE id=?", profile);
  mvc.perform(get("/api/providers/" + profile + "/services")).andExpect(status().isNotFound());
 }
}
