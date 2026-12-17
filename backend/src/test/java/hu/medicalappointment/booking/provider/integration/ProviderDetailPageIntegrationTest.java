package hu.medicalappointment.booking.provider.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A rendelő adatlapja valódi HTTP-n, munkamenet nélkül (spec 011). A naptár miatt hosszú oldal egy része már elküldődik,
 * mielőtt a foglalási űrlap CSRF-tokene elkészülne; ha a token (és a munkamenet) csak ekkor jönne létre, az oldal a naptár
 * után félbeszakadna, és a napra kattintás után nem jelenne meg az órás lista. MockMvc-vel ez nem látszik.
 */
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
class ProviderDetailPageIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;
 @LocalServerPort int port;

 @Test
 void detailPageWithCalendarRendersCompletelyForAVisitorWithoutSession() throws Exception {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,time_zone) VALUES (?,?,'PUBLISHED','Próba Rendelő (fiktív)','Europe/Budapest')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'Próba')", service);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Vizsgálat',30,'ACTIVE',?)", service, profile, service);
  LocalDate firstDay = LocalDate.now(ZoneId.of("Europe/Budapest")).plusDays(2);
  for (int day = 0; day < 14; day++) {
   for (int hour = 8; hour < 15; hour++) {
    var start = firstDay.plusDays(day).atTime(hour, 0).atZone(ZoneId.of("Europe/Budapest")).toOffsetDateTime();
    jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,?,?,'OPEN')",
        UUID.randomUUID(), profile, service, start, start.plusMinutes(30));
   }
  }
  LocalDate chosen = firstDay.plusDays(3);
  HttpClient visitor = HttpClient.newHttpClient();
  var response = visitor.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/providers/" + profile
      + "?serviceId=" + service + "&day=" + chosen)).header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());

  assertThat(response.statusCode()).isEqualTo(200);
  assertThat(response.body())
      .contains("calendar-grid", "Szabad időpontok: ", "class=\"hour-label\"", "Időpont lefoglalása", "name=\"_csrf\"",
          "reviews-heading", "</html>");
  // A kiválasztott nap 7 órája (08:00–15:00) külön csoportban jelenik meg.
  assertThat(response.body().split("class=\"hour-label\"", -1)).hasSize(8);
  assertThat(response.body()).contains("aria-current=\"date\"");
 }
}
