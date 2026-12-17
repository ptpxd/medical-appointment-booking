package hu.medicalappointment.booking.recommendation.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class RecommendationEventHandler {
 private static final java.util.Set<String> SUPPORTED_EVENTS =
     java.util.Set.of("BookingConfirmed", "BookingCancelled", "BookingRescheduled");
 private final JdbcTemplate jdbc;

 public RecommendationEventHandler(JdbcTemplate jdbc) {
  this.jdbc = jdbc;
 }

 @Transactional
 public boolean handle(UUID eventId, UUID bookingId, String eventType) {
  if (!SUPPORTED_EVENTS.contains(eventType)) {
   throw new IllegalArgumentException("Unsupported booking event");
  }
  lockProjection();
  int inserted = jdbc.update("""
      INSERT INTO processed_event(id, consumer_name, event_id, processed_at)
      VALUES (?, 'recommendation', ?, now()) ON CONFLICT (consumer_name, event_id) DO NOTHING
      """, UUID.randomUUID(), eventId);
  if (inserted == 0) return false;
  var profiles = jdbc.query("SELECT provider_profile_id FROM booking WHERE id=?",
      (row, index) -> row.getObject(1, UUID.class), bookingId);
  if (profiles.size() != 1) throw new IllegalArgumentException("Booking for event not found");
  refresh(profiles.getFirst());
  return true;
 }

 @Transactional
 public void rebuild() {
  lockProjection();
  jdbc.update("DELETE FROM recommendation_slot");
  jdbc.update("DELETE FROM recommendation_projection");
  jdbc.update("""
      INSERT INTO recommendation_projection(provider_profile_id,display_name,address,latitude,longitude,time_zone,refreshed_at)
      SELECT id,display_name,address,latitude,longitude,time_zone,now()
      FROM provider_profile WHERE status='PUBLISHED'
      """);
  jdbc.update("""
      INSERT INTO recommendation_slot(id,provider_profile_id,service_id,starts_at,ends_at)
      SELECT a.id,a.provider_profile_id,a.service_id,a.starts_at,a.ends_at
      FROM availability_slot a JOIN provider_profile p ON p.id=a.provider_profile_id
      JOIN service_offering s ON s.id=a.service_id AND s.provider_profile_id=p.id
      WHERE a.status='OPEN' AND a.starts_at > now() AND p.status='PUBLISHED' AND s.status='ACTIVE'
      """);
 }

 private void refresh(UUID profileId) {
  jdbc.update("DELETE FROM recommendation_slot WHERE provider_profile_id=?", profileId);
  jdbc.update("DELETE FROM recommendation_projection WHERE provider_profile_id=?", profileId);
  jdbc.update("""
      INSERT INTO recommendation_projection(provider_profile_id,display_name,address,latitude,longitude,time_zone,refreshed_at)
      SELECT id,display_name,address,latitude,longitude,time_zone,now()
      FROM provider_profile WHERE id=? AND status='PUBLISHED'
      """, profileId);
  jdbc.update("""
      INSERT INTO recommendation_slot(id,provider_profile_id,service_id,starts_at,ends_at)
      SELECT a.id,a.provider_profile_id,a.service_id,a.starts_at,a.ends_at
      FROM availability_slot a JOIN provider_profile p ON p.id=a.provider_profile_id
      JOIN service_offering s ON s.id=a.service_id AND s.provider_profile_id=p.id
      WHERE p.id=? AND a.status='OPEN' AND a.starts_at > now() AND p.status='PUBLISHED' AND s.status='ACTIVE'
      """, profileId);
 }

 private void lockProjection() {
  jdbc.execute("SELECT pg_advisory_xact_lock(740802031)");
 }
}
