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

import java.util.UUID;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static hu.medicalappointment.booking.identity.domain.User.Role.PATIENT;
import static hu.medicalappointment.booking.identity.domain.User.Role.PROVIDER;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class BookingCancellationIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @MockitoBean OutboxPublisher outboxPublisher;

 @Test
 void patientAndOwnerCancelAndAnotherPatientCanRebook() throws Exception {
  UUID owner = UUID.randomUUID(), foreignOwner = UUID.randomUUID(), patient = UUID.randomUUID(), other = UUID.randomUUID();
  UUID profile = UUID.randomUUID(), service = UUID.randomUUID(), slot = UUID.randomUUID();
  createUser(owner, "PROVIDER");
  createUser(foreignOwner, "PROVIDER");
  createUser(patient, "PATIENT");
  createUser(other, "PATIENT");
  UUID missing = UUID.randomUUID();
  mvc.perform(delete("/api/bookings/{id}", missing).with(versionedUser(email(patient), PATIENT)).with(csrf()))
      .andExpect(status().isNotFound());
  mvc.perform(get("/api/bookings/{id}", missing).with(versionedUser(email(patient), PATIENT)))
      .andExpect(status().isNotFound());
  mvc.perform(post("/bookings/{id}/cancel", missing).with(versionedUser(email(patient), PATIENT)).with(csrf()))
      .andExpect(status().isNotFound());
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,time_zone) VALUES (?,?,'PUBLISHED','Asia/Tokyo')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)", service, profile, service);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+interval '1 day',now()+interval '1 day 30 minutes','OPEN')", slot, profile, service);
  UUID original = book(patient, slot);
  mvc.perform(get("/api/bookings/me")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/bookings/me").with(versionedUser(email(owner), PROVIDER)))
      .andExpect(status().isForbidden());
  mvc.perform(get("/api/bookings/me").with(versionedUser(email(patient), PATIENT)).param("status", "CONFIRMED"))
      .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
      .andExpect(jsonPath("$[0].id").value(original.toString()));
  mvc.perform(get("/api/bookings/me").with(versionedUser(email(patient), PATIENT)).param("status", "CANCELLED"))
      .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
  OffsetDateTime window = OffsetDateTime.now().plusDays(2);
  mvc.perform(get("/api/provider/bookings").with(versionedUser(email(owner), PROVIDER))
      .param("from", window.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
  mvc.perform(get("/api/bookings/me").with(versionedUser(email(patient), PATIENT))
      .param("from", window.toString()).param("to", window.toString())).andExpect(status().isBadRequest());
  String localTime = jdbc.queryForObject("SELECT starts_at FROM booking WHERE id=?", OffsetDateTime.class, original)
      .atZoneSameInstant(ZoneId.of("Asia/Tokyo")).format(DateTimeFormatter.ofPattern("yyyy. MM. dd. HH:mm"));
  mvc.perform(get("/bookings/{id}", original).with(versionedUser(email(patient), PATIENT)))
      .andExpect(status().isOk()).andExpect(content().string(containsString(localTime)))
      .andExpect(content().string(containsString("Asia/Tokyo")));
  mvc.perform(get("/provider/bookings").with(versionedUser(email(owner), PROVIDER)))
      .andExpect(status().isOk()).andExpect(content().string(containsString(localTime)))
      .andExpect(content().string(containsString("Asia/Tokyo")));

  mvc.perform(post("/api/provider/bookings/{id}/cancel", original).with(versionedUser(email(foreignOwner), PROVIDER))
      .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"reasonCode\":\"OTHER\"}"))
      .andExpect(status().isForbidden());
  mvc.perform(delete("/api/bookings/{id}", original).with(versionedUser(email(other), PATIENT)).with(csrf()))
      .andExpect(status().isForbidden());
  mvc.perform(delete("/api/bookings/{id}", original).with(versionedUser(email(patient), PATIENT)).with(csrf()))
      .andExpect(status().isOk());
  assertThat(jdbc.queryForObject("SELECT cancelled_at IS NOT NULL FROM booking WHERE id=?", Boolean.class, original)).isTrue();
  assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, slot)).isEqualTo("OPEN");
  mvc.perform(delete("/api/bookings/{id}", original).with(versionedUser(email(patient), PATIENT)).with(csrf()))
      .andExpect(status().isConflict());
  UUID replacement = book(other, slot);
  mvc.perform(post("/api/provider/bookings/{id}/cancel", replacement).with(versionedUser(email(owner), PROVIDER))
      .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"reasonCode\":\"OTHER\"}"))
      .andExpect(status().isOk());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE availability_slot_id=? AND status='CANCELLED'", Integer.class, slot)).isEqualTo(2);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingCancelled' AND payload->>'bookingId' IN (?,?)",
      Integer.class, original.toString(), replacement.toString())).isEqualTo(2);
  assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, slot)).isEqualTo("OPEN");

  UUID third = book(patient, slot);
  var start = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(10)) {
   var results = IntStream.range(0, 10).mapToObj(index -> executor.submit(() -> {
    start.await();
    return mvc.perform(delete("/api/bookings/{id}", third).with(versionedUser(email(patient), PATIENT)).with(csrf()))
        .andReturn().getResponse().getStatus();
   })).toList();
   start.countDown();
   int ok = 0, conflicts = 0;
   for (var result : results) {
    int status = result.get(30, TimeUnit.SECONDS);
    if (status == 200) ok++;
    if (status == 409) conflicts++;
   }
   assertThat(ok).isEqualTo(1);
   assertThat(conflicts).isEqualTo(9);
  }
  assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE event_type='BookingCancelled' AND payload->>'bookingId'=?", Integer.class, third.toString())).isEqualTo(1);

  UUID fourth = book(other, slot);
  mvc.perform(get("/bookings/mine").with(versionedUser(email(other), PATIENT)))
      .andExpect(status().isOk()).andExpect(content().string(containsString("/bookings/" + fourth + "/cancel")))
      .andExpect(content().string(containsString(localTime))).andExpect(content().string(containsString("Asia/Tokyo")))
      .andExpect(content().string(containsString("name=\"_csrf\"")));
  jdbc.update("UPDATE service_offering SET status='INACTIVE' WHERE id=?", service);
  mvc.perform(post("/bookings/{id}/cancel", fourth).with(versionedUser(email(other), PATIENT)).with(csrf()))
      .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/bookings/mine"))
      .andExpect(flash().attribute("successMessage", containsString("lemondása")));
  assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, slot)).isEqualTo("CLOSED");

  UUID pastSlot = UUID.randomUUID(), pastBooking = UUID.randomUUID();
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()-interval '2 days',now()-interval '2 days' + interval '30 minutes','BOOKED')", pastSlot, profile, service);
  jdbc.update("""
      INSERT INTO booking(id,patient_user_id,provider_profile_id,service_id,availability_slot_id,
       starts_at,ends_at,status,idempotency_key,payload_hash)
      SELECT ?,?,?,?,id,starts_at,ends_at,'CONFIRMED',?,'hash' FROM availability_slot WHERE id=?
      """, pastBooking, patient, profile, service, UUID.randomUUID(), pastSlot);
  mvc.perform(delete("/api/bookings/{id}", pastBooking).with(versionedUser(email(patient), PATIENT)).with(csrf()))
      .andExpect(status().isConflict());
  assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, pastSlot)).isEqualTo("BOOKED");
 }

 private UUID book(UUID patient, UUID slot) throws Exception {
  String body = mvc.perform(post("/api/bookings").with(versionedUser(email(patient), PATIENT)).with(csrf())
      .header("Idempotency-Key", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
      .content("{\"availabilitySlotId\":\"" + slot + "\"}"))
      .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
  return UUID.fromString(json.readTree(body).get("id").asText());
 }

 private void createUser(UUID id, String role) {
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash',?,'ACTIVE')", id, email(id), role);
 }

 private String email(UUID id) { return id + "@example.test"; }
}
