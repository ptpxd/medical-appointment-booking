package hu.medicalappointment.booking.recommendation.web;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Webes ajánlás rendelőnként (spec 013, US1): kártyák, időpontgombok és az adatlap előválasztása, valódi HTTP-n. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.rabbitmq.dynamic=false",
    "booking.guest-bookings.enabled=true",
    "booking.mail.host=smtp.example.test",
    "booking.mail.from=noreply@example.test",
    "booking.email-links.hmac-key=ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==",
    "booking.email-links.public-base-url=https://booking.example.test",
    "booking.email-outbox.initial-delay-ms=3600000",
    "booking.guest-bookings.expiry-initial-delay-ms=3600000"})
@Testcontainers(disabledWithoutDocker = true)
class RecommendationPageIntegrationTest {
 static final ZoneId BUDAPEST = ZoneId.of("Europe/Budapest");
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired JdbcTemplate jdbc;
 @Autowired RecommendationProjection projection;
 @MockitoBean OutboxPublisher outbox;
 @LocalServerPort int port;
 final HttpClient visitor = HttpClient.newHttpClient();

 record Provider(UUID profile, UUID service) {}

 Provider provider(UUID category, String name, double latitude, double longitude) {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address,latitude,longitude,time_zone) VALUES (?,?,'PUBLISHED',?,'Kitalált utca 1.',?,?,'Europe/Budapest')",
      profile, owner, name, latitude, longitude);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Csoportvizsgálat',30,'ACTIVE',?)",
      service, profile, category);
  return new Provider(profile, service);
 }

 List<UUID> slots(Provider provider, LocalDate day, int count) {
  List<UUID> ids = new ArrayList<>();
  for (int hour = 8; hour < 8 + count; hour++) {
   UUID id = UUID.randomUUID();
   var start = day.atTime(hour, 0).atZone(BUDAPEST).toOffsetDateTime();
   jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN')",
       id, provider.profile(), provider.service(), start, start.plusMinutes(30));
   ids.add(id);
  }
  return ids;
 }

 String get(String path) throws Exception {
  var response = visitor.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
      .header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());
  assertThat(response.statusCode()).isEqualTo(200);
  return response.body();
 }

 static int count(String text, String needle) { return text.split(Pattern.quote(needle), -1).length - 1; }

 @Test
 void eachProviderAppearsOnceWithItsEarliestSlotsAndASlotOpensPreselectedOnTheDetailPage() throws Exception {
  UUID category = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,?)", category, "Csoport " + category);
  LocalDate day = LocalDate.now(BUDAPEST).plusDays(3);
  Provider near = provider(category, "Közeli Rendelő (fiktív)", 47.5316, 21.6273);
  Provider far = provider(category, "Távoli Rendelő (fiktív)", 47.9554, 21.7167);
  List<UUID> nearSlots = slots(near, day, 5);
  slots(far, day, 1);
  projection.rebuild();

  String page = get("/recommendations?categoryId=" + category + "&settlement=Debrecen&search=1");
  String results = page.substring(page.indexOf("aria-label=\"Ajánlott rendelők\""));
  assertThat(count(results, "class=\"card\"")).isEqualTo(2);
  assertThat(results.indexOf("Közeli Rendelő")).isLessThan(results.indexOf("Távoli Rendelő"));
  assertThat(count(results, "class=\"slot-link\"")).isEqualTo(3 + 1);
  assertThat(results).contains("Összes időpont (5)").doesNotContain("Összes időpont (1)");
  assertThat(results).contains("slotId=" + nearSlots.get(0), "slotId=" + nearSlots.get(2))
      .doesNotContain("slotId=" + nearSlots.get(3));

  // A harmadik (10:00-s) időpont gombja az adatlapon azt az időpontot jelöli ki, nem a nap elsőjét.
  var link = Pattern.compile("href=\"([^\"]*slotId=" + nearSlots.get(2) + ")\"").matcher(results);
  assertThat(link.find()).isTrue();
  assertThat(link.group(1)).contains("day=" + day);
  String detail = get(link.group(1).replace("&amp;", "&"));
  assertThat(detail).contains("value=\"" + nearSlots.get(2) + "\" required checked=\"checked\"")
      .doesNotContain("value=\"" + nearSlots.get(0) + "\" required checked=\"checked\"");

  // Hibás vagy ismeretlen előválasztás: az oldal megnyílik, a legkorábbi nap első időpontja marad kiválasztva.
  for (String invalid : List.of("nem-azonosito", UUID.randomUUID().toString())) {
   String fallback = get("/providers/" + near.profile() + "?serviceId=" + near.service() + "&slotId=" + invalid);
   assertThat(fallback).contains("value=\"" + nearSlots.get(0) + "\" required checked=\"checked\"");
  }
 }
}
