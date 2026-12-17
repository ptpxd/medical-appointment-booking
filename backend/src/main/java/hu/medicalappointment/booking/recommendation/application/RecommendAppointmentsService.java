package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.recommendation.domain.AppointmentRanker;
import hu.medicalappointment.booking.recommendation.infrastructure.RecommendationProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Ajánlott időpontok: a jelölteket az olvasómodellből választja, az élő adatokon ellenőrzi, a kiinduló ponttól mért
 * távolság alapján szűri, és az {@link AppointmentRanker} szabálya szerint rangsorolja.
 */
@Service
public class RecommendAppointmentsService {
 private final RecommendationProjection projection;

 public RecommendAppointmentsService(RecommendationProjection projection) {
  this.projection = projection;
 }

 /** Rangsorolt találat a szolgáltatás azonosítójával és a kiszámolt távolsággal. */
 public record Match(AppointmentRanker.Candidate candidate, UUID serviceId, double distanceKm) {}

 /** Egy szolgáltatás ajánlott időpontjai (gépi felület, spec 001). */
 @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
 public List<AppointmentRanker.Candidate> recommend(UUID serviceId, double latitude, double longitude, double radiusKm,
     OffsetDateTime from, OffsetDateTime to) {
  if (serviceId == null) throw new IllegalArgumentException("Invalid search criteria");
  return match(List.of(serviceId), latitude, longitude, radiusKm, from, to).stream().map(Match::candidate).toList();
 }

 /** Több szolgáltatás (pl. egy ellátáskategória) ajánlott időpontjai egyetlen rangsorban. */
 @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
 public List<Match> match(Collection<UUID> serviceIds, double latitude, double longitude, double radiusKm,
     OffsetDateTime from, OffsetDateTime to) {
  if (serviceIds == null || !Double.isFinite(latitude) || latitude < -90 || latitude > 90
      || !Double.isFinite(longitude) || longitude < -180 || longitude > 180
      || !Double.isFinite(radiusKm) || radiusKm < 1 || radiusKm > 500) {
   throw new IllegalArgumentException("Invalid search criteria");
  }
  var now = OffsetDateTime.now();
  var lower = from == null ? now : from;
  var upper = to == null ? now.plusYears(1) : to;
  if (!lower.isBefore(upper)) throw new IllegalArgumentException("from must precede to");

  var slotIds = projection.candidateSlotIds(serviceIds, lower, upper, now);
  Map<UUID, Match> matches = new HashMap<>();
  List<AppointmentRanker.Candidate> candidates = new ArrayList<>();
  for (var slot : projection.bookable(slotIds, lower, upper, now)) {
   double distance = AppointmentRanker.distanceKm(latitude, longitude, slot.latitude(), slot.longitude());
   if (distance > radiusKm) continue;
   var candidate = new AppointmentRanker.Candidate(slot.providerProfileId(), slot.latitude(), slot.longitude(),
       slot.slotId(), Date.from(slot.startsAt().toInstant()),
       "Távolság: " + String.format(Locale.ROOT, "%.1f", distance) + " km; soron következő nyitott időpont");
   candidates.add(candidate);
   matches.put(slot.slotId(), new Match(candidate, slot.serviceId(), distance));
  }
  return new AppointmentRanker().rank(candidates, latitude, longitude).stream()
      .map(candidate -> matches.get(candidate.slotId()))
      .toList();
 }
}
