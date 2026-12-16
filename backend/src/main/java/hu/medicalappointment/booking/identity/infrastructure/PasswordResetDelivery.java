package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.application.PasswordResetTokens;
import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "booking.password-reset.enabled", havingValue = "true")
public class PasswordResetDelivery {
 private static final Logger log = LoggerFactory.getLogger(PasswordResetDelivery.class);
 private final JdbcTemplate jdbc;
 private final SmtpMailSender mail;
 private final PasswordResetTokens tokens;

 public PasswordResetDelivery(JdbcTemplate jdbc, SmtpMailSender mail, PasswordResetTokens tokens) {
  this.jdbc = jdbc;
  this.mail = mail;
  this.tokens = tokens;
 }

 @Scheduled(fixedDelayString = "${booking.password-reset.delay-ms:5000}",
     initialDelayString = "${booking.password-reset.initial-delay-ms:5000}")
 @Transactional
 public void dispatch() {
  jdbc.update("""
      UPDATE password_reset_delivery d SET status='EXPIRED'
      FROM password_reset_token t WHERE d.token_id=t.id AND d.status='PENDING'
        AND (t.used_at IS NOT NULL OR t.expires_at <= now())
      """);
  var due = jdbc.query("""
      SELECT d.token_id, u.email, t.token_hash FROM password_reset_delivery d
      JOIN password_reset_token t ON t.id=d.token_id JOIN app_user u ON u.id=t.user_id
      WHERE d.status='PENDING' AND d.next_attempt_at <= now()
        AND t.used_at IS NULL AND t.expires_at > now() AND u.status='ACTIVE'
      ORDER BY d.next_attempt_at, d.token_id FOR UPDATE OF d SKIP LOCKED LIMIT 20
      """, (row, index) -> new Pending(row.getObject(1, UUID.class), row.getString(2), row.getString(3)));
  for (var item : due) {
   try {
    if (!tokens.matches(tokens.token(item.id()), item.hash())) {
     throw new IllegalStateException("Reset signing key changed");
    }
    mail.send(item.id(), item.email(), "Jelszó visszaállítása",
        "A jelszó visszaállításához használja ezt az egyszeri, 30 percig érvényes hivatkozást:\n" + tokens.link(item.id())
            + "\nHa nem Ön kérte, hagyja figyelmen kívül ezt az üzenetet.");
    jdbc.update("UPDATE password_reset_delivery SET status='SENT', accepted_at=now(), last_error=NULL WHERE token_id=?", item.id());
   } catch (MessagingException | IllegalStateException exception) {
    log.warn("Password reset delivery {} failed ({})", item.id(), exception.getClass().getSimpleName());
    jdbc.update("""
        UPDATE password_reset_delivery SET attempt_count=attempt_count+1, last_error=?,
        next_attempt_at=now()+make_interval(secs => LEAST(300, 5 * (1 << LEAST(attempt_count, 6))))
        WHERE token_id=?
        """, exception.getClass().getSimpleName(), item.id());
   }
  }
 }

 private record Pending(UUID id, String email, String hash) {}
}
