package hu.medicalappointment.booking.common.infrastructure;

import hu.medicalappointment.booking.notification.infrastructure.SmtpMailSender;
import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A kimenő levélsor kézbesítése újrapróbálással (a jelszó-visszaállítási kézbesítés mintájára). */
@Component
@ConditionalOnProperty(name = "booking.guest-bookings.enabled", havingValue = "true")
public class EmailOutboxDispatcher {
 private static final Logger log = LoggerFactory.getLogger(EmailOutboxDispatcher.class);
 private final JdbcTemplate jdbc;
 private final SmtpMailSender mail;
 private final Map<String, EmailMessageRenderer> renderers = new HashMap<>();

 public EmailOutboxDispatcher(JdbcTemplate jdbc, SmtpMailSender mail, List<EmailMessageRenderer> renderers) {
  this.jdbc = jdbc;
  this.mail = mail;
  renderers.forEach(renderer -> renderer.kinds().forEach(kind -> this.renderers.put(kind, renderer)));
 }

 @Scheduled(fixedDelayString = "${booking.email-outbox.delay-ms:3000}",
     initialDelayString = "${booking.email-outbox.initial-delay-ms:3000}")
 @Transactional
 public void dispatch() {
  var due = jdbc.query("""
      SELECT id, kind, reference_id, recipient_email FROM email_outbox
      WHERE status = 'PENDING' AND next_attempt_at <= now()
      ORDER BY next_attempt_at, id FOR UPDATE SKIP LOCKED LIMIT 20
      """, (row, index) -> new Pending(row.getObject(1, UUID.class), row.getString(2),
      row.getObject(3, UUID.class), row.getString(4)));
  for (var item : due) {
   try {
    var renderer = renderers.get(item.kind());
    if (renderer == null) throw new IllegalStateException("No renderer for " + item.kind());
    var message = renderer.render(item.kind(), item.referenceId(), item.recipient());
    if (message.isEmpty()) {
     jdbc.update("UPDATE email_outbox SET status='DISCARDED' WHERE id=?", item.id());
     continue;
    }
    mail.send(item.id(), item.recipient(), message.get().subject(), message.get().body());
    jdbc.update("UPDATE email_outbox SET status='SENT', accepted_at=now(), last_error=NULL WHERE id=?", item.id());
   } catch (MessagingException | RuntimeException exception) {
    log.warn("Email outbox {} delivery failed ({})", item.id(), exception.getClass().getSimpleName());
    jdbc.update("""
        UPDATE email_outbox SET attempt_count=attempt_count+1, last_error=?,
        next_attempt_at=now()+make_interval(secs => LEAST(300, 5 * (1 << LEAST(attempt_count, 6))))
        WHERE id=?
        """, exception.getClass().getSimpleName(), item.id());
   }
  }
 }

 private record Pending(UUID id, String kind, UUID referenceId, String recipient) {}
}
