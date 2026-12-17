package hu.medicalappointment.booking.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Vélemények a gépi felületen (spec 009, US4): a webbel azonos szabályok, e-mail cím soha nem látszik. */
@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000",
    "booking.reviews.cleanup-initial-delay-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ReviewApiIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @Autowired EmailLinkSigner links;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID profile;
 String patient;
 int pastBookings;

 @BeforeEach
 void providerWithPastGuestBooking() {
  UUID owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  patient = "api-visitor-" + UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Api Vélemény','Budapest')", profile, owner);
  UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
  UUID category = jdbc.queryForObject("SELECT id FROM service_category WHERE predefined LIMIT 1", UUID.class);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Kontroll',30,'ACTIVE',?)", service, profile, category);
  int daysAgo = ++pastBookings + 1;
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,now() - make_interval(days => ?),now() - make_interval(days => ?) + interval '30 minutes','BOOKED')",
      slot, profile, service, daysAgo, daysAgo);
  jdbc.update("""
      INSERT INTO booking(id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,payload_hash,
       guest_name,guest_email,privacy_accepted_at)
      SELECT ?,?,?,id,starts_at,ends_at,'CONFIRMED',?,'hash','Vendég',?,now() FROM availability_slot WHERE id=?
      """, UUID.randomUUID(), profile, service, UUID.randomUUID(), patient, slot);
 }

 MvcResult submit(String email, Object rating, String nickname, String body) throws Exception {
  var content = new java.util.HashMap<String, Object>();
  content.put("nickname", nickname);
  content.put("rating", rating);
  content.put("body", body);
  content.put("email", email);
  return mvc.perform(post("/api/providers/" + profile + "/reviews").contentType(MediaType.APPLICATION_JSON)
      .content(json.writeValueAsString(content))).andReturn();
 }

 int pendingReviews(String email) {
  return jdbc.queryForObject("SELECT count(*) FROM review WHERE email=?", Integer.class, email);
 }

 @Test
 void eligibleVisitorSubmitsConfirmsAndSeesReviewWithoutEmail() throws Exception {
  JsonNode empty = json.readTree(mvc.perform(get("/api/providers/" + profile + "/reviews")).andExpect(status().isOk())
      .andReturn().getResponse().getContentAsByteArray());
  assertThat(empty.path("total").asInt()).isZero();
  assertThat(empty.path("average").isNull()).isTrue();

  // Jogosult és nem jogosult címre ugyanaz a válasz; vélemény csak a jogosultnál keletkezik.
  MvcResult eligible = submit(patient.toUpperCase(), 4, "Kati", "Kedves és alapos.");
  MvcResult stranger = submit("stranger-" + UUID.randomUUID() + "@example.test", 4, "Kati", "Kedves és alapos.");
  assertThat(eligible.getResponse().getStatus()).isEqualTo(202);
  assertThat(stranger.getResponse().getStatus()).isEqualTo(202);
  assertThat(eligible.getResponse().getContentAsString()).isEqualTo(stranger.getResponse().getContentAsString());
  assertThat(pendingReviews(patient)).isEqualTo(1);

  UUID review = jdbc.queryForObject("SELECT id FROM review WHERE email=?", UUID.class, patient);
  mvc.perform(post("/api/reviews/" + review + "/confirm").header("X-Link-Token", "hamis"))
      .andExpect(status().isNotFound()).andExpect(jsonPath("$.type").value("urn:idopontfoglalo:problem:not-found"));
  mvc.perform(post("/api/reviews/" + review + "/confirm")
          .header("X-Link-Token", links.token(EmailLinkSigner.Purpose.REVIEW_CONFIRM, review)))
      .andExpect(status().isOk()).andExpect(jsonPath("$.providerId").value(profile.toString()))
      .andExpect(jsonPath("$.status").value("PUBLISHED"));

  MvcResult list = mvc.perform(get("/api/providers/" + profile + "/reviews")).andExpect(status().isOk()).andReturn();
  JsonNode body = json.readTree(list.getResponse().getContentAsByteArray());
  assertThat(body.path("total").asInt()).isEqualTo(1);
  assertThat(body.path("average").asDouble()).isEqualTo(4.0);
  assertThat(body.at("/reviews/0/nickname").asText()).isEqualTo("Kati");
  assertThat(body.at("/reviews/0/rating").asInt()).isEqualTo(4);
  assertThat(body.at("/reviews/0/publishedAt").asText()).isNotBlank();
  assertThat(list.getResponse().getContentAsString()).doesNotContain(patient, "email", "@");

  // Rejtett vélemény nem jelenik meg és nem számít az átlagba.
  jdbc.update("UPDATE review SET status='HIDDEN' WHERE id=?", review);
  mvc.perform(get("/api/providers/" + profile + "/reviews"))
      .andExpect(jsonPath("$.total").value(0)).andExpect(jsonPath("$.reviews").isEmpty());
 }

 @Test
 void invalidSubmissionListsFieldErrorsAndUnknownProviderIsNotFound() throws Exception {
  MvcResult invalid = submit("rossz", 9, "K", "");
  assertThat(invalid.getResponse().getStatus()).isEqualTo(400);
  JsonNode problem = json.readTree(invalid.getResponse().getContentAsByteArray());
  assertThat(problem.path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:validation");
  assertThat(problem.path("errors")).extracting(error -> error.path("field").asText())
      .containsExactly("nickname", "rating", "body", "email");
  assertThat(pendingReviews("rossz")).isZero();

  mvc.perform(get("/api/providers/" + UUID.randomUUID() + "/reviews")).andExpect(status().isNotFound());
  jdbc.update("UPDATE provider_profile SET status='DRAFT' WHERE id=?", profile);
  mvc.perform(get("/api/providers/" + profile + "/reviews")).andExpect(status().isNotFound());
  MvcResult draft = submit(patient, 5, "Kati", "Szöveg");
  assertThat(draft.getResponse().getStatus()).isEqualTo(400);
 }
}
