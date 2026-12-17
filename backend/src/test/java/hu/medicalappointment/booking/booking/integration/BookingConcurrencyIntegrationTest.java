package hu.medicalappointment.booking.booking.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import io.micrometer.core.instrument.MeterRegistry;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static hu.medicalappointment.booking.identity.domain.User.Role.PATIENT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {"spring.rabbitmq.dynamic=false", "spring.datasource.hikari.maximum-pool-size=20"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class BookingConcurrencyIntegrationTest {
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
 @Autowired ObjectMapper json;
 @Autowired MeterRegistry meters;
 @MockitoBean OutboxPublisher outboxPublisher;

 @Test
 void oneHundredPatientsCompeteForTheSameSlot() throws Exception {
  double conflictsBefore = meters.get("booking.conflict").counter().count();
  UUID owner = UUID.randomUUID();
  UUID profile = UUID.randomUUID();
  UUID service = UUID.randomUUID();
  UUID slot = UUID.randomUUID();
  UUID alternative = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')",
      owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)",
      service, profile, service);
  jdbc.update("""
      INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES
      (?,?,?,now() + interval '1 day',now() + interval '1 day 30 minutes','OPEN'),
      (?,?,?,now() + interval '2 days',now() + interval '2 days 30 minutes','OPEN')
      """, slot, profile, service, alternative, profile, service);
  var emails = new ArrayList<String>();
  for (int i = 0; i < 100; i++) {
   UUID patient = UUID.randomUUID();
   String email = patient + "@example.test";
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PATIENT','ACTIVE')",
       patient, email);
   emails.add(email);
  }

  var start = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(100)) {
   var results = emails.stream().map(email -> executor.submit(() -> {
    start.await();
    return mvc.perform(post("/api/bookings")
        .with(versionedUser(email, PATIENT)).with(csrf())
        .header("Idempotency-Key", UUID.randomUUID())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"availabilitySlotId\":\"" + slot + "\"}"))
        .andReturn().getResponse();
   })).toList();
   start.countDown();
   int created = 0;
   int conflicts = 0;
   for (var result : results) {
    var response = result.get(60, TimeUnit.SECONDS);
    int status = response.getStatus();
    if (status == 201) created++;
    if (status == 409) {
     conflicts++;
     var body = json.readTree(response.getContentAsString());
     assertTrue(body.path("detail").isTextual());
     assertEquals("urn:idopontfoglalo:problem:conflict", body.path("type").asText());
     assertTrue(body.path("alternatives").isArray());
     assertEquals(alternative.toString(), body.path("alternatives").get(0).path("id").asText());
    }
   }
   assertEquals(1, created);
   assertEquals(99, conflicts);
  }
  assertEquals(conflictsBefore + 99, meters.get("booking.conflict").counter().count());
  assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM booking WHERE availability_slot_id=? AND status='CONFIRMED'", Integer.class, slot));
  assertEquals(1, jdbc.queryForObject("""
      SELECT count(*) FROM outbox_event
      WHERE event_type='BookingConfirmed' AND payload->>'bookingId'
       IN (SELECT id::text FROM booking WHERE availability_slot_id=?)
      """, Integer.class, slot));
  assertTrue(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, slot).equals("BOOKED"));
 }

 @Test
 void concurrentMatchingReplaysReturnTheSameBookingAndDifferentPayloadConflicts() throws Exception {
  UUID owner = UUID.randomUUID();
  UUID patient = UUID.randomUUID();
  UUID profile = UUID.randomUUID();
  UUID service = UUID.randomUUID();
  UUID slot = UUID.randomUUID();
  UUID otherSlot = UUID.randomUUID();
  UUID key = UUID.randomUUID();
  String email = patient + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')",
      owner, owner + "@example.test");
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PATIENT','ACTIVE')",
      patient, email);
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)",
      service, profile, service);
  jdbc.update("""
      INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES
      (?,?,?,now() + interval '1 day',now() + interval '1 day 30 minutes','OPEN'),
      (?,?,?,now() + interval '2 days',now() + interval '2 days 30 minutes','OPEN')
      """, slot, profile, service, otherSlot, profile, service);
  var start = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(10)) {
   var results = java.util.stream.IntStream.range(0, 10).mapToObj(index -> executor.submit(() -> {
    start.await();
    return mvc.perform(post("/api/bookings").with(versionedUser(email, PATIENT)).with(csrf())
        .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
        .content("{\"availabilitySlotId\":\"" + slot + "\"}")).andReturn().getResponse();
   })).toList();
   start.countDown();
   int created = 0;
   int replayed = 0;
   String response = null;
   for (var result : results) {
    var actual = result.get(60, TimeUnit.SECONDS);
    if (actual.getStatus() == 201) created++;
    if (actual.getStatus() == 200) replayed++;
    if (response == null) response = actual.getContentAsString();
    assertEquals(response, actual.getContentAsString());
   }
   assertEquals(1, created);
   assertEquals(9, replayed);
  }
  var conflict = mvc.perform(post("/api/bookings").with(versionedUser(email, PATIENT)).with(csrf())
      .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
      .content("{\"availabilitySlotId\":\"" + otherSlot + "\"}")).andReturn().getResponse();
  assertEquals(409, conflict.getStatus());
  var conflictBody = json.readTree(conflict.getContentAsString());
  assertTrue(conflictBody.path("detail").asText().contains("kérésazonosító"));
  assertTrue(conflictBody.path("alternatives").isArray());
  assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM booking WHERE patient_user_id=?", Integer.class, patient));
 }
}
