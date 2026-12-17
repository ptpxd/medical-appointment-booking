package hu.medicalappointment.booking.availability.integration;

import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static hu.medicalappointment.booking.identity.domain.User.Role.PROVIDER;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ProviderAvailabilityIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired ServiceCategoryJpaRepository categories;
 @Autowired ManageAvailabilityService availability;
 @Autowired JdbcTemplate jdbc;
 @Autowired MockMvc mvc;
 @Autowired ManageServiceCatalog catalog;
 @Autowired ManageProviderProfileService profiles;
 @Autowired UserJpaRepository users;
 @Autowired CreateBookingService bookingService;
 @MockitoBean OutboxPublisher outboxPublisher;
 @Autowired RecommendationProjection projection;

 @Test
 void checksTimeDurationAndOverlapsAcrossServicesIncludingBookedSlots() {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'First'),(?,'Second')", first, second);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'First',30,'ACTIVE',?),(?,?,'Second',30,'ACTIVE',?)", first, profile, first, second, profile, second);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
  assertThatThrownBy(() -> availability.create(owner, profile, first, start.minusDays(3), start.minusDays(3).plusMinutes(30)))
      .isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> availability.create(owner, profile, first, start, start.plusMinutes(20)))
      .isInstanceOf(IllegalArgumentException.class);
  var slot = availability.create(owner, profile, first, start, start.plusMinutes(30));
  assertThatThrownBy(() -> availability.create(owner, profile, second, start.plusMinutes(10), start.plusMinutes(40)))
      .isInstanceOf(ManageAvailabilityService.ConflictException.class);
  jdbc.update("UPDATE availability_slot SET status='BOOKED' WHERE id=?", slot.getId());
  assertThatThrownBy(() -> availability.create(owner, profile, second, start.plusMinutes(10), start.plusMinutes(40)))
      .isInstanceOf(ManageAvailabilityService.ConflictException.class);
  assertThat(availability.create(owner, profile, second, start.plusMinutes(30), start.plusMinutes(60))).isNotNull();
 }

 @Test
 void concurrentOverlappingCreationsHaveOneWinner() throws Exception {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)", service, profile, service);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
  var gate = new CountDownLatch(1);
  try (var executor = Executors.newFixedThreadPool(2)) {
   var results = IntStream.range(0, 2).mapToObj(index -> executor.submit(() -> {
    gate.await();
    try { availability.create(owner, profile, service, start, start.plusMinutes(30)); return "created"; }
    catch (ManageAvailabilityService.ConflictException e) { return "conflict"; }
   })).toList();
   gate.countDown();
   assertThat(results.get(0).get(30, TimeUnit.SECONDS)).isIn("created", "conflict");
   assertThat(results.get(1).get(30, TimeUnit.SECONDS)).isNotEqualTo(results.get(0).get());
  }
 }

 @Test
 void bookingAndClosingTheSameSlotCannotBothSucceed() throws Exception {
   UUID owner = UUID.randomUUID(), patient = UUID.randomUUID(), profile = UUID.randomUUID();
   UUID service = UUID.randomUUID(), slot = UUID.randomUUID();
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','PATIENT','ACTIVE')",
       owner, owner + "@example.test", patient, patient + "@example.test");
   jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'PUBLISHED')", profile, owner);
   jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
   jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)", service, profile, service);
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+interval '2 days',now()+interval '2 days 30 minutes','OPEN')", slot, profile, service);
   var gate = new CountDownLatch(1);
   try (var executor = Executors.newFixedThreadPool(2)) {
    var book = executor.submit(() -> {
     gate.await();
     try { bookingService.create(patient, slot, UUID.randomUUID()); return true; }
     catch (CreateBookingService.ConflictException exception) { return false; }
    });
    var close = executor.submit(() -> {
     gate.await();
     try { availability.close(owner, profile, slot); return true; }
     catch (ManageAvailabilityService.ConflictException exception) { return false; }
    });
    gate.countDown();
    boolean booked = book.get(30, TimeUnit.SECONDS);
    assertThat(close.get(30, TimeUnit.SECONDS)).isNotEqualTo(booked);
    assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, slot))
        .isEqualTo(booked ? "BOOKED" : "CLOSED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM booking WHERE availability_slot_id=? AND status='CONFIRMED'", Integer.class, slot))
        .isEqualTo(booked ? 1 : 0);
  }
 }

 @Test
 void publicAvailabilityRequiresPublishedOwnerAndActiveServiceAndFiltersTimeWindow() throws Exception {
   UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID(), slot = UUID.randomUUID();
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
   jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,time_zone,latitude,longitude) VALUES (?,?,'PUBLISHED','Europe/Budapest',47.4979,19.0402)", profile, owner);
   jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
   jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)", service, profile, service);
   OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0);
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN'),(?,?,?,?,?,'OPEN')",
       slot, profile, service, start, start.plusMinutes(30),
       UUID.randomUUID(), profile, service, start.minusDays(3), start.minusDays(3).plusMinutes(30));
   mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.toString())
       .param("from", start.toString()).param("to", start.plusMinutes(30).toString()))
       .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
       .andExpect(jsonPath("$[0].id").value(slot.toString()))
       .andExpect(jsonPath("$[0].providerTimeZone").value("Europe/Budapest"))
       .andExpect(jsonPath("$[0].localStartsAt").exists())
       .andExpect(jsonPath("$[0].localEndsAt").exists())
       .andExpect(jsonPath("$[0].status").value("OPEN"));
   projection.rebuild(); // a JDBC-vel beszúrt időpontokról nem érkezik esemény
   mvc.perform(get("/api/recommendations").param("serviceId", service.toString())
       .param("from", start.toString()).param("to", start.plusMinutes(30).toString()))
       .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
       .andExpect(jsonPath("$[0].providerId").value(profile.toString()))
       .andExpect(jsonPath("$[0].slotId").value(slot.toString()))
       .andExpect(jsonPath("$[0].reason").exists());
   mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.toString())
       .param("from", start.toString()).param("to", start.toString())).andExpect(status().isBadRequest());
   jdbc.update("UPDATE service_offering SET status='INACTIVE' WHERE id=?", service);
   mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.toString()))
       .andExpect(status().isNotFound());
   jdbc.update("UPDATE service_offering SET status='ACTIVE' WHERE id=?", service);
   jdbc.update("UPDATE provider_profile SET status='SUSPENDED' WHERE id=?", profile);
   mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.toString()))
       .andExpect(status().isNotFound());
   mvc.perform(get("/api/providers/{id}", profile)).andExpect(status().isNotFound());
 }

 @Test
 void providerApiReportsMissingResourcesInvalidInputAndCsrfFailures() throws Exception {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID();
  String email = owner + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, email);
  mvc.perform(post("/api/provider/profile/publish").with(versionedUser(email, PROVIDER)).with(csrf()))
      .andExpect(status().isNotFound());
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", profile, owner);
  mvc.perform(post("/api/provider/profile/publish").with(versionedUser(email, PROVIDER)).with(csrf()))
      .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").exists());
  mvc.perform(post("/api/provider/services").with(versionedUser(email, PROVIDER)).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Test\",\"durationMinutes\":30}"))
      .andExpect(status().isBadRequest());
  mvc.perform(post("/api/provider/services").with(versionedUser(email, PROVIDER)).with(csrf())
      .contentType(MediaType.APPLICATION_JSON)
      .content("{\"profileId\":\"" + UUID.randomUUID() + "\",\"name\":\"Test\",\"durationMinutes\":30}"))
      .andExpect(status().isNotFound());
  mvc.perform(post("/api/provider/services").with(versionedUser(email, PROVIDER))
      .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
  mvc.perform(delete("/api/provider/availability/{id}", UUID.randomUUID()).param("profileId", profile.toString())
      .with(versionedUser(email, PROVIDER)).with(csrf())).andExpect(status().isNotFound());
 }

 @Test
 void providerCanEditOpenSlotsAndSuspendOfferingsWithoutChangingConfirmedBookings() throws Exception {
  UUID owner = UUID.randomUUID(), patient = UUID.randomUUID(), profile = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','PATIENT','ACTIVE')",
      owner, owner + "@example.test", patient, patient + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'PUBLISHED','Rendelő','Cím')", profile, owner);
  var service = catalog.create(owner, profile, "Vizsgálat", null, 30,
      categories.findByPredefinedTrueOrderByNameAsc().get(0).getId());
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var slot = availability.create(owner, profile, service.getId(), start, start.plusMinutes(30));
  var other = availability.create(owner, profile, service.getId(), start.plusHours(2), start.plusHours(2).plusMinutes(30));
  assertThatThrownBy(() -> availability.reschedule(owner, profile, slot.getId(), start.plusHours(2), start.plusHours(2).plusMinutes(30)))
      .isInstanceOf(ManageAvailabilityService.ConflictException.class);
  assertThatThrownBy(() -> availability.reschedule(UUID.randomUUID(), profile, slot.getId(), start, start.plusMinutes(30)))
      .isInstanceOf(SecurityException.class);
  availability.reschedule(owner, profile, slot.getId(), start.plusHours(1), start.plusHours(1).plusMinutes(30));
  var booking = bookingService.create(patient, slot.getId(), UUID.randomUUID());
  assertThatThrownBy(() -> availability.reschedule(owner, profile, slot.getId(), start, start.plusMinutes(30)))
      .isInstanceOf(ManageAvailabilityService.ConflictException.class);
  assertThatThrownBy(() -> catalog.update(owner, profile, service.getId(), "Vizsgálat", null, 60,
      service.getCategoryId(), ServiceOffering.Status.ACTIVE)).isInstanceOf(IllegalStateException.class);
  catalog.update(owner, profile, service.getId(), "Módosított", "Leírás", 30,
      service.getCategoryId(), ServiceOffering.Status.INACTIVE);
  mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.getId().toString()))
      .andExpect(status().isNotFound());
  assertThat(jdbc.queryForObject("SELECT status FROM booking WHERE id=?", String.class, booking.getId())).isEqualTo("CONFIRMED");
  catalog.update(owner, profile, service.getId(), "Módosított", "Leírás", 30,
      service.getCategoryId(), ServiceOffering.Status.ACTIVE);
  profiles.suspend(users.findById(owner).orElseThrow(), profile);
  mvc.perform(get("/api/providers/{id}/availability", profile).param("serviceId", service.getId().toString()))
      .andExpect(status().isNotFound());
  assertThat(jdbc.queryForObject("SELECT status FROM booking WHERE id=?", String.class, booking.getId())).isEqualTo("CONFIRMED");
  assertThat(jdbc.queryForObject("SELECT status FROM availability_slot WHERE id=?", String.class, other.getId())).isEqualTo("OPEN");
 }
}
