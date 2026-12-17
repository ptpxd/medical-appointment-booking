package hu.medicalappointment.booking.recommendation.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Az ajánlási rangsor szabálya (spec 012, US2): távolság, azon belül kezdés, teljes holtversenyben az azonosító. */
class AppointmentRankerTest {
 static final double BUDAPEST_LAT = 47.4979, BUDAPEST_LON = 19.0402;
 static final Instant MONDAY_9 = Instant.parse("2027-02-01T08:00:00Z");
 final AppointmentRanker ranker = new AppointmentRanker();

 static AppointmentRanker.Candidate candidate(double latitude, double longitude, Instant startsAt, UUID slotId) {
  return new AppointmentRanker.Candidate(UUID.randomUUID(), latitude, longitude, slotId, Date.from(startsAt), "ok");
 }

 static AppointmentRanker.Candidate candidate(double latitude, double longitude, Instant startsAt) {
  return candidate(latitude, longitude, startsAt, UUID.randomUUID());
 }

 @Test
 void closerProviderComesFirstEvenWithLaterSlot() {
  var far = candidate(47.5316, 21.6273, MONDAY_9);                  // Debrecen, korábbi időpont
  var near = candidate(47.50, 19.05, MONDAY_9.plusSeconds(86_400 * 7)); // Budapest, egy héttel később
  assertThat(ranker.rank(List.of(far, near), BUDAPEST_LAT, BUDAPEST_LON)).containsExactly(near, far);
 }

 @Test
 void sameDistanceOrdersByEarlierStart() {
  var later = candidate(47.50, 19.05, MONDAY_9.plusSeconds(3600));
  var earlier = candidate(47.50, 19.05, MONDAY_9);
  assertThat(ranker.rank(List.of(later, earlier), BUDAPEST_LAT, BUDAPEST_LON)).containsExactly(earlier, later);
 }

 @Test
 void fullTieIsBrokenBySlotIdRegardlessOfInputOrder() {
  var low = candidate(47.50, 19.05, MONDAY_9, UUID.fromString("00000000-0000-0000-0000-000000000001"));
  var mid = candidate(47.50, 19.05, MONDAY_9, UUID.fromString("00000000-0000-0000-0000-000000000002"));
  var high = candidate(47.50, 19.05, MONDAY_9, UUID.fromString("00000000-0000-0000-0000-000000000003"));
  List<AppointmentRanker.Candidate> shuffled = new ArrayList<>(List.of(low, mid, high));
  for (int round = 0; round < 5; round++) {
   Collections.shuffle(shuffled);
   assertThat(ranker.rank(shuffled, BUDAPEST_LAT, BUDAPEST_LON)).containsExactly(low, mid, high);
  }
 }

 @Test
 void emptyInputGivesEmptyResult() {
  assertThat(ranker.rank(List.of(), BUDAPEST_LAT, BUDAPEST_LON)).isEmpty();
 }

 @Test
 void distanceMatchesKnownCityDistancesAndIsSymmetric() {
  double debrecen = AppointmentRanker.distanceKm(BUDAPEST_LAT, BUDAPEST_LON, 47.5316, 21.6273);
  double szeged = AppointmentRanker.distanceKm(BUDAPEST_LAT, BUDAPEST_LON, 46.2530, 20.1414);
  assertThat(debrecen).isCloseTo(194.3, within(1.0));
  assertThat(szeged).isCloseTo(161.8, within(1.0));
  assertThat(AppointmentRanker.distanceKm(47.5316, 21.6273, BUDAPEST_LAT, BUDAPEST_LON)).isCloseTo(debrecen, within(1e-9));
  assertThat(AppointmentRanker.distanceKm(BUDAPEST_LAT, BUDAPEST_LON, BUDAPEST_LAT, BUDAPEST_LON)).isZero();
 }
}
