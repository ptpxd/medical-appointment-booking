package hu.medicalappointment.booking.identity.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@Service
public class PatientRegistrationService {
 private final JdbcTemplate jdbc;
 private final PasswordEncoder passwords;

 public PatientRegistrationService(JdbcTemplate jdbc, PasswordEncoder passwords) {
  this.jdbc = jdbc;
  this.passwords = passwords;
 }

 public void register(String email, String password) {
  String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);
  if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
   throw new IllegalArgumentException("A jelszó legfeljebb 72 bájtból állhat.");
  }
  String hash = passwords.encode(password);
  jdbc.update("""
      INSERT INTO app_user(id, email, password_hash, role, status)
      VALUES (?, ?, ?, 'PATIENT', 'ACTIVE') ON CONFLICT (email) DO NOTHING
      """, UUID.randomUUID(), normalizedEmail, hash);
 }
}
