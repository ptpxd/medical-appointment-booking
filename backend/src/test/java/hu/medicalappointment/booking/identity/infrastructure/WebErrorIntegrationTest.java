package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.rabbitmq.dynamic=false")
@Testcontainers(disabledWithoutDocker = true)
@Import(WebErrorIntegrationTest.FailureController.class)
class WebErrorIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource
 static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired JdbcTemplate jdbc;
 @Autowired PasswordEncoder passwords;
 @MockitoBean OutboxPublisher outbox;
 @LocalServerPort int port;
 String patient, provider, operator;
 static final String PASSWORD = "web-error-test-password";

 @BeforeEach
 void accounts() {
  patient = account("PATIENT");
  provider = account("PROVIDER");
  operator = account("OPERATOR");
 }

 String account(String role) {
  String email = UUID.randomUUID() + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,?,?,'ACTIVE')",
      UUID.randomUUID(), email, passwords.encode(PASSWORD), role);
  return email;
 }

 HttpClient client() {
  return HttpClient.newBuilder().cookieHandler(new CookieManager()).followRedirects(HttpClient.Redirect.NEVER).build();
 }

 HttpResponse<String> get(HttpClient client, String path, String accept) throws Exception {
  return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
      .header("Accept", accept).GET().build(), HttpResponse.BodyHandlers.ofString());
 }

 void login(HttpClient client, String email) throws Exception {
  var page = get(client, "/login", "text/html");
  var matcher = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(page.body());
  assertThat(matcher.find()).as("login CSRF token").isTrue();
  String body = "username=" + URLEncoder.encode(email, StandardCharsets.UTF_8)
      + "&password=" + URLEncoder.encode(PASSWORD, StandardCharsets.UTF_8)
      + "&_csrf=" + URLEncoder.encode(matcher.group(1), StandardCharsets.UTF_8);
  var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/login"))
      .header("Content-Type", "application/x-www-form-urlencoded")
      .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
  assertThat(response.statusCode()).isEqualTo(302);
  assertThat(response.headers().firstValue("location")).hasValueSatisfying(value ->
      assertThat(value).doesNotContain("error"));
 }

 @Test
 void forbiddenHtmlExplainsBothReportedRoutesWithoutGrantingAccess() throws Exception {
  var guest = client();
  assertThat(get(guest, "/bookings/mine", "text/html").statusCode()).isEqualTo(302);
  var providerClient = client();
  login(providerClient, provider);
  for (String path : new String[]{"/bookings/mine", "/provider-approval"}) {
   var response = get(providerClient, path, "text/html");
   assertThat(response.statusCode()).isEqualTo(403);
   assertThat(response.body()).contains("hozzáférés", "Kezdőlap", "href=\"/provider/profile\"", "href=\"/logout\"")
       .doesNotContain("Whitelabel Error Page", "href=\"/bookings/mine\"", "href=\"/login\"");
  }
  var patientClient = client();
  login(patientClient, patient);
  assertThat(get(patientClient, "/bookings/mine", "text/html").statusCode()).isEqualTo(200);
  assertThat(get(patientClient, "/provider-approval", "text/html").statusCode()).isEqualTo(200);
 }

 @Test
 void csrfAndApiAccessRemainForbidden() throws Exception {
  assertThat(get(client(), "/api/bookings/mine", "application/json").statusCode()).isEqualTo(401);
  var client = client();
  login(client, provider);
  var forbidden = get(client, "/api/bookings/mine", "application/json");
  assertThat(forbidden.statusCode()).isEqualTo(403);
  assertThat(forbidden.headers().firstValue("content-type").orElse("")).doesNotContain("text/html");
  var csrf = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/logout"))
      .POST(HttpRequest.BodyPublishers.noBody()).header("Accept", "text/html").build(),
      HttpResponse.BodyHandlers.ofString());
  assertThat(csrf.statusCode()).isEqualTo(403);
  assertThat(csrf.body()).contains("hozzáférés").doesNotContain("Whitelabel Error Page");
 }

 @Test
 void ownershipSecurityExceptionsRenderHtmlOnlyForWebRequests() throws Exception {
  var client = client();
  var web = get(client, "/test-security-error", "text/html");
  assertThat(web.statusCode()).isEqualTo(403);
  assertThat(web.body()).contains("hozzáférés", "Kezdőlap").doesNotContain("private-owner-secret");
  var api = get(client, "/api/test-security-error", "application/json");
  assertThat(api.statusCode()).isEqualTo(403);
  assertThat(api.body()).isEmpty();
 }

 @Test
 void navigationReflectsAuthenticationAndRole() throws Exception {
  var guest = client();
  String guestPage = get(guest, "/", "text/html").body();
  assertThat(guestPage).contains("href=\"/login\"")
      .doesNotContain("href=\"/logout\"", "href=\"/bookings/mine\"",
          "href=\"/provider-approval\"", "href=\"/provider/profile\"", "href=\"/operator/provider-approvals\"");

  var patientClient = client();
  login(patientClient, patient);
  String patientPage = get(patientClient, "/", "text/html").body();
  assertThat(patientPage).contains("href=\"/logout\"", "href=\"/bookings/mine\"", "href=\"/provider-approval\"")
      .doesNotContain("href=\"/login\"", "href=\"/provider/profile\"", "href=\"/operator/provider-approvals\"");

  var providerClient = client();
  login(providerClient, provider);
  String providerPage = get(providerClient, "/", "text/html").body();
  assertThat(providerPage).contains("href=\"/logout\"", "href=\"/provider/profile\"")
      .doesNotContain("href=\"/login\"", "href=\"/bookings/mine\"", "href=\"/provider-approval\"",
          "href=\"/operator/provider-approvals\"");

  var operatorClient = client();
  login(operatorClient, operator);
  String operatorPage = get(operatorClient, "/", "text/html").body();
  assertThat(operatorPage).contains("href=\"/logout\"", "href=\"/operator/provider-approvals\"")
      .doesNotContain("href=\"/login\"", "href=\"/bookings/mine\"", "href=\"/provider-approval\"",
          "href=\"/provider/profile\"");
 }

 @Test
 void missingAndUnexpectedErrorsUseSafeHtmlAndKeepApiJson() throws Exception {
  var client = client();
  var missing = get(client, "/nonexistent-page", "text/html");
  assertThat(missing.statusCode()).isEqualTo(404);
  assertThat(missing.body()).contains("nem található", "Kezdőlap").doesNotContain("Whitelabel Error Page");

  var failure = get(client, "/test-web-error", "text/html");
  assertThat(failure.statusCode()).isEqualTo(500);
  assertThat(failure.body()).contains("hiba", "Kezdőlap")
      .doesNotContain("Whitelabel Error Page", "private-test-secret", "IllegalStateException");

  var api = get(client, "/api/nonexistent-page", "application/json");
  assertThat(api.statusCode()).isEqualTo(404);
  assertThat(api.headers().firstValue("content-type").orElse("")).contains("application/json");
  assertThat(api.body()).doesNotContain("<html", "Whitelabel Error Page");

  var apiFailure = get(client, "/api/test-web-error", "application/json");
  assertThat(apiFailure.statusCode()).isEqualTo(500);
  assertThat(apiFailure.headers().firstValue("content-type").orElse("")).contains("application/json");
  assertThat(apiFailure.body()).doesNotContain("<html", "private-test-secret", "IllegalStateException");
 }

 @TestConfiguration
 @Controller
 static class FailureController {
  @GetMapping({"/test-web-error", "/api/test-web-error"})
  @ResponseBody
  String failure() {
   throw new IllegalStateException("private-test-secret");
  }
  @GetMapping({"/test-security-error", "/api/test-security-error"})
  @ResponseBody
  String securityFailure() {
   throw new SecurityException("private-owner-secret");
  }
 }
}
