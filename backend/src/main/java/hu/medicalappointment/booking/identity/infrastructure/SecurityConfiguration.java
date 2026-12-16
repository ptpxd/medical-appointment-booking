package hu.medicalappointment.booking.identity.infrastructure;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.http.HttpStatus;
import java.util.LinkedHashMap;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {
 @Bean SecurityFilterChain security(HttpSecurity http,
     ObjectProvider<DatabaseSecurityConfiguration.AccountValidation> accountValidation,
     ObjectProvider<IdentityRateLimiter> rateLimiter) throws Exception {
  accountValidation.ifAvailable(validation ->
      http.addFilterBefore(validation.filter(), AnonymousAuthenticationFilter.class));
  rateLimiter.ifAvailable(limiter ->
      http.addFilterBefore(limiter.filter(), UsernamePasswordAuthenticationFilter.class));
  LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
  entryPoints.put(new AntPathRequestMatcher("/api/**"), new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));
  var entryPoint = new DelegatingAuthenticationEntryPoint(entryPoints);
  entryPoint.setDefaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"));
  http.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
      .authorizeHttpRequests(auth -> auth
       .requestMatchers("/actuator/health").permitAll()
       .requestMatchers("/actuator/**").hasRole("OPERATOR")
       .requestMatchers("/operator/**").hasRole("OPERATOR")
       .requestMatchers("/provider-approval/**", "/provider-approval").hasRole("PATIENT")
       .requestMatchers("/api/providers/**", "/api/recommendations", "/", "/providers/**", "/recommendations", "/recommendations/**", "/api/settlements", "/css/**", "/js/**", "/webjars/**").permitAll()
       .requestMatchers("/api/provider/**", "/provider/**").hasRole("PROVIDER")
       .requestMatchers("/api/bookings/**").hasRole("PATIENT")
       .requestMatchers("/bookings", "/bookings/**", "/reviews/**").permitAll()
       .anyRequest().permitAll())
      .exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint))
      .formLogin(login -> login.loginPage("/login").permitAll()).logout(logout -> {});
  return http.build();
 }
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
}