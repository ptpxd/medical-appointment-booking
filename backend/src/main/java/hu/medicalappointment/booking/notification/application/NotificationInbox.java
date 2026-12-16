package hu.medicalappointment.booking.notification.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationInbox {
 private final JdbcTemplate jdbc;

 public NotificationInbox(JdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 @Transactional
 public void record(UUID eventId, UUID bookingId, String eventType) {
  if (!eventType.equals("BookingConfirmed") && !eventType.equals("BookingCancelled")) {
   throw new IllegalArgumentException("Unsupported booking event");
  }
  int inserted = jdbc.update("""
      INSERT INTO processed_event(id, consumer_name, event_id, processed_at)
      VALUES (?, 'notification', ?, now()) ON CONFLICT (consumer_name, event_id) DO NOTHING
      """, UUID.randomUUID(), eventId);
  if (inserted == 0) return;
  var recipients = jdbc.query("""
      SELECT b.patient_user_id, p.owner_user_id
      FROM booking b JOIN provider_profile p ON p.id = b.provider_profile_id WHERE b.id = ?
      """, (row, index) -> new Recipients(row.getObject(1, UUID.class), row.getObject(2, UUID.class)), bookingId);
  if (recipients.size() != 1) throw new IllegalArgumentException("Booking for event not found");
  var recipient = recipients.getFirst();
  for (UUID userId : new UUID[]{recipient.patient(), recipient.provider()}) {
   jdbc.update("""
       INSERT INTO notification(id, event_id, booking_id, recipient_user_id, event_type, status)
       VALUES (?, ?, ?, ?, ?, 'PENDING') ON CONFLICT (event_id, recipient_user_id) DO NOTHING
       """, UUID.randomUUID(), eventId, bookingId, userId, eventType);
  }
 }

 private record Recipients(UUID patient, UUID provider) {}
}
