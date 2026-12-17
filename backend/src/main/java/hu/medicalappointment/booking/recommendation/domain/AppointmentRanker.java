package hu.medicalappointment.booking.recommendation.domain;

import hu.medicalappointment.booking.location.domain.GeoDistance;

import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Az ajánlott időpontok rangsora (egyetlen helyen leírva): elöl a kiinduló ponthoz légvonalban közelebbi rendelő,
 * azonos távolságnál a korábban kezdődő időpont, teljes holtversenyben az időpont azonosítója dönt, így a sorrend
 * minden kérésnél ugyanaz. (Súlyozott pontszám – távolság és várakozási idő együtt – termékdöntés lenne.)
 */
public class AppointmentRanker {
 /** Ajánlásjelölt; a gépi felület (`/api/recommendations`) is ezt az alakot adja vissza. */
 public record Candidate(UUID providerId, double latitude, double longitude, UUID slotId, Date startsAt, String reason) {}

 public List<Candidate> rank(List<Candidate> candidates, double latitude, double longitude) {
  Comparator<Candidate> order = Comparator
      .comparingDouble((Candidate candidate) -> distanceKm(latitude, longitude, candidate.latitude(), candidate.longitude()))
      .thenComparing(Candidate::startsAt)
      .thenComparing(Candidate::slotId);
  return candidates.stream().sorted(order).toList();
 }

 public static double distanceKm(double latitude1, double longitude1, double latitude2, double longitude2) {
  return GeoDistance.km(latitude1, longitude1, latitude2, longitude2);
 }
}
