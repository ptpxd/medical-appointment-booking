package hu.medicalappointment.booking.identity.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

public class IdentityRateLimiter {
 private static final Logger log = LoggerFactory.getLogger(IdentityRateLimiter.class);
 private final JdbcTemplate jdbc;
 private volatile byte[] secret;

 public IdentityRateLimiter(JdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 OncePerRequestFilter filter() {
  return new OncePerRequestFilter() {
   @Override
   protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
       FilterChain chain) throws ServletException, IOException {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (!"POST".equals(request.getMethod()) || !isProtectedPath(path)) {
     chain.doFilter(request, response);
     return;
    }
    try {
     int ipLimit = path.equals("/login") ? 60 : 30;
     boolean allowed = increment("ip:" + path, request.getRemoteAddr()) <= ipLimit;
     String identifier = request.getParameter(path.equals("/login") ? "username"
         : path.equals("/bookings") ? "guestEmail" : "email");
     if (allowed && identifier != null && !identifier.isBlank() && !path.equals("/password/reset/form")) {
      String normalized = identifier.strip().toLowerCase(Locale.ROOT);
      if (normalized.length() > 320) normalized = "invalid-identifier";
      int accountLimit = path.equals("/login") ? 20 : 5;
      allowed = increment("account:" + path, normalized) <= accountLimit;
     }
     if (!allowed) {
      response.setStatus(429);
      response.setHeader("Retry-After", "900");
      response.setHeader("Cache-Control", "no-store");
      response.setContentType("text/plain;charset=UTF-8");
      response.getWriter().write("Túl sok kísérlet. Kérjük, próbálja újra később.");
      return;
     }
    } catch (DataAccessException exception) {
     log.error("Identity rate limiter database unavailable", exception);
     response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
     return;
    }
    chain.doFilter(request, response);
   }
  };
 }

 private boolean isProtectedPath(String path) {
  return path.equals("/login") || path.equals("/register") || path.equals("/password/reset")
      || path.equals("/password/reset/form") || path.equals("/bookings") || path.equals("/bookings/manage-request")
      || path.matches("/providers/[^/]+/reviews");
 }

 private int increment(String kind, String value) {
  String key = key(kind, value);
  return jdbc.queryForObject("""
      INSERT INTO identity_rate_limit(bucket_key, window_started_at, request_count)
      VALUES (?, now(), 1)
      ON CONFLICT (bucket_key) DO UPDATE SET
       request_count = CASE WHEN identity_rate_limit.window_started_at <= now() - interval '15 minutes'
         THEN 1 ELSE LEAST(identity_rate_limit.request_count + 1, 1000000) END,
       window_started_at = CASE WHEN identity_rate_limit.window_started_at <= now() - interval '15 minutes'
         THEN now() ELSE identity_rate_limit.window_started_at END
      RETURNING request_count
      """, Integer.class, key);
 }

 private String key(String kind, String value) {
  try {
   Mac mac = Mac.getInstance("HmacSHA256");
   mac.init(new SecretKeySpec(secret(), "HmacSHA256"));
   return HexFormat.of().formatHex(mac.doFinal((kind + '\0' + value).getBytes(StandardCharsets.UTF_8)));
  } catch (GeneralSecurityException exception) {
   throw new IllegalStateException("Cannot initialize identity rate limiter", exception);
  }
 }

 private byte[] secret() {
  byte[] current = secret;
  if (current == null) {
   synchronized (this) {
    current = secret;
    if (current == null) {
     UUID stored = jdbc.queryForObject("SELECT secret FROM identity_rate_limit_secret WHERE id=true", UUID.class);
     current = stored.toString().getBytes(StandardCharsets.UTF_8);
     secret = current;
    }
   }
  }
  return current;
 }

 @Scheduled(fixedDelayString = "${booking.identity.rate-limit-cleanup-ms:900000}")
 public void removeExpiredBuckets() {
  jdbc.update("DELETE FROM identity_rate_limit WHERE window_started_at <= now() - interval '15 minutes'");
 }
}
