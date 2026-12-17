package hu.medicalappointment.booking.provider.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.identity.domain.User;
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

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A szolgáltatói foglaláslista az adatbázisban szűr és lapoz (spec 012, US3). */
@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ProviderBookingListIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;

 String email;
 UUID profile, service;
 OffsetDateTime base;

 @BeforeEach
 void provider() {
  UUID owner = UUID.randomUUID();
  email = owner + "@example.test";
  profile = UUID.randomUUID();
  service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, email);
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,time_zone) VALUES (?,?,'PUBLISHED','Lista rendelő','Europe/Budapest')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", service, "Lista " + service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Listavizsgálat',30,'ACTIVE',?)",
      service, profile, service);
  base = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
 }

 /** Megerősített vendégfoglalás a saját időpontjával; a név a sorrend ellenőrzéséhez. */
 UUID booking(UUID profileId, UUID serviceId, OffsetDateTime start, String guestName) {
  UUID slot = UUID.randomUUID(), id = UUID.randomUUID();
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'BOOKED')",
      slot, profileId, serviceId, start, start.plusMinutes(30));
  jdbc.update("""
      INSERT INTO booking(id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,
        payload_hash,guest_name,guest_email,privacy_accepted_at)
      VALUES (?,?,?,?,?,?,'CONFIRMED',?,'hash',?,?,now())
      """, id, profileId, serviceId, slot, start, start.plusMinutes(30), UUID.randomUUID(), guestName,
      "vendeg-" + UUID.randomUUID() + "@example.test");
  return id;
 }

 String page(String query) throws Exception {
  return mvc.perform(get("/provider/bookings" + query).with(versionedUser(email, User.Role.PROVIDER)))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
 }

 @Test
 void upcomingBookingsArePagedInTimeOrderAndForeignBookingsNeverShow() throws Exception {
  for (int day = 1; day <= 25; day++) {
   booking(profile, service, base.plusDays(day), String.format("Közelgő %02d", day));
  }
  for (int day = 1; day <= 3; day++) booking(profile, service, base.minusDays(day), "Korábbi " + day);
  UUID otherOwner = UUID.randomUUID(), otherProfile = UUID.randomUUID(), otherService = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", otherOwner, otherOwner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name) VALUES (?,?,'PUBLISHED','Másik rendelő')", otherProfile, otherOwner);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Idegen',30,'ACTIVE',?)",
      otherService, otherProfile, service);
  booking(otherProfile, otherService, base.plusDays(1), "Idegen páciens");

  String first = page("");
  assertThat(first).contains("Közelgő 01", "Közelgő 20", "Következő oldal").doesNotContain("Közelgő 21", "Korábbi 1",
      "Idegen páciens", "Előző oldal");
  assertThat(first.indexOf("Közelgő 01")).isLessThan(first.indexOf("Közelgő 02"));
  assertThat(first.split("class=\"card\"", -1)).hasSize(21);

  String second = page("?page=1");
  assertThat(second).contains("Közelgő 21", "Közelgő 25", "Előző oldal").doesNotContain("Közelgő 20", "Következő oldal");

  String past = page("?view=past");
  assertThat(past).contains("Korábbi 1", "Korábbi 3").doesNotContain("Közelgő 01", "Idegen páciens");
  assertThat(past.indexOf("Korábbi 1")).isLessThan(past.indexOf("Korábbi 3"));

  assertThat(page("?page=nem-szam")).contains("Közelgő 01");
  assertThat(page("?page=9")).contains("Nincs több foglalás", "Vissza az első oldalra").doesNotContain("Közelgő 0", "Közelgő 2");
 }

 @Test
 void apiFiltersByPeriodInTheDatabaseAndSortsByStart() throws Exception {
  UUID third = booking(profile, service, base.plusDays(3), "Harmadik nap");
  UUID first = booking(profile, service, base.plusDays(1), "Első nap");
  UUID tenth = booking(profile, service, base.plusDays(10), "Tizedik nap");

  mvc.perform(get("/api/provider/bookings").param("from", base.toString()).param("to", base.plusDays(5).toString())
          .with(versionedUser(email, User.Role.PROVIDER)))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(2))
      .andExpect(jsonPath("$[0].id").value(first.toString()))
      .andExpect(jsonPath("$[1].id").value(third.toString()));
  mvc.perform(get("/api/provider/bookings").with(versionedUser(email, User.Role.PROVIDER)))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(3))
      .andExpect(jsonPath("$[2].id").value(tenth.toString()));
 }
}
