package hu.medicalappointment.booking.booking.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.identity.application.PasswordResetService;
import hu.medicalappointment.booking.identity.application.PasswordResetTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.rabbitmq.dynamic=false",
        "booking.password-reset.enabled=true",
        "booking.password-reset.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "booking.password-reset.public-base-url=https://booking.example.test",
        "booking.password-reset.initial-delay-ms=600000"
    })
@Testcontainers(disabledWithoutDocker = true)
class BrowserJourneyCheck {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired JdbcTemplate jdbc;
 @Autowired PasswordEncoder passwords;
 @Autowired PasswordResetService reset;
 @Autowired PasswordResetTokens tokens;
 @LocalServerPort int port;
 @MockitoBean OutboxPublisher outbox;

 @Test
 void keyboardJourneysAndErrorRecoveryWorkAtThreeWidths() throws Exception {
  UUID patient = UUID.randomUUID(), owner = UUID.randomUUID(), profile = UUID.randomUUID();
  UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
  String email = patient + "@example.test";
  String password = "browser-test-password";
  String ownerEmail = owner + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE'),(?,?,?,'PROVIDER','ACTIVE')",
      patient, email, passwords.encode(password), owner, ownerEmail, passwords.encode(password));
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address,time_zone) VALUES (?,?,'PUBLISHED','Teszt Rendelo','Budapest','Europe/Budapest')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Vizsgalat')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Vizsgalat',30,'ACTIVE',?)", service, profile, service);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+interval '2 days',now()+interval '2 days 30 minutes','OPEN')", slot, profile, service);
  for (int day = 3; day <= 4; day++) {
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+(? * interval '1 day'),now()+(? * interval '1 day')+interval '30 minutes','OPEN')",
       UUID.randomUUID(), profile, service, day, day);
  }
  UUID otherPatient = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
      otherPatient, otherPatient + "@example.test", passwords.encode(password));
  for (int day = 5; day <= 7; day++) {
   UUID bookedSlot = UUID.randomUUID();
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+(? * interval '1 day'),now()+(? * interval '1 day')+interval '30 minutes','BOOKED')",
       bookedSlot, profile, service, day, day);
   jdbc.update("""
       INSERT INTO booking(id,patient_user_id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,payload_hash)
       SELECT ?,?,?,?,id,starts_at,ends_at,'CONFIRMED',?,? FROM availability_slot WHERE id=?
       """, UUID.randomUUID(), otherPatient, profile, service, UUID.randomUUID(), "test", bookedSlot);
  }
  var resetLinks = new ArrayList<String>();
  for (int width : new int[]{360, 768, 1280}) {
   UUID resetUser = UUID.randomUUID();
   String resetEmail = "complete-" + width + "-" + resetUser + "@example.test";
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
       resetUser, resetEmail, passwords.encode(password));
   reset.request(resetEmail);
   UUID tokenId = jdbc.queryForObject("SELECT id FROM password_reset_token WHERE user_id=?", UUID.class, resetUser);
   resetLinks.add("/password/reset/form?id=" + tokenId + "&token=" + tokens.token(tokenId));
  }
  UUID operator = UUID.randomUUID();
  String operatorEmail = operator + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'OPERATOR','ACTIVE')",
      operator, operatorEmail, passwords.encode(password));
  var applicants = new ArrayList<String>();
  for (int width : new int[]{360, 768, 1280}) {
   UUID applicant = UUID.randomUUID();
   String applicantEmail = "applicant-" + width + "-" + applicant + "@example.test";
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,'PATIENT','ACTIVE')",
       applicant, applicantEmail, passwords.encode(password));
   applicants.add(applicantEmail);
  }

  Process process = new ProcessBuilder("node", "src\\test\\js\\browser-journey.js",
      "http://127.0.0.1:" + port, email, password, ownerEmail,
      resetLinks.get(0), resetLinks.get(1), resetLinks.get(2), operatorEmail,
      applicants.get(0), applicants.get(1), applicants.get(2))
      .redirectErrorStream(true).start();
  boolean finished = process.waitFor(120, TimeUnit.SECONDS);
  if (!finished) {
   process.destroyForcibly();
   throw new AssertionError("Browser journey timed out");
  }
  String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
  System.out.println(output);
  assertThat(process.exitValue()).as(output).isZero();
  assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE patient_user_id=? AND status='CANCELLED'",
      Integer.class, patient)).isEqualTo(3);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email LIKE 'registration-%@example.test'",
      Integer.class)).isEqualTo(3);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM availability_slot WHERE provider_profile_id=? AND status='CLOSED'",
      Integer.class, profile)).isEqualTo(3);
  assertThat(jdbc.queryForObject("""
      SELECT count(*) FROM availability_slot WHERE provider_profile_id=? AND status='CLOSED'
      AND starts_at AT TIME ZONE 'Europe/Budapest' = timestamp '2090-01-01 11:00:00'
      """, Integer.class, profile)).isEqualTo(3);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM service_offering WHERE provider_profile_id=?",
      Integer.class, profile)).isEqualTo(4);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE patient_user_id=? AND status='CANCELLED'",
      Integer.class, otherPatient)).isEqualTo(3);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM password_reset_token WHERE used_at IS NOT NULL",
      Integer.class)).isEqualTo(3);
  assertThat(jdbc.queryForList("SELECT password_hash FROM app_user WHERE email LIKE 'complete-%@example.test'", String.class))
      .hasSize(3).allMatch(hash -> passwords.matches("new-browser-password", hash));
  assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email LIKE 'applicant-%@example.test' AND role='PROVIDER'",
      Integer.class)).isEqualTo(3);
  assertThat(jdbc.queryForObject("SELECT status FROM provider_profile WHERE id=?", String.class, profile))
      .isEqualTo("PUBLISHED");
 }
}
