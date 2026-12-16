package hu.medicalappointment.booking.notification.infrastructure;

import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Qualifier;
import io.micrometer.core.instrument.Counter;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "booking.notifications.enabled", havingValue = "true")
public class NotificationDispatcher {
 private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
 private final JdbcTemplate jdbc;
 private final SmtpMailSender sender;
 private final Counter failures;

 public NotificationDispatcher(JdbcTemplate jdbc, SmtpMailSender sender,
     @Qualifier("notificationFailureMeter") Counter failures) {
  this.jdbc = jdbc;
  this.sender = sender;
  this.failures = failures;
 }

 @Scheduled(fixedDelayString = "${booking.notifications.delay-ms:5000}",
     initialDelayString = "${booking.notifications.initial-delay-ms:5000}")
 @Transactional
 public void dispatch() {
  var pending = jdbc.query("""
      SELECT n.id, n.event_type, u.email FROM notification n
      JOIN app_user u ON u.id = n.recipient_user_id
      WHERE n.status = 'PENDING' AND n.next_attempt_at <= now()
      ORDER BY n.next_attempt_at, n.id FOR UPDATE OF n SKIP LOCKED LIMIT 20
      """, (row, index) -> new Pending(row.getObject(1, UUID.class), row.getString(2), row.getString(3)));
  for (var item : pending) {
   try {
    boolean confirmed = item.type().equals("BookingConfirmed");
    sender.send(item.id(), item.email(), confirmed ? "Időpontfoglalás" : "Időpont lemondása",
        confirmed ? "Foglalás történt. A részleteket a belépés után tekintheti meg."
            : "Egy foglalás lemondásra került. A részleteket a belépés után tekintheti meg.");
    jdbc.update("UPDATE notification SET status='SENT', accepted_at=now(), last_error=NULL WHERE id=?", item.id());
   } catch (MessagingException | IllegalStateException exception) {
    failures.increment();
    log.warn("Notification {} delivery failed ({})", item.id(), exception.getClass().getSimpleName());
    jdbc.update("""
        UPDATE notification SET attempt_count=attempt_count+1, last_error=?,
        next_attempt_at=now() + make_interval(secs => LEAST(3600, 5 * (1 << LEAST(attempt_count, 9))))
        WHERE id=?
        """, exception.getClass().getSimpleName(), item.id());
   }
  }
 }

 private record Pending(UUID id, String type, String email) {}
}
