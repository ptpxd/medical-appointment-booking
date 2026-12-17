package hu.medicalappointment.booking.provider.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.identity.domain.User;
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

import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A szolgáltató teljes útja a gépi felületen (spec 012, US4/US5): profil mentése a településlistával és pontos hellyel,
 * közzététel, megjelenés a nyilvános listában és a térképoldalon, majd felfüggesztés után eltűnés.
 */
@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ProviderWorkflowIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @MockitoBean OutboxPublisher outbox;

 String saveProfile(String email, String body) throws Exception {
  return mvc.perform(put("/api/provider/profile").with(versionedUser(email, User.Role.PROVIDER)).with(csrf())
          .contentType(MediaType.APPLICATION_JSON).content(body))
      .andReturn().getResponse().getContentAsString();
 }

 int saveStatus(String email, String body) throws Exception {
  return mvc.perform(put("/api/provider/profile").with(versionedUser(email, User.Role.PROVIDER)).with(csrf())
      .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
 }

 JsonNode publicList() throws Exception {
  return json.readTree(mvc.perform(get("/api/providers").param("q", "Munkafolyamat"))
      .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
 }

 @Test
 void providerSavesPublishesAppearsPubliclyAndDisappearsWhenSuspended() throws Exception {
  UUID owner = UUID.randomUUID();
  String email = owner + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, email);

  // Település + utcacím + pontos hely (Debrecen belvárosa, a település középpontjától ~1 km).
  JsonNode saved = json.readTree(saveProfile(email, """
      {"displayName":"Munkafolyamat Rendelő (fiktív)","description":"Teszt","publicContact":"+36 1 555 0100",
       "settlement":"Debrecen","streetAddress":"Kitalált utca 1.","latitude":47.5289,"longitude":21.6254}
      """));
  UUID profile = UUID.fromString(saved.path("id").asText());
  assertThat(saved.path("address").asText()).endsWith("Debrecen, Kitalált utca 1.");
  assertThat(saved.path("timeZone").asText()).isEqualTo("Europe/Budapest");
  assertThat(saved.path("latitude").asDouble()).isEqualTo(47.5289);
  assertThat(jdbc.queryForObject("SELECT location_precise FROM provider_profile WHERE id=?", Boolean.class, profile)).isTrue();

  // A szabályokat a gépi felület sem kerülheti meg: túl távoli jelölő, ismeretlen település, fél koordináta.
  assertThat(saveStatus(email, """
      {"displayName":"Munkafolyamat Rendelő (fiktív)","settlement":"Debrecen","latitude":47.4979,"longitude":19.0402}
      """)).isEqualTo(400);
  assertThat(saveStatus(email, """
      {"displayName":"Munkafolyamat Rendelő (fiktív)","settlement":"Nemlétezőfalva"}
      """)).isEqualTo(400);
  assertThat(saveStatus(email, """
      {"displayName":"Munkafolyamat Rendelő (fiktív)","settlement":"Debrecen","latitude":47.53}
      """)).isEqualTo(400);
  assertThat(jdbc.queryForObject("SELECT latitude FROM provider_profile WHERE id=?", Double.class, profile)).isEqualTo(47.5289);

  // Közzététel előtt nem nyilvános; utána a listában és a térképoldalon is megjelenik, pontos helyként.
  assertThat(publicList()).isEmpty();
  mvc.perform(post("/api/provider/profile/publish").with(versionedUser(email, User.Role.PROVIDER)).with(csrf()))
      .andExpect(status().isOk());
  JsonNode listed = publicList();
  assertThat(listed).hasSize(1);
  assertThat(listed.get(0).path("id").asText()).isEqualTo(profile.toString());
  assertThat(listed.get(0).path("locationPrecise").asBoolean()).isTrue();
  String map = mvc.perform(get("/providers/{id}/map", profile)).andExpect(status().isOk())
      .andReturn().getResponse().getContentAsString();
  assertThat(map).contains("data-precise=\"true\"", "Munkafolyamat Rendelő (fiktív)");

  // Felfüggesztés után sem a listában, sem az adatlapon nem érhető el.
  mvc.perform(post("/provider/profile/suspend").with(versionedUser(email, User.Role.PROVIDER)).with(csrf()))
      .andExpect(status().is3xxRedirection());
  assertThat(publicList()).isEmpty();
  mvc.perform(get("/api/providers/{id}", profile)).andExpect(status().isNotFound());
 }
}
