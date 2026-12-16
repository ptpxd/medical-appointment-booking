package hu.medicalappointment.booking.identity.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DevelopmentSecurityConfigurationTest.TestEndpoints.class)
@Import({SecurityConfiguration.class, DevelopmentSecurityConfiguration.class,
    DevelopmentSecurityConfigurationTest.TestEndpoints.class})
@ActiveProfiles("dev")
class DevelopmentSecurityConfigurationTest {
 @Autowired MockMvc mvc;

 @RestController
 static class TestEndpoints {
  @GetMapping("/provider-approval") String patient() { return "patient"; }
  @GetMapping("/provider/profile") String provider() { return "provider"; }
  @GetMapping("/providers") String publicPage() { return "public"; }
 }

 @Test
 void patientCanSignInAndAccessOnlyPatientPages() throws Exception {
  MockHttpSession session = (MockHttpSession) mvc.perform(formLogin()
      .user("patient@example.test").password("local-dev-only"))
      .andExpect(authenticated().withRoles("PATIENT"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(get("/provider-approval").session(session)).andExpect(status().isOk());
  mvc.perform(get("/provider/profile").session(session)).andExpect(status().isForbidden());
  mvc.perform(post("/logout").session(session).with(csrf())).andExpect(unauthenticated());
  assertThat(session.isInvalid()).isTrue();
  mvc.perform(get("/provider-approval")).andExpect(status().is3xxRedirection());
 }

 @Test
 void providerCanSignInAndAccessOnlyProviderPages() throws Exception {
  MockHttpSession session = (MockHttpSession) mvc.perform(formLogin()
      .user("provider@example.test").password("local-dev-only"))
      .andExpect(authenticated().withRoles("PROVIDER"))
      .andReturn().getRequest().getSession(false);
  mvc.perform(get("/provider/profile").session(session)).andExpect(status().isOk());
  mvc.perform(get("/provider-approval").session(session)).andExpect(status().isForbidden());
 }

 @Test
 void incorrectCredentialsAreRejectedAndPublicPagesRemainOpen() throws Exception {
  mvc.perform(formLogin().user("patient@example.test").password("incorrect"))
      .andExpect(unauthenticated());
  mvc.perform(formLogin().user("unknown@example.test").password("local-dev-only"))
      .andExpect(unauthenticated());
  mvc.perform(get("/providers")).andExpect(status().isOk());
 }

 @Test
 void developmentAuthenticationIsNotRegisteredWithoutDevProfile() {
  new ApplicationContextRunner().withUserConfiguration(DevelopmentSecurityConfiguration.class)
      .run(context -> assertThat(context).doesNotHaveBean(UserDetailsService.class));
 }
}
