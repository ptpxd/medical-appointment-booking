package hu.medicalappointment.booking.identity.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.rabbitmq.dynamic=false", "booking.notifications.enabled=false",
    "booking.recommendations.events-enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers(disabledWithoutDocker = true)
class DevelopmentLoginIntegrationTest {
 @Container
 static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

 @DynamicPropertySource
 static void database(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }

 @Autowired MockMvc mvc;

 @Test
 void bothDevelopmentUsersReachTheirRealPages() throws Exception {
  MockHttpSession patient = (MockHttpSession) mvc.perform(formLogin()
      .user("patient@example.test").password("local-dev-only"))
      .andExpect(authenticated().withRoles("PATIENT"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(get("/provider-approval").session(patient)).andExpect(status().isOk());

  MockHttpSession provider = (MockHttpSession) mvc.perform(formLogin()
      .user("provider@example.test").password("local-dev-only"))
      .andExpect(authenticated().withRoles("PROVIDER"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(get("/provider/profile").session(provider)).andExpect(status().isOk());
 }
}
