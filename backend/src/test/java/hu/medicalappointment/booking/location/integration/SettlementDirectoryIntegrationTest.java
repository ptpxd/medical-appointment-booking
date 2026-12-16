package hu.medicalappointment.booking.location.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import hu.medicalappointment.booking.location.application.SettlementDirectory;
import hu.medicalappointment.booking.location.domain.Settlement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SettlementDirectoryIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired SettlementDirectory directory;
 @Autowired MockMvc mvc;
 @MockitoBean OutboxPublisher outbox;

 @Test
 void migrationLoadsHungarianSettlements() {
  Settlement debrecen = directory.resolve("4000 Debrecen");
  assertThat(debrecen.getLatitude()).isBetween(47.4, 47.7);
  assertThat(debrecen.getLongitude()).isBetween(21.5, 21.8);
  assertThat(directory.resolve("  4000   debrecen ").getId()).isEqualTo(debrecen.getId());
 }

 @Test
 void nameAloneIsAcceptedOnlyWhenUnambiguous() {
  // Budapest minden kerületi irányítószáma ugyanarra a pontra esik, ezért név szerint is egyértelmű.
  assertThat(directory.resolve("Budapest").getName()).isEqualTo("Budapest");
  assertThatThrownBy(() -> directory.resolve("Nemletezofalva")).hasMessageContaining("nem található");
  assertThatThrownBy(() -> directory.resolve("")).hasMessageContaining("Adja meg");
  assertThatThrownBy(() -> directory.resolve("9999 Budapest")).hasMessageContaining("nem található");
 }

 @Test
 void searchSuggestsByNamePrefixOrPostalCode() throws Exception {
  assertThat(directory.search("Debr")).extracting(Settlement::getName).contains("Debrecen");
  assertThat(directory.search("40")).isNotEmpty().allMatch(s -> s.getPostalCode().startsWith("40"));
  assertThat(directory.search("%%")).isEmpty();
  assertThat(directory.search("D")).isEmpty();
  mvc.perform(get("/api/settlements").param("q", "Kővágó"))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("Kővágótöttös")));
 }
}
