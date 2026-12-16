package hu.medicalappointment.booking.common.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Kimenő levél sorba állítása a hívó tranzakciójában; a kézbesítést az {@link EmailOutboxDispatcher} végzi. */
@Component
public class EmailOutbox {
 private final JdbcTemplate jdbc;

 public EmailOutbox(JdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 public void enqueue(String kind, UUID referenceId, String recipientEmail) {
  jdbc.update("INSERT INTO email_outbox(id, kind, reference_id, recipient_email, status) VALUES (?, ?, ?, ?, 'PENDING')",
      UUID.randomUUID(), kind, referenceId, recipientEmail);
 }
}
