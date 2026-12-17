package hu.medicalappointment.booking.common.application;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * E-mailben kiküldött hivatkozások aláírása. A token = HMAC(kulcs, cél + ":" + azonosító), ezért nem kell
 * tárolni; a cél elválasztja például a megerősítő és a kezelő jogot. Az érvényességet (lejárat, állapot)
 * mindig a hivatkozott rekord állapota dönti el.
 */
@Component
public class EmailLinkSigner {
 public enum Purpose {
  BOOKING_CONFIRM("booking-confirm"), BOOKING_MANAGE("booking-manage"), REVIEW_CONFIRM("review-confirm");
  private final String label;
  Purpose(String label) { this.label = label; }
 }

 private final boolean required;
 private final String key;
 private final String baseUrl;
 private final boolean allowHttp;
 private final String appBaseUrl;

 public EmailLinkSigner(@Value("${booking.guest-bookings.enabled:false}") boolean required,
     @Value("${booking.email-links.hmac-key:}") String key,
     @Value("${booking.email-links.public-base-url:}") String baseUrl,
     @Value("${booking.email-links.allow-http:false}") boolean allowHttp,
     @Value("${booking.email-links.app-base-url:}") String appBaseUrl) {
  this.required = required;
  this.key = key;
  this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
  this.allowHttp = allowHttp;
  this.appBaseUrl = appBaseUrl == null ? "" : appBaseUrl.trim();
 }

 /** Bekapcsolt vendégfoglalásnál hiányos beállítással az alkalmazás nem indul el (nem csendes kikapcsolás). */
 @PostConstruct
 void checkConfiguration() {
  if (required && !isConfigured()) {
   throw new IllegalStateException("booking.email-links.hmac-key (Base64, >= 32 bytes) and an https "
       + "booking.email-links.public-base-url are required when guest bookings are enabled");
  }
  if (!appBaseUrl.isEmpty() && !isValidAppBase(appBaseUrl)) {
   throw new IllegalStateException("booking.email-links.app-base-url must look like https://host[:port] or scheme:// "
       + "without query or fragment");
  }
 }

 /** Az alkalmazás alapcíme: webes cím (http/https, gazdanévvel) vagy saját séma (pl. {@code idopontfoglalo://}). */
 static boolean isValidAppBase(String value) {
  if (value.matches("[a-zA-Z][a-zA-Z0-9+.-]*://")) {
   // Saját séma (pl. idopontfoglalo://); webes séma gazdanév nélkül nem elég.
   return !value.equalsIgnoreCase("http://") && !value.equalsIgnoreCase("https://");
  }
  try {
   URI uri = URI.create(value);
   String scheme = uri.getScheme();
   if (scheme == null || uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getRawUserInfo() != null) return false;
   return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
  } catch (IllegalArgumentException exception) {
   return false;
  }
 }

 public boolean isConfigured() {
  try {
   if (Base64.getDecoder().decode(key).length < 32) return false;
   URI uri = URI.create(baseUrl);
   boolean schemeOk = "https".equalsIgnoreCase(uri.getScheme()) || (allowHttp && "http".equalsIgnoreCase(uri.getScheme()));
   return schemeOk && uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null
       && uri.getFragment() == null;
  } catch (IllegalArgumentException exception) {
   return false;
  }
 }

 public String token(Purpose purpose, UUID id) {
  if (!isConfigured()) throw new IllegalStateException("Email links are not configured");
  try {
   Mac mac = Mac.getInstance("HmacSHA256");
   mac.init(new SecretKeySpec(Base64.getDecoder().decode(key), "HmacSHA256"));
   return Base64.getUrlEncoder().withoutPadding().encodeToString(
       mac.doFinal((purpose.label + ":" + id).getBytes(StandardCharsets.UTF_8)));
  } catch (GeneralSecurityException exception) {
   throw new IllegalStateException("Cannot sign email link", exception);
  }
 }

 public boolean verify(Purpose purpose, UUID id, String token) {
  if (id == null || token == null || token.isBlank() || !isConfigured()) return false;
  return MessageDigest.isEqual(token(purpose, id).getBytes(StandardCharsets.US_ASCII),
      token.getBytes(StandardCharsets.US_ASCII));
 }

 /** Teljes hivatkozás, például {@code link("/bookings/confirm", BOOKING_CONFIRM, id)}. */
 public String link(String path, Purpose purpose, UUID id) {
  return baseUrl + path + "?id=" + id + "&token=" + token(purpose, id);
 }

 /**
  * Ugyanaz a hivatkozás az alkalmazás címével, ha {@code booking.email-links.app-base-url} be van állítva; az
  * alkalmazás útvonalai megegyeznek a weboldaléval. Saját sémánál a {@code idopontfoglalo://bookings/confirm} alakot adja.
  */
 public Optional<String> appLink(String path, Purpose purpose, UUID id) {
  if (appBaseUrl.isEmpty()) return Optional.empty();
  String base = appBaseUrl.endsWith("://") ? appBaseUrl : appBaseUrl.replaceAll("/+$", "");
  String appPath = base.endsWith("://") ? path.replaceFirst("^/+", "") : path;
  return Optional.of(base + appPath + "?id=" + id + "&token=" + token(purpose, id));
 }

 /** A levelekbe: a webes hivatkozás, és ha van, alatta „Megnyitás az alkalmazásban: …” sor. */
 public String linkWithApp(String path, Purpose purpose, UUID id) {
  return link(path, purpose, id) + appLink(path, purpose, id).map(app -> "\nMegnyitás az alkalmazásban: " + app).orElse("");
 }

 public String baseUrl() { return baseUrl; }
}
