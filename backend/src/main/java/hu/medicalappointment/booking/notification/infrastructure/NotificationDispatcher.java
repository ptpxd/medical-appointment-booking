package hu.medicalappointment.booking.notification.infrastructure;

import hu.medicalappointment.booking.booking.infrastructure.BookingEmailRenderer;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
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
 private final BookingJpaRepository bookings;
 private final BookingEmailRenderer bookingText;

 public NotificationDispatcher(JdbcTemplate jdbc, SmtpMailSender sender,
     @Qualifier("notificationFailureMeter") Counter failures, BookingJpaRepository bookings,
     BookingEmailRenderer bookingText) {
  this.jdbc = jdbc;
  this.sender = sender;
  this.failures = failures;
  this.bookings = bookings;
  this.bookingText = bookingText;
 }

 @Scheduled(fixedDelayString = "${booking.notifications.delay-ms:5000}",
     initialDelayString = "${booking.notifications.initial-delay-ms:5000}")
 @Transactional
 public void dispatch() {
  var pending = jdbc.query("""
      SELECT n.id, n.event_type, COALESCE(u.email, n.recipient_email), n.booking_id, n.recipient_email IS NOT NULL
      FROM notification n LEFT JOIN app_user u ON u.id = n.recipient_user_id
      WHERE n.status = 'PENDING' AND n.next_attempt_at <= now()
      ORDER BY n.next_attempt_at, n.id FOR UPDATE OF n SKIP LOCKED LIMIT 20
      """, (row, index) -> new Pending(row.getObject(1, UUID.class), row.getString(2), row.getString(3),
      row.getObject(4, UUID.class), row.getBoolean(5)));
  for (var item : pending) {
   try {
    sender.send(item.id(), item.email(), subject(item.type()), body(item));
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

 /** Magyar szöveg a foglalás részleteivel; a vendég páciens a kezelő hivatkozást is megkapja. */
 private static String subject(String eventType) {
  return switch (eventType) {
   case "BookingConfirmed" -> "Időpontfoglalás";
   case "BookingRescheduled" -> "Időpont módosítása";
   default -> "Időpont lemondása";
  };
 }

 private String body(Pending item) {
  var booking = bookings.findById(item.bookingId()).orElse(null);
  String intro = switch (item.type()) {
   case "BookingConfirmed" -> "Foglalás történt:";
   case "BookingRescheduled" -> "Egy foglalás időpontja módosult:";
   default -> "Egy foglalás lemondásra került:";
  };
  if (booking == null) return intro + " a részleteket a felületen tekintheti meg.";
  String text = intro + "\n" + bookingText.describe(booking) + "\n";
  if (item.type().equals("BookingRescheduled") && booking.getPreviousStartsAt() != null) {
   text += "- Korábbi időpont: " + bookingText.format(booking.getPreviousStartsAt(), booking) + "\n";
  }
  if (item.guest()) return text + "\nA foglalás kezelése: " + bookingText.manageLink(booking) + "\n";
  return text + "\nA részleteket belépés után a Foglalások oldalon tekintheti meg.\n";
 }

 private record Pending(UUID id, String type, String email, UUID bookingId, boolean guest) {}
}
