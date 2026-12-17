package hu.medicalappointment.booking.recommendation.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

/**
 * Foglalási esemény feldolgozása az ajánlási olvasómodellben: eseményenként pontosan egyszer (a `processed_event`
 * tábla a fogyasztó nevével), és mindig a jelenlegi adatbázisállapotból frissít, ezért egy késve vagy többször
 * érkező esemény sem állít vissza régi állapotot.
 */
@Component
public class RecommendationEventHandler {
 private static final Set<String> SUPPORTED_EVENTS = Set.of("BookingConfirmed", "BookingCancelled", "BookingRescheduled");
 private final JdbcTemplate jdbc;
 private final RecommendationProjection projection;

 public RecommendationEventHandler(JdbcTemplate jdbc, RecommendationProjection projection) {
  this.jdbc = jdbc;
  this.projection = projection;
 }

 /** @return igaz, ha az eseményt most dolgoztuk fel; hamis, ha korábban már feldolgoztuk. */
 @Transactional
 public boolean handle(UUID eventId, UUID bookingId, String eventType) {
  if (!SUPPORTED_EVENTS.contains(eventType)) {
   throw new IllegalArgumentException("Unsupported booking event");
  }
  int inserted = jdbc.update("""
      INSERT INTO processed_event(id, consumer_name, event_id, processed_at)
      VALUES (?, 'recommendation', ?, now()) ON CONFLICT (consumer_name, event_id) DO NOTHING
      """, UUID.randomUUID(), eventId);
  if (inserted == 0) return false;
  var profiles = jdbc.query("SELECT provider_profile_id FROM booking WHERE id=?",
      (row, index) -> row.getObject(1, UUID.class), bookingId);
  if (profiles.size() != 1) throw new IllegalArgumentException("Booking for event not found");
  projection.refresh(profiles.getFirst());
  return true;
 }

 /** A teljes olvasómodell újraépítése. */
 public void rebuild() {
  projection.rebuild();
 }
}
