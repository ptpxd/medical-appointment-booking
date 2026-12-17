package hu.medicalappointment.booking.notification.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationInbox {
 private static final java.util.Set<String> SUPPORTED_EVENTS = java.util.Set.of("BookingConfirmed", "BookingCancelled", "BookingRescheduled");
 private final JdbcTemplate jdbc;

 public NotificationInbox(JdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 /** Eseményenként deduplikált értesítési sorok: a páciensnek (fiók vagy vendég e-mail) és a szolgáltatónak. */
 @Transactional
 public void record(UUID eventId, UUID bookingId, String eventType) {
  if (!SUPPORTED_EVENTS.contains(eventType)) {
   throw new IllegalArgumentException("Unsupported booking event");
  }
  int inserted = jdbc.update("""
      INSERT INTO processed_event(id, consumer_name, event_id, processed_at)
      VALUES (?, 'notification', ?, now()) ON CONFLICT (consumer_name, event_id) DO NOTHING
      """, UUID.randomUUID(), eventId);
  if (inserted == 0) return;
  var recipients = jdbc.query("""
      SELECT b.patient_user_id, b.guest_email, p.owner_user_id
      FROM booking b JOIN provider_profile p ON p.id = b.provider_profile_id WHERE b.id = ?
      """, (row, index) -> new Recipients(row.getObject(1, UUID.class), row.getString(2), row.getObject(3, UUID.class)),
      bookingId);
  if (recipients.size() != 1) throw new IllegalArgumentException("Booking for event not found");
  var recipient = recipients.getFirst();
  if (recipient.patient() != null) insertForUser(eventId, bookingId, recipient.patient(), eventType);
  // A vendég a megerősítéskor és a módosításkor a levélsorból kap visszaigazolást (kezelő hivatkozással),
  // ezért itt csak a lemondásról értesítjük.
  if (recipient.guestEmail() != null && eventType.equals("BookingCancelled")) {
   jdbc.update("""
       INSERT INTO notification(id, event_id, booking_id, recipient_email, event_type, status)
       VALUES (?, ?, ?, ?, ?, 'PENDING') ON CONFLICT (event_id, recipient_email) WHERE recipient_email IS NOT NULL DO NOTHING
       """, UUID.randomUUID(), eventId, bookingId, recipient.guestEmail(), eventType);
  }
  insertForUser(eventId, bookingId, recipient.provider(), eventType);
 }

 private void insertForUser(UUID eventId, UUID bookingId, UUID userId, String eventType) {
  jdbc.update("""
      INSERT INTO notification(id, event_id, booking_id, recipient_user_id, event_type, status)
      VALUES (?, ?, ?, ?, ?, 'PENDING') ON CONFLICT (event_id, recipient_user_id) DO NOTHING
      """, UUID.randomUUID(), eventId, bookingId, userId, eventType);
 }

 private record Recipients(UUID patient, String guestEmail, UUID provider) {}
}
