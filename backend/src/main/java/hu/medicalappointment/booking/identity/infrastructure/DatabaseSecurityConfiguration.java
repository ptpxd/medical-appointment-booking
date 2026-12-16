package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Locale;
import java.util.List;

@Configuration
@Profile("!dev")
public class DatabaseSecurityConfiguration {
 @Bean
 UserDetailsService databaseUsers(UserJpaRepository users) {
  return email -> {
   User account = users.findByEmail(email.strip().toLowerCase(Locale.ROOT))
       .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
   return new VersionedUserDetails(account.getEmail(), account.getPasswordHash(), account.getRole(),
       account.getStatus() == User.Status.ACTIVE, account.getAuthVersion());
  };
 }

 @Bean
 AccountValidation accountValidation(UserJpaRepository users) {
  return new AccountValidation(users);
 }

 @Bean
 IdentityRateLimiter identityRateLimiter(JdbcTemplate jdbc) {
  return new IdentityRateLimiter(jdbc);
 }

 record AccountValidation(UserJpaRepository users) {
  OncePerRequestFilter filter() {
   return new OncePerRequestFilter() {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
        FilterChain chain) throws ServletException, IOException {
     var authentication = SecurityContextHolder.getContext().getAuthentication();
     if (authentication != null && authentication.isAuthenticated()) {
      var account = users.findByEmail(authentication.getName());
      boolean valid = account.filter(user -> user.getStatus() == User.Status.ACTIVE
          && authentication.getPrincipal() instanceof VersionedUserDetails principal
          && principal.authVersion() == user.getAuthVersion()
          && authentication.getAuthorities().size() == 1
          && authentication.getAuthorities().stream()
              .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + user.getRole().name())))
          .isPresent();
      if (!valid) new SecurityContextLogoutHandler().logout(request, response, authentication);
     }
     chain.doFilter(request, response);
    }
   };
  }
 }

 public static class VersionedUserDetails extends org.springframework.security.core.userdetails.User {
  private final long authVersion;

  public VersionedUserDetails(String email, String password, User.Role role, boolean enabled, long authVersion) {
   super(email, password, enabled, true, true, true, List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
   this.authVersion = authVersion;
  }

  public long authVersion() { return authVersion; }
 }
}
