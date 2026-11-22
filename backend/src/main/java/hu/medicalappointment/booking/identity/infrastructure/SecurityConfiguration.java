package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.User;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {
 @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
  http.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
      .authorizeHttpRequests(auth -> auth
       .requestMatchers("/api/providers/**","/api/recommendations","/","/providers/**","/css/**","/js/**").permitAll()
       .requestMatchers("/api/provider/**").hasRole("PROVIDER")
       .requestMatchers("/api/bookings/**").hasRole("PATIENT")
       .anyRequest().permitAll())
      .formLogin(Customizer.withDefaults()).logout(Customizer.withDefaults());
  return http.build();
 }
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
}
