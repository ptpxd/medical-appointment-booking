package hu.medicalappointment.booking.identity.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class PasswordResetTokens {
 private final boolean enabled;
 private final String key;
 private final String baseUrl;

 public PasswordResetTokens(@Value("${booking.password-reset.enabled:false}") boolean enabled,
     @Value("${booking.password-reset.hmac-key:}") String key,
     @Value("${booking.password-reset.public-base-url:}") String baseUrl) {
  this.enabled = enabled;
  this.key = key;
  this.baseUrl = baseUrl;
 }

 public boolean isEnabled() { return enabled; }

 public void validateConfiguration() {
  if (!enabled) throw new IllegalStateException("Password reset is disabled");
  try {
   byte[] decoded = Base64.getDecoder().decode(key);
   URI uri = URI.create(baseUrl);
   if (decoded.length < 32 || !"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
       || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
    throw new IllegalStateException("Password reset configuration is invalid");
   }
  } catch (IllegalArgumentException exception) {
   throw new IllegalStateException("Password reset configuration is invalid", exception);
  }
 }

 public String token(UUID id) {
  validateConfiguration();
  try {
   Mac mac = Mac.getInstance("HmacSHA256");
   mac.init(new SecretKeySpec(Base64.getDecoder().decode(key), "HmacSHA256"));
   return Base64.getUrlEncoder().withoutPadding().encodeToString(
       mac.doFinal(("password-reset:" + id).getBytes(StandardCharsets.UTF_8)));
  } catch (GeneralSecurityException exception) {
   throw new IllegalStateException("Cannot generate reset token", exception);
  }
 }

 public String hash(String token) {
  try {
   return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
  } catch (GeneralSecurityException exception) {
   throw new IllegalStateException("Cannot hash reset token", exception);
  }
 }

 public boolean matches(String token, String expectedHash) {
  return MessageDigest.isEqual(hash(token).getBytes(StandardCharsets.US_ASCII),
      expectedHash.getBytes(StandardCharsets.US_ASCII));
 }

 public String link(UUID id) {
  return baseUrl.replaceAll("/+$", "") + "/password/reset/form?id=" + id + "&token=" + token(id);
 }
}
