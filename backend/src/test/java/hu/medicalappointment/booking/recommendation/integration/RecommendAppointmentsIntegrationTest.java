package hu.medicalappointment.booking.recommendation.integration;

import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.recommendation.application.RecommendAppointmentsService;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RecommendAppointmentsIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired RecommendAppointmentsService recommendations;
 @Autowired RecommendationProjection projection;
 @Autowired ManageAvailabilityService availability;
 @Autowired JdbcTemplate jdbc;
 @Autowired MockMvc mvc;
 @MockitoBean OutboxPublisher outboxPublisher;

 @Test
 void returnsOnlyFutureOpenSlotsOfThePublishedOwnerAndActiveService() {
  UUID owner = UUID.randomUUID(), otherOwner = UUID.randomUUID();
  UUID profile = UUID.randomUUID(), otherProfile = UUID.randomUUID();
  UUID service = UUID.randomUUID(), validSlot = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE'),(?,?,'hash','PROVIDER','ACTIVE')",
      owner, owner + "@example.test", otherOwner, otherOwner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,latitude,longitude) VALUES (?,?,'PUBLISHED',47.5,19),(?,?,'PUBLISHED',47.5,19)",
      profile, owner, otherProfile, otherOwner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Test')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Test',30,'ACTIVE',?)",
      service, profile, service);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).truncatedTo(ChronoUnit.SECONDS);
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN'),(?,?,?,?,?,'OPEN'),(?,?,?,?,?,'OPEN'),(?,?,?,?,?,'CLOSED')",
      validSlot, profile, service, start, start.plusMinutes(30),
      UUID.randomUUID(), otherProfile, service, start.plusHours(1), start.plusHours(1).plusMinutes(30),
      UUID.randomUUID(), profile, service, start.minusDays(4), start.minusDays(4).plusMinutes(30),
      UUID.randomUUID(), profile, service, start.plusHours(2), start.plusHours(2).plusMinutes(30));

  projection.rebuild();
  var results = recommendations.recommend(service, 47.5, 19, 1, start, start.plusHours(3));
  assertThat(results).hasSize(1);
  assertThat(results.getFirst().providerId()).isEqualTo(profile);
  assertThat(results.getFirst().slotId()).isEqualTo(validSlot);
  assertThat(recommendations.recommend(service, 47.5, 19, 1, start, start.plusMinutes(30))).hasSize(1);
  assertThat(recommendations.recommend(service, 47.5, 19, 1, start.plusSeconds(1), start.plusHours(3))).isEmpty();
  jdbc.update("UPDATE service_offering SET status='INACTIVE' WHERE id=?", service);
  assertThat(recommendations.recommend(service, 47.5, 19, 1, start, start.plusHours(3))).isEmpty();
  jdbc.update("UPDATE service_offering SET status='ACTIVE' WHERE id=?", service);
  jdbc.update("UPDATE provider_profile SET status='SUSPENDED' WHERE id=?", profile);
  assertThat(recommendations.recommend(service, 47.5, 19, 1, start, start.plusHours(3))).isEmpty();
 }

 @Test
 void rejectsInvalidSearchBounds() {
  UUID id = UUID.randomUUID();
  assertThatThrownBy(() -> recommendations.recommend(id, 91, 19, 1, null, null)).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> recommendations.recommend(id, 47, Double.NaN, 1, null, null)).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> recommendations.recommend(id, 47, 19, -1, null, null)).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> recommendations.recommend(id, 47, 19, 0, null, null)).isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> recommendations.recommend(id, 47, 19, 501, null, null)).isInstanceOf(IllegalArgumentException.class);
  var now = OffsetDateTime.now(ZoneOffset.UTC);
  assertThatThrownBy(() -> recommendations.recommend(id, 47, 19, 1, now, now)).isInstanceOf(IllegalArgumentException.class);
 }

 @Test
 void categorySearchComparesPublishedProvidersWithTheirOwnOfferings() throws Exception {
  UUID category = UUID.randomUUID(), otherCategory = UUID.randomUUID();
  UUID owner1 = UUID.randomUUID(), owner2 = UUID.randomUUID(), owner3 = UUID.randomUUID();
  UUID profile1 = UUID.randomUUID(), profile2 = UUID.randomUUID(), profile3 = UUID.randomUUID();
  UUID service1 = UUID.randomUUID(), service2 = UUID.randomUUID(), service3 = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Közös'),(?,'Másik')", category, otherCategory);
  for (UUID owner : new UUID[]{owner1, owner2, owner3}) {
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  }
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,latitude,longitude) VALUES "
      + "(?,?,'PUBLISHED','Közeli rendelő',47.5,19),(?,?,'PUBLISHED','Távoli rendelő',47.6,19),(?,?,'PUBLISHED','Más ellátás',47.5,19)",
      profile1, owner1, profile2, owner2, profile3, owner3);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES "
      + "(?,?,'Első ellátás',30,'ACTIVE',?),(?,?,'Második ellátás',30,'ACTIVE',?),(?,?,'Harmadik',30,'ACTIVE',?)",
      service1, profile1, category, service2, profile2, category, service3, profile3, otherCategory);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).truncatedTo(ChronoUnit.SECONDS);
  for (UUID[] pair : new UUID[][]{{profile1, service1}, {profile2, service2}, {profile3, service3}}) {
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN')",
       UUID.randomUUID(), pair[0], pair[1], start, start.plusMinutes(30));
  }
  projection.rebuild();
  String page = mvc.perform(get("/recommendations").param("categoryId", category.toString()).param("search", "1")
      .param("settlement", "Budapest").param("radiusKm", "50"))
      .andExpect(status().isOk()).andExpect(content().string(containsString("Közeli rendelő")))
      .andExpect(content().string(containsString("Távoli rendelő")))
      .andExpect(content().string(not(containsString("Más ellátás"))))
      .andReturn().getResponse().getContentAsString();
  assertThat(page).contains("/providers/" + profile1 + "?serviceId=" + service1)
      .contains("/providers/" + profile2 + "?serviceId=" + service2);
  assertThat(page.indexOf("Közeli rendelő")).isLessThan(page.indexOf("Távoli rendelő"));
 }

 /** Spec 012, US1: az olvasómodellből választott jelöltet mindig az élő adat dönti el; szolgáltatói művelet után azonnal friss. */
 @Test
 void readModelIsRefreshedByProviderActionsAndNeverShowsUnbookableSlots() {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,latitude,longitude) VALUES (?,?,'PUBLISHED',46.25,20.14)", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Olvasómodell')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Vizsgálat',30,'ACTIVE',?)",
      service, profile, service);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(4).truncatedTo(ChronoUnit.SECONDS);

  // Új időpont a szolgáltatói műveleten keresztül: a véglegesítés után azonnal ajánlható, újraépítés nélkül.
  var slot = availability.create(owner, profile, service, start, start.plusMinutes(30)).getId();
  assertThat(recommendations.recommend(service, 46.25, 20.14, 5, null, null))
      .extracting(candidate -> candidate.slotId()).containsExactly(slot);

  // Az olvasómodell még szabadnak tudja, de élőben foglalt: nem jelenhet meg; újra szabadon ismét igen.
  jdbc.update("UPDATE availability_slot SET status='BOOKED' WHERE id=?", slot);
  assertThat(slotsInReadModel(slot)).isEqualTo(1);
  assertThat(recommendations.recommend(service, 46.25, 20.14, 5, null, null)).isEmpty();
  jdbc.update("UPDATE availability_slot SET status='OPEN' WHERE id=?", slot);
  assertThat(recommendations.recommend(service, 46.25, 20.14, 5, null, null)).hasSize(1);

  // A rendelő élő helye számít: ha elköltözik a keresési sugáron kívülre, a régi vetületi koordináta nem téveszt meg.
  jdbc.update("UPDATE provider_profile SET latitude=47.5, longitude=19.0 WHERE id=?", profile);
  assertThat(recommendations.recommend(service, 46.25, 20.14, 5, null, null)).isEmpty();
  jdbc.update("UPDATE provider_profile SET latitude=46.25, longitude=20.14 WHERE id=?", profile);

  // Lezárás után azonnal eltűnik az olvasómodellből is.
  availability.close(owner, profile, slot);
  assertThat(slotsInReadModel(slot)).isZero();
  assertThat(recommendations.recommend(service, 46.25, 20.14, 5, null, null)).isEmpty();

  // A vetület származtatott adat: a forrás törlését nem akadályozza (ON DELETE CASCADE).
  availability.create(owner, profile, service, start.plusHours(1), start.plusHours(1).plusMinutes(30));
  projection.rebuild();
  jdbc.update("DELETE FROM availability_slot WHERE provider_profile_id=?", profile);
  jdbc.update("DELETE FROM service_offering WHERE id=?", service);
  jdbc.update("DELETE FROM provider_profile WHERE id=?", profile);
  assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_projection WHERE provider_profile_id=?", Integer.class, profile)).isZero();
 }

 private int slotsInReadModel(UUID slot) {
  return jdbc.queryForObject("SELECT count(*) FROM recommendation_slot WHERE id=?", Integer.class, slot);
 }
}
