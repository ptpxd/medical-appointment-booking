package hu.medicalappointment.booking.recommendation.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.rabbitmq.dynamic=false")
@Testcontainers(disabledWithoutDocker = true)
class SearchPerformanceCheck {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired JdbcTemplate jdbc;
 @Autowired hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection projection;
 @Autowired ObjectMapper json;
 @LocalServerPort int port;
 @MockitoBean OutboxPublisher outbox;

 @Test
 void measuresSearchAndRecommendationP95OverHttp() throws Exception {
  UUID selectedService = null;
  for (int providerIndex = 0; providerIndex < 10; providerIndex++) {
   UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), service = UUID.randomUUID();
   if (selectedService == null) selectedService = service;
   jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')",
       owner, owner + "@example.test");
   jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address,time_zone,latitude,longitude) VALUES (?,?,'PUBLISHED','MVP rendelő','Budapest','Europe/Budapest',47.4979,19.0402)", profile, owner);
   jdbc.update("INSERT INTO service_category(id,name) VALUES (?,'MVP ellátás')", service);
   jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'MVP vizsgálat',30,'ACTIVE',?)", service, profile, service);
   for (int slot = 0; slot < 5; slot++) {
    jdbc.update("INSERT INTO availability_slot(id,provider_profile_id,service_id,starts_at,ends_at,status) VALUES (?,?,?,now()+interval '2 days'+?*interval '1 hour',now()+interval '2 days'+?*interval '1 hour'+interval '30 minutes','OPEN')",
        UUID.randomUUID(), profile, service, slot, slot);
   }
  }
  projection.rebuild(); // az ajánlás az olvasómodellből választ
  try (HttpClient client = HttpClient.newHttpClient()) {
   measure(client, "/api/providers?q=MVP", 10, "search");
   measure(client, "/api/recommendations?serviceId=" + selectedService, 5, "recommendation");
  }
 }

 private void measure(HttpClient client, String path, int expected, String label) throws Exception {
  HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
      .timeout(Duration.ofSeconds(10)).GET().build();
  long[] elapsed = new long[100];
  for (int iteration = -10; iteration < elapsed.length; iteration++) {
   long start = System.nanoTime();
   var response = client.send(request, HttpResponse.BodyHandlers.ofString());
   long duration = System.nanoTime() - start;
   assertThat(response.statusCode()).isEqualTo(200);
   assertThat(json.readTree(response.body()).size()).isEqualTo(expected);
   if (iteration >= 0) elapsed[iteration] = duration;
  }
  Arrays.sort(elapsed);
  double p95Millis = elapsed[94] / 1_000_000.0;
  System.out.printf("%s p95: %.2f ms (100 sequential requests after 10 warmups)%n", label, p95Millis);
  assertThat(p95Millis).isLessThan(1000);
 }
}
