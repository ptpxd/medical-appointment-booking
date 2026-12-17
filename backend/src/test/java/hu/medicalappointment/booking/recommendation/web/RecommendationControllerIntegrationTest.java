package hu.medicalappointment.booking.recommendation.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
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
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Az ajánlás gépi felülete (spec 012, US4): rangsor a teljes úton és egységes hibatest hibás kérésre. */
@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RecommendationControllerIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @Autowired RecommendationProjection projection;
 @MockitoBean OutboxPublisher outbox;

 /** Közzétett rendelő egy szolgáltatással a megadott kategóriában; visszaadja a szolgáltatás azonosítóját. */
 UUID provider(UUID category, double latitude, double longitude) {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address,latitude,longitude) VALUES (?,?,'PUBLISHED',?,'Kitalált utca 1.',?,?)",
      profile, owner, "Ajánló " + profile, latitude, longitude);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Vizsgálat',30,'ACTIVE',?)",
      service, profile, category);
  return service;
 }

 UUID slot(UUID service, OffsetDateTime start) {
  UUID slot = UUID.randomUUID();
  jdbc.update("""
      INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status)
      SELECT ?, provider_profile_id, id, ?, ?, 'OPEN' FROM service_offering WHERE id=?
      """, slot, start, start.plusMinutes(30), service);
  return slot;
 }

 JsonNode getJson(String path) throws Exception {
  return json.readTree(mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
 }

 @Test
 void singleServiceRecommendationsAreOrderedByStartAndValidated() throws Exception {
  UUID category = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", category, "Ajánló " + category);
  UUID service = provider(category, 47.53, 21.63);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).truncatedTo(ChronoUnit.HOURS);
  UUID later = slot(service, start.plusHours(2));
  UUID earlier = slot(service, start);
  projection.rebuild();

  JsonNode results = getJson("/api/recommendations?serviceId=" + service + "&latitude=47.53&longitude=21.63&radiusKm=10");
  assertThat(results).extracting(node -> node.path("slotId").asText()).containsExactly(earlier.toString(), later.toString());
  assertThat(results.get(0).path("reason").asText()).startsWith("Távolság: 0.0 km");

  // A sugáron kívül nincs találat; hibás bemenetre egységes problem+json 400.
  assertThat(getJson("/api/recommendations?serviceId=" + service + "&latitude=47.4979&longitude=19.0402&radiusKm=50")).isEmpty();
  for (String invalid : Stream.of("latitude=91", "radiusKm=0", "from=" + start + "&to=" + start).toList()) {
   mvc.perform(get("/api/recommendations?serviceId=" + service + "&" + invalid.replace("+", "%2B")))
       .andExpect(status().isBadRequest())
       .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }
 }

 @Test
 void categorySearchBreaksFullTiesDeterministically() throws Exception {
  UUID category = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", category, "Holtverseny " + category);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).truncatedTo(ChronoUnit.HOURS);
  // Két rendelő ugyanazon a ponton, ugyanabban az időpontban: a sorrendet az időpont azonosítója dönti el.
  UUID first = slot(provider(category, 47.5316, 21.6273), start);
  UUID second = slot(provider(category, 47.5316, 21.6273), start);
  projection.rebuild();

  String path = "/api/recommendations/nearby?categoryId=" + category + "&settlement=Debrecen";
  JsonNode results = getJson(path);
  var expected = Stream.of(first, second).sorted().map(UUID::toString).toList(); // UUID természetes sorrendje
  assertThat(results).extracting(node -> node.path("slotId").asText()).containsExactlyElementsOf(expected);
  assertThat(getJson(path)).isEqualTo(results);
 }

 @Test
 void providerGroupedRecommendationsShowEachProviderOnceWithItsEarliestSlots() throws Exception {
  UUID category = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", category, "Csoport " + category);
  OffsetDateTime start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(4).truncatedTo(ChronoUnit.HOURS);
  UUID near = provider(category, 47.5316, 21.6273);
  UUID far = provider(category, 47.9554, 21.7167);
  var nearSlots = Stream.iterate(0, hour -> hour + 1).limit(5).map(hour -> slot(near, start.plusHours(hour))).toList();
  UUID farSlot = slot(far, start);
  projection.rebuild();

  JsonNode groups = getJson("/api/recommendations/nearby/providers?categoryId=" + category + "&settlement=Debrecen");
  assertThat(groups).hasSize(2);
  JsonNode first = groups.get(0);
  assertThat(first.path("totalSlots").asInt()).isEqualTo(5);
  assertThat(first.path("slots")).extracting(node -> node.path("slotId").asText())
      .containsExactly(nearSlots.get(0).toString(), nearSlots.get(1).toString(), nearSlots.get(2).toString());
  assertThat(first.path("slots").get(0).path("serviceId").asText()).isEqualTo(near.toString());
  assertThat(first.path("slots").get(0).path("serviceName").asText()).isEqualTo("Vizsgálat");
  assertThat(first.path("distanceKm").decimalValue()).isLessThan(groups.get(1).path("distanceKm").decimalValue());
  assertThat(groups.get(1).path("slots")).extracting(node -> node.path("slotId").asText()).containsExactly(farSlot.toString());
  assertThat(groups.get(1).path("totalSlots").asInt()).isEqualTo(1);

  // A régi, időpontonkénti felület ugyanarra az adatra változatlanul minden időpontot külön listáz.
  assertThat(getJson("/api/recommendations/nearby?categoryId=" + category + "&settlement=Debrecen")).hasSize(6);

  // Hibás kérés: ugyanaz a mezőnkénti problem+json, mint a régi felületen.
  JsonNode problem = json.readTree(mvc.perform(get("/api/recommendations/nearby/providers?settlement=Nemlétezőfalva&from=2027-02-10&to=2027-02-01"))
      .andExpect(status().isBadRequest())
      .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
      .andReturn().getResponse().getContentAsByteArray());
  assertThat(problem.path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:validation");
  assertThat(problem.path("errors")).extracting(error -> error.path("field").asText())
      .containsExactly("categoryId", "settlement", "to");
 }
}
