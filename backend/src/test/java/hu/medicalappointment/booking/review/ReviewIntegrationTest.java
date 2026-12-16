package hu.medicalappointment.booking.review;

import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutboxDispatcher;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import hu.medicalappointment.booking.review.application.ReviewCleanup;
import hu.medicalappointment.booking.review.application.ReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import static hu.medicalappointment.booking.identity.domain.User.Role.OPERATOR;
import static hu.medicalappointment.booking.identity.domain.User.Role.PROVIDER;
import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ReviewIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ReviewService reviews;
 @Autowired ReviewCleanup cleanup;
 @Autowired EmailLinkSigner links;
 @Autowired EmailOutboxDispatcher emailDispatcher;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID owner, profile;
 int pastBookings;
 String patient;

 @BeforeEach
 void providerWithPastGuestBooking() {
  owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  patient = "visitor-" + UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Dr. Vélemény','Budapest')", profile, owner);
  pastBooking(profile, patient, "CONFIRMED");
 }

 void pastBooking(UUID providerId, String email, String status) {
  UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
  UUID category = jdbc.queryForObject("SELECT id FROM service_category WHERE predefined LIMIT 1", UUID.class);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Kontroll',30,'ACTIVE',?)", service, providerId, category);
  int daysAgo = ++pastBookings + 1;
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) "
      + "VALUES (?,?,?,now() - make_interval(days => ?),now() - make_interval(days => ?) + interval '30 minutes','BOOKED')",
      slot, providerId, service, daysAgo, daysAgo);
  jdbc.update("""
      INSERT INTO booking(id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,payload_hash,
       guest_name,guest_email,privacy_accepted_at)
      SELECT ?,?,?,id,starts_at,ends_at,?,?,'hash','Vendég',?,now() FROM availability_slot WHERE id=?
      """, UUID.randomUUID(), providerId, service, status, UUID.randomUUID(), email, slot);
 }

 UUID pendingReviewId(String email) {
  return jdbc.queryForObject("SELECT id FROM review WHERE email=? AND status='PENDING_EMAIL' ORDER BY created_at DESC LIMIT 1", UUID.class, email);
 }

 String token(UUID review) { return links.token(EmailLinkSigner.Purpose.REVIEW_CONFIRM, review); }

 @Test
 void eligibleVisitorPublishesReviewWithNicknameOnly() throws Exception {
  mvc.perform(post("/providers/{id}/reviews", profile).with(csrf()).param("nickname", "Kati")
          .param("rating", "5").param("body", "Kedves és alapos <script>alert(1)</script>").param("email", patient.toUpperCase()))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/reviews/submitted"));
  UUID review = pendingReviewId(patient);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE kind='REVIEW_CONFIRM' AND reference_id=?", Integer.class, review)).isEqualTo(1);
  mvc.perform(get("/providers/{id}", profile)).andExpect(content().string(not(containsString("Kati"))));

  mvc.perform(get("/reviews/confirm").param("id", review.toString()).param("token", token(review) + "x"))
      .andExpect(status().isNotFound());
  mvc.perform(get("/reviews/confirm").param("id", review.toString()).param("token", token(review)))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Vélemény közzététele")));
  mvc.perform(post("/reviews/confirm").with(csrf()).param("id", review.toString()).param("token", token(review)))
      .andExpect(status().is3xxRedirection());
  mvc.perform(get("/providers/{id}", profile))
      .andExpect(content().string(containsString("Kati")))
      .andExpect(content().string(containsString("5,0 (1 vélemény)")))
      .andExpect(content().string(containsString("&lt;script&gt;")))
      .andExpect(content().string(not(containsString("<script>alert(1)"))))
      .andExpect(content().string(not(containsString(patient))));
  mvc.perform(get("/providers").param("q", "Vélemény")).andExpect(content().string(containsString("5,0 (1 vélemény)")));
 }

 @Test
 void ineligibleEmailsGetTheSameAnswerButNoMailOrReview() throws Exception {
  String stranger = "stranger-" + UUID.randomUUID() + "@example.test";
  String cancelled = "cancelled-" + UUID.randomUUID() + "@example.test";
  pastBooking(profile, cancelled, "CANCELLED");
  for (String email : new String[]{stranger, cancelled}) {
   mvc.perform(post("/providers/{id}/reviews", profile).with(csrf()).param("nickname", "Rossz")
           .param("rating", "1").param("body", "Sosem jártam itt").param("email", email))
       .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/reviews/submitted"));
   assertThat(jdbc.queryForObject("SELECT count(*) FROM review WHERE email=?", Integer.class, email)).isZero();
   assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient_email=?", Integer.class, email)).isZero();
  }
  mvc.perform(post("/providers/{id}/reviews", profile).with(csrf()).param("nickname", "K")
          .param("rating", "9").param("body", "x").param("email", patient))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/providers/" + profile + "#reviews"));
 }

 @Test
 void newConfirmedReviewReplacesThePreviousOneAndPendingExpires() {
  reviews.submit(profile, "Első", 2, "Közepes", patient);
  UUID first = pendingReviewId(patient);
  reviews.confirm(first, token(first));
  reviews.submit(profile, "Második", 4, "Jobb lett", patient);
  UUID second = pendingReviewId(patient);
  reviews.confirm(second, token(second));
  assertThat(jdbc.queryForObject("SELECT count(*) FROM review WHERE provider_profile_id=? AND email=?", Integer.class, profile, patient)).isEqualTo(1);
  assertThat(reviews.publicReviews(profile)).extracting(r -> r.getNickname()).containsExactly("Második");

  reviews.submit(profile, "Késő", 3, "Elkésett megerősítés", patient);
  UUID late = pendingReviewId(patient);
  jdbc.update("UPDATE review SET created_at = now() - interval '49 hours' WHERE id=?", late);
  assertThatThrownBy(() -> reviews.confirm(late, token(late))).isInstanceOf(ReviewService.ConfirmationFailedException.class);
  emailDispatcher.dispatch();
  assertThat(jdbc.queryForObject("SELECT status FROM email_outbox WHERE reference_id=?", String.class, late)).isEqualTo("DISCARDED");
  cleanup.removeExpiredPending();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM review WHERE id=?", Integer.class, late)).isZero();

  for (int i = 0; i < 4; i++) reviews.submit(profile, "Spam" + i, 1, "Sok", patient);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM review WHERE email=? AND status='PENDING_EMAIL'", Integer.class, patient)).isEqualTo(3);
 }

 @Test
 void providerReportsOwnReviewAndOperatorHidesIt() throws Exception {
  reviews.submit(profile, "Bántó", 1, "Sértő szöveg", patient);
  UUID review = pendingReviewId(patient);
  reviews.confirm(review, token(review));

  UUID otherOwner = UUID.randomUUID(), otherProfile = UUID.randomUUID(), operator = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','OPERATOR','ACTIVE')",
      otherOwner, otherOwner + "@example.test", operator, operator + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name) VALUES (?,?,'PUBLISHED','Más')", otherProfile, otherOwner);
  mvc.perform(post("/provider/reviews/{id}/report", review).with(versionedUser(otherOwner + "@example.test", PROVIDER)).with(csrf()))
      .andExpect(status().isForbidden());
  mvc.perform(post("/provider/reviews/{id}/report", review).with(versionedUser(owner + "@example.test", PROVIDER)).with(csrf()))
      .andExpect(status().is3xxRedirection());
  assertThat(jdbc.queryForObject("SELECT reported_at IS NOT NULL FROM review WHERE id=?", Boolean.class, review)).isTrue();

  mvc.perform(get("/operator/reviews").with(versionedUser(owner + "@example.test", PROVIDER))).andExpect(status().isForbidden());
  mvc.perform(get("/operator/reviews").with(versionedUser(operator + "@example.test", OPERATOR)))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Bántó")))
      .andExpect(content().string(containsString("jelentve")));
  mvc.perform(post("/operator/reviews/{id}", review).with(versionedUser(operator + "@example.test", OPERATOR)).with(csrf())
          .param("action", "hide")).andExpect(status().is3xxRedirection());
  mvc.perform(get("/providers/{id}", profile))
      .andExpect(content().string(not(containsString("Bántó"))))
      .andExpect(content().string(containsString("Még nincs vélemény")));
  mvc.perform(post("/operator/reviews/{id}", review).with(versionedUser(operator + "@example.test", OPERATOR)).with(csrf())
          .param("action", "restore")).andExpect(status().is3xxRedirection());
  mvc.perform(get("/providers/{id}", profile)).andExpect(content().string(containsString("Bántó")));
 }
}
