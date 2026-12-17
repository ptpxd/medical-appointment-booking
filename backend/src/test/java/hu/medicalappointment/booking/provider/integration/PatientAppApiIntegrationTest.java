package hu.medicalappointment.booking.provider.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.infrastructure.BookingEmailRenderer;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import org.junit.jupiter.api.BeforeEach;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A páciensalkalmazás (spec 010) által használt nyilvános végpontok: szakembernézet, kategóriák,
 * település alapú ajánlás és a levelek alkalmazás-hivatkozása.
 */
@SpringBootTest(properties = {
    "spring.rabbitmq.dynamic=false",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-links.app-base-url=idopontfoglalo://",
    "booking.api.cors.allowed-origins=http://localhost:8081",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000",
    "booking.reviews.cleanup-initial-delay-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class PatientAppApiIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @Autowired RecommendationProjection projection;
 @Autowired JdbcTemplate jdbc;
 @Autowired ObjectMapper json;
 @Autowired EmailLinkSigner links;
 @Autowired BookingEmailRenderer emails;
 @MockitoBean OutboxPublisher outbox;
 @MockitoBean SmtpMailSender mail;

 UUID nearProvider, farProvider, draftProvider, category, otherCategory, nearService, farService;
 List<UUID> nearSlots = new ArrayList<>();

 @BeforeEach
 void providers() {
  jdbc.update("DELETE FROM notification");
  jdbc.update("DELETE FROM booking");
  jdbc.update("DELETE FROM recommendation_slot");
  jdbc.update("DELETE FROM availability_slot");
  jdbc.update("DELETE FROM review");
  jdbc.update("DELETE FROM provider_photo");
  jdbc.update("DELETE FROM service_offering");
  jdbc.update("DELETE FROM provider_profile");
  List<UUID> categories = jdbc.queryForList("SELECT id FROM service_category WHERE predefined ORDER BY name LIMIT 3", UUID.class);
  category = categories.get(0);
  otherCategory = categories.get(1);
  UUID unusedCategory = categories.get(2);
  // Debrecen (47.5333, 21.6333) közelében és Budapesten.
  nearProvider = provider("Dr. Debreceni", "PUBLISHED", 47.53, 21.63);
  farProvider = provider("Dr. Pesti", "PUBLISHED", 47.4979, 19.0402);
  draftProvider = provider("Dr. Vázlat", "DRAFT", 47.53, 21.63);
  nearService = service(nearProvider, "Fogkőeltávolítás", category);
  farService = service(farProvider, "Tömés", category);
  service(farProvider, "Kontroll", otherCategory);
  service(draftProvider, "Rejtett", unusedCategory);
  nearSlots.clear();
  nearSlots.add(slot(nearProvider, nearService, 2));
  nearSlots.add(slot(nearProvider, nearService, 1));
  slot(farProvider, farService, 1);
  jdbc.update("INSERT INTO provider_photo(id,provider_profile_id,content_type,size_bytes,caption,sort_order,created_at) "
      + "VALUES (?,?,'image/png',10,'Váró',0,now())", UUID.randomUUID(), nearProvider);
 }

 UUID provider(String name, String status, double latitude, double longitude) {
  UUID owner = UUID.randomUUID(), id = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address,latitude,longitude,public_contact) "
      + "VALUES (?,?,?,?,'4024 Debrecen, Fő utca 1.',?,?,'+36 1 234 5678')", id, owner, status, name, latitude, longitude);
  return id;
 }

 UUID service(UUID provider, String name, UUID categoryId) {
  UUID id = UUID.randomUUID();
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,?,30,'ACTIVE',?)",
      id, provider, name, categoryId);
  return id;
 }

 UUID slot(UUID provider, UUID service, int daysAhead) {
  UUID id = UUID.randomUUID();
  jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES "
      + "(?,?,?,date_trunc('hour', now()) + make_interval(days => ?),date_trunc('hour', now()) + make_interval(days => ?) + interval '30 minutes','OPEN')",
      id, provider, service, daysAhead, daysAhead);
  return id;
 }

 JsonNode getJson(String url) throws Exception {
  MvcResult result = mvc.perform(get(url)).andExpect(status().isOk()).andReturn();
  return json.readTree(result.getResponse().getContentAsByteArray());
 }

 @Test
 void providerViewsExposeOnlyPublicFieldsAndFilterByCategory() throws Exception {
  MvcResult listResult = mvc.perform(get("/api/providers")).andExpect(status().isOk()).andReturn();
  String raw = listResult.getResponse().getContentAsString();
  assertThat(raw).doesNotContain("timeZone", "status", "ownerUserId", "settlementId", "streetAddress", "Dr. Vázlat");
  JsonNode list = json.readTree(raw);
  assertThat(list).extracting(node -> node.path("name").asText()).containsExactlyInAnyOrder("Dr. Debreceni", "Dr. Pesti");
  JsonNode debreceni = null;
  for (JsonNode node : list) if (node.path("name").asText().equals("Dr. Debreceni")) debreceni = node;
  assertThat(debreceni.path("photos")).isEmpty();
  assertThat(debreceni.path("rating").isNull()).isTrue();
  assertThat(debreceni.at("/services/0/name").asText()).isEqualTo("Fogkőeltávolítás");
  assertThat(debreceni.at("/services/0/categoryId").asText()).isEqualTo(category.toString());
  assertThat(debreceni.at("/services/0/categoryName").asText()).isNotBlank();

  JsonNode filtered = getJson("/api/providers?categoryId=" + otherCategory);
  assertThat(filtered).extracting(node -> node.path("name").asText()).containsExactly("Dr. Pesti");

  JsonNode detail = getJson("/api/providers/" + nearProvider);
  assertThat(detail.path("publicContact").asText()).isEqualTo("+36 1 234 5678");
  assertThat(detail.path("bookingEnabled").asBoolean()).isTrue();
  assertThat(detail.path("locationPrecise").isBoolean()).isTrue();
  assertThat(detail.path("latitude").asDouble()).isEqualTo(47.53);
  assertThat(detail.at("/photos/0/caption").asText()).isEqualTo("Váró");
  assertThat(detail.at("/photos/0/url").asText()).matches("https?://[^/]+/providers/" + nearProvider + "/photos/[0-9a-f-]{36}");
  mvc.perform(get("/api/providers/" + draftProvider)).andExpect(status().isNotFound());
 }

 @Test
 void categoriesListOnlyThoseWithPublishedServices() throws Exception {
  JsonNode categories = getJson("/api/categories");
  assertThat(categories).extracting(node -> node.path("id").asText())
      .containsExactlyInAnyOrder(category.toString(), otherCategory.toString());
  mvc.perform(get("/api/categories").header("Origin", "http://localhost:8081"))
      .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8081"));
 }

 @Test
 void nearbyRecommendationsSortByDistanceThenTime() throws Exception {
  projection.rebuild(); // a JDBC-vel beszúrt időpontokról nem érkezik esemény
  JsonNode results = getJson("/api/recommendations/nearby?categoryId=" + category + "&settlement=Debrecen");
  assertThat(results).hasSize(3);
  assertThat(results.get(0).path("providerName").asText()).isEqualTo("Dr. Debreceni");
  assertThat(results.get(0).path("slotId").asText()).isEqualTo(nearSlots.get(1).toString());
  assertThat(results.get(1).path("slotId").asText()).isEqualTo(nearSlots.get(0).toString());
  assertThat(results.get(2).path("providerName").asText()).isEqualTo("Dr. Pesti");
  assertThat(results.get(0).path("distanceKm").asDouble()).isLessThan(results.get(2).path("distanceKm").asDouble());
  assertThat(results.get(0).path("serviceName").asText()).isEqualTo("Fogkőeltávolítás");

  // Csak holnap: a holnaputáni időpont kiesik.
  LocalDate tomorrow = LocalDate.now(ZoneId.of("Europe/Budapest")).plusDays(1);
  JsonNode window = getJson("/api/recommendations/nearby?categoryId=" + category + "&settlement=Debrecen&from="
      + tomorrow + "&to=" + tomorrow);
  assertThat(window).extracting(node -> node.path("slotId").asText()).doesNotContain(nearSlots.get(0).toString());
 }

 @Test
 void nearbyRecommendationsReportFieldErrors() throws Exception {
  MvcResult result = mvc.perform(get("/api/recommendations/nearby?settlement=Nemlétezőfalva&from=2027-02-10&to=2027-02-01"))
      .andExpect(status().isBadRequest()).andReturn();
  JsonNode problem = json.readTree(result.getResponse().getContentAsByteArray());
  assertThat(problem.path("type").asText()).isEqualTo("urn:idopontfoglalo:problem:validation");
  assertThat(problem.path("errors")).extracting(error -> error.path("field").asText())
      .containsExactly("categoryId", "settlement", "to");
  mvc.perform(get("/api/recommendations/nearby?categoryId=" + category + "&settlement=Debrecen&from=nem-datum"))
      .andExpect(status().isBadRequest());
 }

 @Test
 void bookingEmailsCarryAppLinkNextToWebLink() {
  UUID booking = UUID.randomUUID();
  jdbc.update("""
      INSERT INTO booking(id,provider_profile_id,service_id,availability_slot_id,starts_at,ends_at,status,idempotency_key,payload_hash,
       guest_name,guest_email,privacy_accepted_at,confirmation_expires_at)
      SELECT ?,provider_profile_id,service_id,id,starts_at,ends_at,'PENDING_CONFIRMATION',?,'hash','Vendég','app@example.test',now(),now() + interval '30 minutes'
      FROM availability_slot WHERE id=?
      """, booking, UUID.randomUUID(), nearSlots.get(0));
  jdbc.update("UPDATE availability_slot SET status='BOOKED' WHERE id=?", nearSlots.get(0));
  String token = links.token(EmailLinkSigner.Purpose.BOOKING_CONFIRM, booking);
  String body = emails.render(GuestBookingService.CONFIRM_EMAIL, booking, "app@example.test").orElseThrow().body();
  assertThat(body).contains("https://booking.example.test/bookings/confirm?id=" + booking + "&token=" + token);
  assertThat(body).contains("Megnyitás az alkalmazásban: idopontfoglalo://bookings/confirm?id=" + booking + "&token=" + token);
 }
}
