package hu.medicalappointment.booking.identity.application;

import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.UserJpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@Service
public class PasswordResetService {
 private final UserJpaRepository users;
 private final JdbcTemplate jdbc;
 private final PasswordEncoder passwords;
 private final PasswordResetTokens tokens;

 public PasswordResetService(UserJpaRepository users, JdbcTemplate jdbc, PasswordEncoder passwords, PasswordResetTokens tokens) {
  this.users = users;
  this.jdbc = jdbc;
  this.passwords = passwords;
  this.tokens = tokens;
 }

 @Transactional
 public void request(String email) {
  tokens.validateConfiguration();
  UUID id = UUID.randomUUID();
  String hash = tokens.hash(tokens.token(id));
  var account = users.findByEmail(email.strip().toLowerCase(Locale.ROOT));
  if (account.isEmpty()) return;
  var user = users.findForUpdate(account.get().getId()).orElseThrow();
  if (user.getStatus() != User.Status.ACTIVE) return;
  jdbc.update("UPDATE password_reset_token SET used_at=now() WHERE user_id=? AND used_at IS NULL", user.getId());
  jdbc.update("""
      INSERT INTO password_reset_token(id, user_id, token_hash, expires_at)
      VALUES (?, ?, ?, now() + interval '30 minutes')
      """, id, user.getId(), hash);
  jdbc.update("INSERT INTO password_reset_delivery(token_id, status) VALUES (?, 'PENDING')", id);
 }

 @Transactional
 public boolean complete(UUID id, String token, String password) {
  tokens.validateConfiguration();
  if (id == null || token == null || token.length() != 43 || password == null || password.length() < 12
      || password.getBytes(StandardCharsets.UTF_8).length > 72) return false;
  var ids = jdbc.query("SELECT user_id FROM password_reset_token WHERE id=?",
      (row, index) -> row.getObject(1, UUID.class), id);
  if (ids.isEmpty()) return false;
  User user = users.findForUpdate(ids.getFirst()).orElseThrow();
  var candidates = jdbc.query("""
      SELECT token_hash, expires_at > clock_timestamp() AND used_at IS NULL FROM password_reset_token WHERE id=? FOR UPDATE
      """, (row, index) -> new ResetToken(row.getString(1), row.getBoolean(2)), id);
  if (candidates.isEmpty()) return false;
  var candidate = candidates.getFirst();
  if (user.getStatus() != User.Status.ACTIVE || !candidate.valid() || !tokens.matches(token, candidate.hash())) return false;
  user.setPasswordHash(passwords.encode(password));
  user.incrementAuthVersion();
  jdbc.update("UPDATE password_reset_token SET used_at=now() WHERE user_id=? AND used_at IS NULL", user.getId());
  return true;
 }

 private record ResetToken(String hash, boolean valid) {}
}
