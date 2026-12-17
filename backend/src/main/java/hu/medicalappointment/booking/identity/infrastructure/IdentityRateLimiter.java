package hu.medicalappointment.booking.identity.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import hu.medicalappointment.booking.common.web.ProblemResponses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

public class IdentityRateLimiter {
 private static final Logger log = LoggerFactory.getLogger(IdentityRateLimiter.class);
 static final int MAX_API_BODY_BYTES = 16 * 1024;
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
    boolean api = path.startsWith("/api/");
    if (api) {
     // A JSON-törzsből olvassuk ki az e-mail címet, majd a kontroller ugyanezt a (gyorsítótárazott) törzset kapja.
     var cached = CachedBodyRequest.read(request, MAX_API_BODY_BYTES);
     if (cached == null) {
      ProblemResponses.write(response, HttpStatus.PAYLOAD_TOO_LARGE, ProblemResponses.VALIDATION, "Érvénytelen kérés",
          "A kérés túl nagy.");
      return;
     }
     request = cached;
    }
    try {
     int ipLimit = path.equals("/login") ? 60 : 30;
     boolean allowed = increment("ip:" + routeKey(path), request.getRemoteAddr()) <= ipLimit;
     String field = path.equals("/login") ? "username"
         : path.equals("/bookings") || path.equals("/api/guest-bookings") ? "guestEmail" : "email";
     String identifier = api ? ((CachedBodyRequest) request).jsonField(field) : request.getParameter(field);
     if (allowed && identifier != null && !identifier.isBlank() && !path.equals("/password/reset/form")) {
      String normalized = identifier.strip().toLowerCase(Locale.ROOT);
      if (normalized.length() > 320) normalized = "invalid-identifier";
      int accountLimit = path.equals("/login") ? 20 : 5;
      allowed = increment("account:" + routeKey(path), normalized) <= accountLimit;
     }
     if (!allowed && api) {
      response.setHeader("Retry-After", "900");
      ProblemResponses.write(response, HttpStatus.TOO_MANY_REQUESTS, ProblemResponses.TOO_MANY_REQUESTS,
          "Túl sok kérés", "Túl sok kísérlet. Kérjük, próbálja újra később.");
      return;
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
      || path.matches("/providers/[^/]+/reviews") || path.equals("/bookings/manage/reschedule")
      || path.equals("/api/guest-bookings") || path.equals("/api/guest-bookings/manage-links")
      || path.matches("/api/guest-bookings/[^/]+/reschedule") || path.matches("/api/providers/[^/]+/reviews");
 }

 /** Az azonosítót tartalmazó útvonalak közös vödröt kapnak (különben azonosítónként külön korlát lenne). */
 private static String routeKey(String path) {
  if (path.matches("/api/guest-bookings/[^/]+/reschedule")) return "/api/guest-bookings/*/reschedule";
  if (path.matches("/api/providers/[^/]+/reviews")) return "/api/providers/*/reviews";
  return path;
 }

 /** A JSON-kérés törzse egyszer beolvasva; a kontroller ugyanazt a bájtsort kapja meg. */
 static final class CachedBodyRequest extends HttpServletRequestWrapper {
  private static final ObjectMapper JSON = new ObjectMapper();
  private final byte[] body;

  private CachedBodyRequest(HttpServletRequest request, byte[] body) {
   super(request);
   this.body = body;
  }

  /** {@code null}, ha a törzs nagyobb a megengedettnél. */
  static CachedBodyRequest read(HttpServletRequest request, int maxBytes) throws IOException {
   byte[] body = request.getInputStream().readNBytes(maxBytes + 1);
   return body.length > maxBytes ? null : new CachedBodyRequest(request, body);
  }

  String jsonField(String name) {
   try {
    JsonNode node = JSON.readTree(body);
    return node != null && node.path(name).isTextual() ? node.path(name).textValue() : null;
   } catch (IOException exception) {
    return null;
   }
  }

  @Override
  public ServletInputStream getInputStream() {
   var input = new ByteArrayInputStream(body);
   return new ServletInputStream() {
    @Override public boolean isFinished() { return input.available() == 0; }
    @Override public boolean isReady() { return true; }
    @Override public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
    @Override public int read() { return input.read(); }
    @Override public int read(byte[] buffer, int offset, int length) { return input.read(buffer, offset, length); }
   };
  }

  @Override
  public BufferedReader getReader() {
   String encoding = getCharacterEncoding() == null ? StandardCharsets.UTF_8.name() : getCharacterEncoding();
   return new BufferedReader(new InputStreamReader(getInputStream(), java.nio.charset.Charset.forName(encoding)));
  }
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
