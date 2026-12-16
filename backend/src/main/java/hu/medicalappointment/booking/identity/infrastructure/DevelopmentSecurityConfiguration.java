package hu.medicalappointment.booking.identity.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
@Profile("dev")
public class DevelopmentSecurityConfiguration {
 @Bean
 UserDetailsService developmentUsers(PasswordEncoder encoder) {
  String password = encoder.encode("local-dev-only");
  return new InMemoryUserDetailsManager(
      User.withUsername("patient@example.test").password(password).roles("PATIENT").build(),
      User.withUsername("provider@example.test").password(password).roles("PROVIDER").build());
 }
}
