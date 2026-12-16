package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import hu.medicalappointment.booking.identity.application.PasswordResetService;
import hu.medicalappointment.booking.identity.application.PasswordResetTokens;
import jakarta.mail.MessagingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.identity.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.regex.Pattern;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "booking.password-reset.enabled=true",
    "booking.password-reset.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "booking.password-reset.public-base-url=https://booking.example.test",
    "booking.password-reset.initial-delay-ms=60000"
})
@AutoConfigureMockMvc
@ActiveProfiles("production-test")
@Testcontainers(disabledWithoutDocker = true)
class ProductionSecurityIntegrationTest {
 @Container
 static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired PasswordEncoder encoder;
 @Autowired ObjectMapper objectMapper;
 @MockitoBean OutboxPublisher outboxPublisher;
 @MockitoBean SmtpMailSender mail;
 @Autowired PasswordResetDelivery resetDelivery;
 @Autowired PasswordResetService resetService;
 @Autowired PasswordResetTokens resetTokens;
 @Autowired IdentityRateLimiter rateLimiter;

 @Test
 void activeDatabaseUserAuthenticatesWithOnlyTheirRole() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      UUID.randomUUID(), email, encoder.encode("test-password"));
  MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user(email).password("test-password"))
      .andExpect(authenticated().withRoles("PATIENT"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(get("/provider/profile").session(session)).andExpect(status().isForbidden());
  mvc.perform(get("/actuator/metrics").session(session)).andExpect(status().isForbidden());
  mvc.perform(formLogin().user(email).password("wrong-password")).andExpect(unauthenticated());
 }

 @Test
 void metricsAreNotAccessibleAnonymously() throws Exception {
  mvc.perform(get("/actuator/metrics")).andExpect(status().is3xxRedirection());
 }

 @Test
 void rateLimitIsAccountIndependentAndIgnoresSpoofedForwardingHeaders() throws Exception {
  String known = UUID.randomUUID() + "@example.test", unknown = UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      UUID.randomUUID(), known, encoder.encode("test-password"));
  for (int attempt = 0; attempt < 5; attempt++) {
   for (String email : new String[]{known, unknown}) {
    mvc.perform(post("/password/reset").with(csrf())
        .with(request -> { request.setRemoteAddr(email.equals(known) ? "198.51.100.20" : "198.51.100.21"); return request; })
        .param("email", email)).andExpect(status().isOk());
   }
  }
  String first = mvc.perform(post("/password/reset").with(csrf())
      .with(request -> { request.setRemoteAddr("198.51.100.20"); return request; }).param("email", known))
      .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "900"))
      .andReturn().getResponse().getContentAsString();
  String second = mvc.perform(post("/password/reset").with(csrf())
      .with(request -> { request.setRemoteAddr("198.51.100.21"); return request; }).param("email", unknown))
      .andExpect(status().isTooManyRequests()).andReturn().getResponse().getContentAsString();
  assertThat(second).isEqualTo(first);

  for (int attempt = 0; attempt < 31; attempt++) {
   var request = post("/register").with(csrf())
       .with(r -> { r.setRemoteAddr("198.51.100.22"); return r; })
       .header("X-Forwarded-For", "203.0.113." + attempt);
   mvc.perform(request).andExpect(attempt < 30 ? status().isOk() : status().isTooManyRequests());
  }
  assertThat(jdbc.queryForList("SELECT bucket_key FROM identity_rate_limit", String.class))
      .allMatch(key -> key.matches("[0-9a-f]{64}"));
 }

 @Test
 void rateLimitSerializesConcurrentRequestsAcrossDifferentAddresses() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  var gate = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(8)) {
   var results = IntStream.range(0, 8).mapToObj(index -> executor.submit(() -> {
    gate.await();
    return mvc.perform(post("/password/reset").with(csrf())
        .with(request -> { request.setRemoteAddr("203.0.113." + (index + 30)); return request; })
        .param("email", email)).andReturn().getResponse().getStatus();
   })).toList();
   gate.countDown();
   int ok = 0, limited = 0;
   for (var result : results) {
    int statusCode = result.get(30, TimeUnit.SECONDS);
    if (statusCode == 200) ok++;
    if (statusCode == 429) limited++;
   }

   assertThat(ok).isEqualTo(5);
   assertThat(limited).isEqualTo(3);
  }
 }

 @Test
 void loginLimitAppliesToNormalizedUnknownAccounts() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  for (int attempt = 0; attempt < 21; attempt++) {
   String entered = attempt % 2 == 0 ? email : email.toUpperCase();
   mvc.perform(post("/login").with(csrf())
       .with(request -> { request.setRemoteAddr("198.51.100.24"); return request; })
       .param("username", entered).param("password", "incorrect"))
       .andExpect(attempt < 20 ? status().is3xxRedirection() : status().isTooManyRequests());
  }
 }

 @Test
 void separateInstancesShareTheSameAccountLimit() throws Exception {
  var first = new IdentityRateLimiter(jdbc).filter();
  var second = new IdentityRateLimiter(jdbc).filter();
  String email = UUID.randomUUID() + "@example.test";
  for (int attempt = 0; attempt < 6; attempt++) {
   var request = new MockHttpServletRequest("POST", "/password/reset");
   request.setRemoteAddr("203.0.113." + (70 + attempt));
   request.setParameter("email", email);
   var response = new MockHttpServletResponse();
   var chain = new MockFilterChain();
   (attempt % 2 == 0 ? first : second).doFilter(request, response, chain);
   assertThat(response.getStatus()).isEqualTo(attempt < 5 ? 200 : 429);
   if (attempt < 5) assertThat(chain.getRequest()).isNotNull();
   else assertThat(chain.getRequest()).isNull();
  }
 }

 @Test
 void resetCompletionAlsoHasAnAddressLimit() throws Exception {
  for (int attempt = 0; attempt < 31; attempt++) {
   mvc.perform(post("/password/reset/form").with(csrf())
       .with(request -> { request.setRemoteAddr("198.51.100.25"); return request; }))
       .andExpect(attempt < 30 ? status().isOk() : status().isTooManyRequests());
  }
 }

 @Test
 void expiredRateLimitWindowAllowsAnotherRequestAndIsCleanedUp() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  for (int attempt = 0; attempt < 6; attempt++) {
   mvc.perform(post("/password/reset").with(csrf())
       .with(request -> { request.setRemoteAddr("198.51.100.23"); return request; }).param("email", email))
       .andExpect(attempt < 5 ? status().isOk() : status().isTooManyRequests());
  }
  jdbc.update("UPDATE identity_rate_limit SET window_started_at=now()-interval '16 minutes'");
  mvc.perform(post("/password/reset").with(csrf())
      .with(request -> { request.setRemoteAddr("198.51.100.23"); return request; }).param("email", email))
      .andExpect(status().isOk());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM identity_rate_limit WHERE window_started_at <= now()-interval '15 minutes'",
      Integer.class)).isPositive();
  rateLimiter.removeExpiredBuckets();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM identity_rate_limit WHERE window_started_at <= now()-interval '15 minutes'",
      Integer.class)).isZero();
 }

 @Test
 void patientRegistrationNormalizesEmailHashesPasswordAndDoesNotDiscloseDuplicates() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  String password = "strong-test-password";
  var first = mvc.perform(post("/register").with(csrf())
      .param("email", email.toUpperCase()).param("password", password).param("confirmPassword", password))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  var second = mvc.perform(post("/register").with(csrf())
      .param("email", email).param("password", "different-password").param("confirmPassword", "different-password"))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  assertThat(second).isEqualTo(first);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email=?", Integer.class, email)).isEqualTo(1);
  assertThat(jdbc.queryForObject("SELECT role FROM app_user WHERE email=?", String.class, email)).isEqualTo("PATIENT");
  assertThat(encoder.matches(password, jdbc.queryForObject("SELECT password_hash FROM app_user WHERE email=?", String.class, email))).isTrue();
  mvc.perform(formLogin().user(email).password(password)).andExpect(authenticated().withRoles("PATIENT"));
  mvc.perform(formLogin().user(email).password("different-password")).andExpect(unauthenticated());
 }

 @Test
 void invalidRegistrationIsRejectedAndCsrfIsRequired() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  mvc.perform(post("/register").param("email", email).param("password", "strong-test-password")
      .param("confirmPassword", "strong-test-password")).andExpect(status().isForbidden());
  mvc.perform(post("/register").with(csrf()).param("email", email)
      .param("password", "strong-test-password").param("confirmPassword", "mismatch-password"))
      .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Ellenőrizze az adatokat")));
  mvc.perform(post("/register").with(csrf()).param("email", email)).andExpect(status().isOk());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email=?", Integer.class, email)).isZero();
 }

 @Test
 void resetIsNonEnumeratingSingleUseExpiresAndInvalidatesSessions() throws Exception {
  UUID userId = UUID.randomUUID();
  String email = userId + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      userId, email, encoder.encode("old-test-password"));
  MockHttpSession oldSession = (MockHttpSession) mvc.perform(formLogin().user(email).password("old-test-password"))
      .andExpect(authenticated()).andReturn().getRequest().getSession(false);
  String known = mvc.perform(post("/password/reset").with(csrf()).param("email", email))
      .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
      .andReturn().getResponse().getContentAsString();
  String unknown = mvc.perform(post("/password/reset").with(csrf()).param("email", UUID.randomUUID() + "@example.test"))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  assertThat(known).isEqualTo(unknown);
  UUID tokenId = jdbc.queryForObject("SELECT id FROM password_reset_token WHERE user_id=?", UUID.class, userId);
  doThrow(new MessagingException("test failure")).when(mail).send(any(), anyString(), anyString(), anyString());
  resetDelivery.dispatch();
  assertThat(jdbc.queryForObject("SELECT status FROM password_reset_delivery WHERE token_id=?", String.class, tokenId)).isEqualTo("PENDING");
  assertThat(jdbc.queryForObject("SELECT attempt_count FROM password_reset_delivery WHERE token_id=?", Integer.class, tokenId)).isEqualTo(1);
  jdbc.update("UPDATE password_reset_delivery SET next_attempt_at=now()-interval '1 minute' WHERE token_id=?", tokenId);
  reset(mail);
  resetDelivery.dispatch();
  ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
  verify(mail).send(any(), anyString(), anyString(), body.capture());
  var matcher = Pattern.compile("token=([A-Za-z0-9_-]{43})").matcher(body.getValue());
  assertThat(matcher.find()).isTrue();
  String token = matcher.group(1);
  assertThat(jdbc.queryForObject("SELECT token_hash FROM password_reset_token WHERE id=?", String.class, tokenId)).doesNotContain(token);
  mvc.perform(get("/password/reset/form").param("id", tokenId.toString()).param("token", token))
      .andExpect(status().isOk()).andExpect(header().string("Referrer-Policy", "no-referrer"));
  mvc.perform(post("/password/reset/form").with(csrf()).param("id", tokenId.toString()).param("token", token)
      .param("password", "new-test-password").param("confirmPassword", "new-test-password"))
      .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("A jelszót megváltoztattuk")));
  mvc.perform(get("/provider-approval").session(oldSession)).andExpect(unauthenticated());
  mvc.perform(formLogin().user(email).password("old-test-password")).andExpect(unauthenticated());
  mvc.perform(formLogin().user(email).password("new-test-password")).andExpect(authenticated());
  mvc.perform(post("/password/reset/form").with(csrf()).param("id", tokenId.toString()).param("token", token)
      .param("password", "another-password").param("confirmPassword", "another-password"))
      .andExpect(content().string(org.hamcrest.Matchers.containsString("hivatkozás vagy a jelszó érvénytelen")));

  mvc.perform(post("/password/reset").with(csrf()).param("email", email)).andExpect(status().isOk());
  UUID expired = jdbc.queryForObject("SELECT id FROM password_reset_token WHERE user_id=? AND used_at IS NULL", UUID.class, userId);
  jdbc.update("UPDATE password_reset_token SET expires_at=now()-interval '1 second' WHERE id=?", expired);
  mvc.perform(post("/password/reset/form").with(csrf()).param("id", expired.toString()).param("token", resetTokens.token(expired))
      .param("password", "another-password").param("confirmPassword", "another-password"))
      .andExpect(content().string(org.hamcrest.Matchers.containsString("hivatkozás vagy a jelszó érvénytelen")));
  resetDelivery.dispatch();
  assertThat(jdbc.queryForObject("SELECT status FROM password_reset_delivery WHERE token_id=?", String.class, expired)).isEqualTo("EXPIRED");
 }

 @Test
 void concurrentResetUseHasExactlyOneWinner() throws Exception {
  UUID id = UUID.randomUUID();
  String email = id + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      id, email, encoder.encode("old-test-password"));
  resetService.request(email);
  UUID tokenId = jdbc.queryForObject("SELECT id FROM password_reset_token WHERE user_id=? AND used_at IS NULL", UUID.class, id);
  String token = resetTokens.token(tokenId);
  var gate = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(2)) {
   var first = executor.submit(() -> { gate.await(); return resetService.complete(tokenId, token, "new-password-first"); });
   var second = executor.submit(() -> { gate.await(); return resetService.complete(tokenId, token, "new-password-second"); });
   gate.countDown();
   assertThat(first.get(15, TimeUnit.SECONDS)).isNotEqualTo(second.get(15, TimeUnit.SECONDS));
  }
 }

 @Test
 void providerAccessRequiresOperatorApprovalAndInvalidatesOldSession() throws Exception {
  UUID patientId = UUID.randomUUID();
  UUID operatorId = UUID.randomUUID();
  String patientEmail = patientId + "@example.test";
  String operatorEmail = operatorId + "@example.test";
  String password = encoder.encode("test-password");
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      patientId, patientEmail, password);
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'OPERATOR','ACTIVE')",
      operatorId, operatorEmail, password);
  MockHttpSession patient = (MockHttpSession) mvc.perform(formLogin().user(patientEmail.toUpperCase()).password("test-password"))
      .andExpect(authenticated().withRoles("PATIENT")).andReturn().getRequest().getSession(false);
  MockHttpSession operator = (MockHttpSession) mvc.perform(formLogin().user(operatorEmail).password("test-password"))
      .andExpect(authenticated().withRoles("OPERATOR")).andReturn().getRequest().getSession(false);

  mvc.perform(post("/provider-approval").session(patient)).andExpect(status().isForbidden());
  mvc.perform(post("/provider-approval").session(patient).with(csrf()))
      .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("successMessage"));
  mvc.perform(post("/provider-approval").session(patient).with(csrf()))
      .andExpect(flash().attributeExists("errorMessage"));
  UUID requestId = jdbc.queryForObject("SELECT id FROM provider_approval WHERE user_id=?", UUID.class, patientId);
  assertThat(jdbc.queryForObject("SELECT role FROM app_user WHERE id=?", String.class, patientId)).isEqualTo("PATIENT");
  mvc.perform(post("/operator/provider-approvals/{id}", requestId).session(patient).with(csrf())
      .param("decision", "approve")).andExpect(status().isForbidden());
  mvc.perform(get("/operator/provider-approvals").session(operator)).andExpect(status().isOk());
  mvc.perform(get("/actuator/metrics").session(operator)).andExpect(status().isOk());
  mvc.perform(post("/operator/provider-approvals/{id}", requestId).session(operator).with(csrf())
      .param("decision", "approve")).andExpect(flash().attributeExists("successMessage"));
  assertThat(jdbc.queryForObject("SELECT role FROM app_user WHERE id=?", String.class, patientId)).isEqualTo("PROVIDER");
  assertThat(jdbc.queryForObject("SELECT decided_by FROM provider_approval WHERE id=?", UUID.class, requestId)).isEqualTo(operatorId);
  mvc.perform(post("/operator/provider-approvals/{id}", requestId).session(operator).with(csrf())
      .param("decision", "approve")).andExpect(flash().attributeExists("errorMessage"));
  mvc.perform(get("/provider-approval").session(patient)).andExpect(unauthenticated());
  mvc.perform(formLogin().user(patientEmail).password("test-password")).andExpect(authenticated().withRoles("PROVIDER"));
 }

 @Test
 void rejectionPreservesPatientRoleAndAllowsNewRequest() throws Exception {
  UUID patientId = UUID.randomUUID();
  UUID operatorId = UUID.randomUUID();
  String password = encoder.encode("test-password");
  String patientEmail = patientId + "@example.test";
  String operatorEmail = operatorId + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')", patientId, patientEmail, password);
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'OPERATOR','ACTIVE')", operatorId, operatorEmail, password);
  MockHttpSession patient = (MockHttpSession) mvc.perform(formLogin().user(patientEmail).password("test-password"))
      .andReturn().getRequest().getSession(false);
  MockHttpSession operator = (MockHttpSession) mvc.perform(formLogin().user(operatorEmail).password("test-password"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(post("/provider-approval").session(patient).with(csrf())).andExpect(flash().attributeExists("successMessage"));
  UUID requestId = jdbc.queryForObject("SELECT id FROM provider_approval WHERE user_id=?", UUID.class, patientId);
  mvc.perform(post("/operator/provider-approvals/{id}", requestId).session(operator).with(csrf())
      .param("decision", "reject")).andExpect(flash().attributeExists("successMessage"));
  assertThat(jdbc.queryForObject("SELECT role FROM app_user WHERE id=?", String.class, patientId)).isEqualTo("PATIENT");
  assertThat(jdbc.queryForObject("SELECT status FROM provider_approval WHERE id=?", String.class, requestId)).isEqualTo("REJECTED");
  mvc.perform(post("/provider-approval").session(patient).with(csrf())).andExpect(flash().attributeExists("successMessage"));
  assertThat(jdbc.queryForObject("SELECT count(*) FROM provider_approval WHERE user_id=?", Integer.class, patientId)).isEqualTo(2);
 }

 @Test
 void disabledAccountCannotSignIn() throws Exception {
  String email = UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','DISABLED')",
      UUID.randomUUID(), email, encoder.encode("test-password"));
  mvc.perform(formLogin().user(email).password("test-password")).andExpect(unauthenticated());
 }

 @Test
 void deactivationInvalidatesAnExistingSession() throws Exception {
  UUID id = UUID.randomUUID();
  String email = id + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      id, email, encoder.encode("test-password"));
  MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user(email).password("test-password"))
      .andExpect(authenticated()).andReturn().getRequest().getSession(false);
  jdbc.update("UPDATE app_user SET status='DISABLED' WHERE id=?", id);

  mvc.perform(get("/provider-approval").session(session))
      .andExpect(unauthenticated()).andExpect(status().is3xxRedirection());
  assertThat(session.isInvalid()).isTrue();
 }

 @Test
 void roleChangeInvalidatesPreviousAuthorities() throws Exception {
  UUID id = UUID.randomUUID();
  String email = id + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PROVIDER','ACTIVE')",
      id, email, encoder.encode("test-password"));
  MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user(email).password("test-password"))
      .andExpect(authenticated().withRoles("PROVIDER"))
      .andReturn().getRequest().getSession(false);
  jdbc.update("UPDATE app_user SET role='PATIENT' WHERE id=?", id);

  mvc.perform(get("/provider/profile").session(session))
      .andExpect(unauthenticated()).andExpect(status().is3xxRedirection());
  assertThat(session.isInvalid()).isTrue();
 }

 @Test
 void passwordHashIsNotSerialized() throws Exception {
  var account = new User(UUID.randomUUID(), "patient@example.test", "secret-hash", User.Role.PATIENT);
  assertThat(objectMapper.writeValueAsString(account)).doesNotContain("secret-hash", "passwordHash");
 }
}
