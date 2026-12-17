package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.common.web.ProblemResponses;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {
 /**
  * Fiók nélküli, munkamenetet nem használó publikus API-útvonalak (mobilkliens). Ezek nem olvasnak bejelentkezett
  * felhasználót, ezért a CSRF-védelem nem vonatkozik rájuk; a munkamenetes {@code /api/bookings/**} és
  * {@code /api/provider/**} továbbra is CSRF-védett.
  */
 static final String[] SESSIONLESS_API = {"/api/guest-bookings", "/api/guest-bookings/**", "/api/providers/*/reviews",
     "/api/reviews/**"};
 /** A böngészős kliensek (Expo web) által CORS-szal elérhető publikus útvonalak. */
 static final String[] CORS_API = {"/api/providers/**", "/api/guest-bookings", "/api/guest-bookings/**",
     "/api/reviews/**", "/api/settlements", "/api/recommendations", "/api/recommendations/nearby", "/api/recommendations/nearby/providers", "/api/categories"};

 @Bean SecurityFilterChain security(HttpSecurity http,
     ObjectProvider<DatabaseSecurityConfiguration.AccountValidation> accountValidation,
     ObjectProvider<IdentityRateLimiter> rateLimiter,
     CorsConfigurationSource publicApiCors) throws Exception {
  accountValidation.ifAvailable(validation ->
      http.addFilterBefore(validation.filter(), AnonymousAuthenticationFilter.class));
  rateLimiter.ifAvailable(limiter ->
      http.addFilterBefore(limiter.filter(), UsernamePasswordAuthenticationFilter.class));
  RequestMatcher api = new AntPathRequestMatcher("/api/**");
  LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
  entryPoints.put(api, (request, response, exception) -> ProblemResponses.write(response, HttpStatus.UNAUTHORIZED,
      ProblemResponses.UNAUTHORIZED, "Bejelentkezés szükséges", "Ehhez a művelethez be kell jelentkeznie."));
  var entryPoint = new DelegatingAuthenticationEntryPoint(entryPoints);
  entryPoint.setDefaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"));
  AccessDeniedHandler htmlDenied = new AccessDeniedHandlerImpl();
  AccessDeniedHandler denied = (request, response, exception) -> {
   if (api.matches(request)) {
    ProblemResponses.write(response, HttpStatus.FORBIDDEN, ProblemResponses.FORBIDDEN, "Nincs jogosultság",
        "Ehhez a művelethez nincs jogosultsága.");
   } else {
    htmlDenied.handle(request, response, exception);
   }
  };
  http.cors(cors -> cors.configurationSource(publicApiCors))
      .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**").ignoringRequestMatchers(SESSIONLESS_API))
      .authorizeHttpRequests(auth -> auth
       .requestMatchers("/actuator/health").permitAll()
       .requestMatchers("/actuator/**").hasRole("OPERATOR")
       .requestMatchers("/operator/**").hasRole("OPERATOR")
       .requestMatchers("/provider-approval/**", "/provider-approval").hasRole("PATIENT")
       .requestMatchers("/api/providers/**", "/api/recommendations", "/api/recommendations/nearby", "/api/recommendations/nearby/providers", "/api/categories", "/", "/providers/**", "/recommendations", "/recommendations/**", "/api/settlements", "/css/**", "/js/**", "/webjars/**").permitAll()
       .requestMatchers(SESSIONLESS_API).permitAll()
       .requestMatchers("/api/provider/**", "/provider/**").hasRole("PROVIDER")
       .requestMatchers("/api/bookings/**").hasRole("PATIENT")
       .requestMatchers("/bookings", "/bookings/**", "/reviews/**").permitAll()
       .anyRequest().permitAll())
      .exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied))
      .formLogin(login -> login.loginPage("/login").permitAll()).logout(logout -> {});
  return http.build();
 }

 /**
  * CORS csak a publikus API-ra és csak a beállított eredetekre; sütit nem enged (a publikus API nem használ
  * munkamenetet), így a munkamenetes végpontok böngészőből idegen eredetről továbbra sem érhetők el.
  */
 @Bean CorsConfigurationSource publicApiCors(@Value("${booking.api.cors.allowed-origins:}") String allowedOrigins) {
  List<String> origins = Arrays.stream(allowedOrigins.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
  var source = new UrlBasedCorsConfigurationSource();
  if (origins.isEmpty()) return source;
  var configuration = new CorsConfiguration();
  configuration.setAllowedOrigins(origins);
  configuration.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
  configuration.setAllowedHeaders(List.of("Content-Type", "Idempotency-Key", "X-Link-Token"));
  configuration.setAllowCredentials(false);
  configuration.setMaxAge(3600L);
  for (String path : CORS_API) source.registerCorsConfiguration(path, configuration);
  return source;
 }

 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
}
