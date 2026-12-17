package hu.medicalappointment.booking.common.web;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Az API egységes hibaformája (spec 009, US3); a vendégfoglalás itt szándékosan ki van kapcsolva. */
@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@Import(ApiProblemIntegrationTest.FailingController.class)
class ApiProblemIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;
 @MockitoBean OutboxPublisher outbox;

 /** Csak tesztben: a REST-kontrolleren keletkező adatbázis- és váratlan hibák utánzása. */
 @RestController
 static class FailingController {
  @GetMapping("/api/providers/test-failures/unique")
  void unique() { throw new DataIntegrityViolationException("duplicate key value violates unique constraint \"secret_index\""); }

  @GetMapping("/api/providers/test-failures/unexpected")
  void unexpected() { throw new IllegalStateException("internal detail: SELECT * FROM secret"); }
 }

 static void assertProblem(MvcResult result, int status, String type) throws Exception {
  assertThat(result.getResponse().getStatus()).isEqualTo(status);
  assertThat(result.getResponse().getContentType()).startsWith("application/problem+json");
  assertThat(result.getResponse().getContentAsString())
      .contains("\"type\":\"urn:idopontfoglalo:problem:" + type + "\"").contains("\"title\"").contains("\"detail\"");
 }

 @Test
 void uniqueViolationIsConflictNotServerError() throws Exception {
  MvcResult result = mvc.perform(get("/api/providers/test-failures/unique")).andReturn();
  assertProblem(result, 409, "conflict");
  assertThat(result.getResponse().getContentAsString()).doesNotContain("secret_index", "duplicate key");
 }

 @Test
 void unexpectedErrorHidesInternals() throws Exception {
  MvcResult result = mvc.perform(get("/api/providers/test-failures/unexpected")).andReturn();
  assertProblem(result, 500, "internal");
  assertThat(result.getResponse().getContentAsString()).doesNotContain("SELECT", "secret", "IllegalStateException", "trace");
 }

 @Test
 void disabledGuestBookingIsUnavailable() throws Exception {
  assertProblem(mvc.perform(post("/api/guest-bookings").header("Idempotency-Key", UUID.randomUUID().toString())
      .contentType(MediaType.APPLICATION_JSON)
      .content("{\"availabilitySlotId\":\"" + UUID.randomUUID() + "\",\"guestName\":\"A\",\"guestEmail\":\"a@example.test\",\"privacyAccepted\":true}"))
      .andReturn(), 503, "unavailable");
  assertProblem(mvc.perform(post("/api/guest-bookings/manage-links").contentType(MediaType.APPLICATION_JSON)
      .content("{\"email\":\"a@example.test\"}")).andReturn(), 503, "unavailable");
  assertProblem(mvc.perform(post("/api/providers/" + UUID.randomUUID() + "/reviews").contentType(MediaType.APPLICATION_JSON)
      .content("{\"nickname\":\"Teszt\",\"rating\":5,\"body\":\"Jó\",\"email\":\"a@example.test\"}")).andReturn(), 503, "unavailable");
 }

 @Test
 void notFoundAndAuthenticationErrorsUseTheSameShape() throws Exception {
  assertProblem(mvc.perform(get("/api/providers/" + UUID.randomUUID())).andReturn(), 404, "not-found");
  assertProblem(mvc.perform(get("/api/guest-bookings/" + UUID.randomUUID()).header("X-Link-Token", "x")).andReturn(), 404, "not-found");
  assertProblem(mvc.perform(get("/api/bookings/me")).andReturn(), 401, "unauthorized");
  assertProblem(mvc.perform(get("/api/providers").param("q", "x".repeat(200))).andReturn(), 400, "validation");
  mvc.perform(get("/api/providers/" + UUID.randomUUID() + "/reviews"))
      .andExpect(status().isNotFound()).andExpect(jsonPath("$.title").value("Nem található"));
 }

 @Test
 void htmlPagesKeepTheirOwnErrorHandling() throws Exception {
  MvcResult result = mvc.perform(get("/bookings/manage").param("id", UUID.randomUUID().toString()).param("token", "x")
      .accept(MediaType.TEXT_HTML)).andReturn();
  assertThat(result.getResponse().getStatus()).isEqualTo(404);
  assertThat(String.valueOf(result.getResponse().getContentType())).doesNotContain("problem+json");
 }
}
