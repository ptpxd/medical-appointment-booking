package hu.medicalappointment.booking.recommendation.application;

import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations.ProviderRecommendation;
import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations.Result;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** A rendelőnkénti csoportosítás szabályai (spec 013, FR-001, FR-002). */
class NearbyRecommendationsGroupingTest {
 static final ZonedDateTime START = ZonedDateTime.of(2027, 3, 1, 8, 0, 0, 0, ZoneId.of("Europe/Budapest"));
 static final UUID SERVICE = UUID.randomUUID();

 static ProviderProfile provider(UUID id) { return new ProviderProfile(id, UUID.randomUUID()); }

 static Result slot(ProviderProfile provider, UUID service, int hoursFromStart, double distanceKm) {
  return new Result(provider, service, "Vizsgálat", UUID.randomUUID(), START.plusHours(hoursFromStart), "ok", distanceKm);
 }

 @Test
 void keepsTheThreeEarliestSlotsPerProviderAndCountsTheRest() {
  ProviderProfile busy = provider(UUID.randomUUID());
  // A bemenet a rangsor sorrendjét követi, de a csoporton belüli sorrend a kezdésé akkor is, ha a bemenet kevert.
  List<Result> slots = new ArrayList<>(IntStream.range(0, 10).mapToObj(hour -> slot(busy, SERVICE, hour, 5)).toList());
  java.util.Collections.reverse(slots);

  List<ProviderRecommendation> groups = NearbyRecommendations.groupByProvider(slots);

  assertThat(groups).singleElement().satisfies(group -> {
   assertThat(group.totalSlots()).isEqualTo(10);
   assertThat(group.distanceKm()).isEqualTo(5);
   assertThat(group.slots()).extracting(Result::startsAt)
       .containsExactly(START, START.plusHours(1), START.plusHours(2));
  });
 }

 @Test
 void ordersProvidersByDistanceThenEarliestSlotThenId() {
  ProviderProfile far = provider(UUID.randomUUID());
  ProviderProfile nearLate = provider(UUID.randomUUID());
  ProviderProfile nearEarly = provider(UUID.randomUUID());
  UUID smaller = new UUID(0, 1), larger = new UUID(0, 2);
  ProviderProfile tieSecond = provider(larger), tieFirst = provider(smaller);

  List<ProviderRecommendation> groups = NearbyRecommendations.groupByProvider(List.of(
      slot(nearLate, SERVICE, 5, 10), slot(nearEarly, SERVICE, 1, 10), slot(far, SERVICE, 0, 80),
      slot(tieSecond, SERVICE, 3, 40), slot(tieFirst, SERVICE, 3, 40)));

  assertThat(groups).extracting(group -> group.provider().getId())
      .containsExactly(nearEarly.getId(), nearLate.getId(), smaller, larger, far.getId());
 }

 @Test
 void groupsDifferentServicesOfTheSameProviderTogether() {
  ProviderProfile provider = provider(UUID.randomUUID());
  UUID other = UUID.randomUUID();

  List<ProviderRecommendation> groups = NearbyRecommendations.groupByProvider(List.of(
      slot(provider, SERVICE, 2, 3), slot(provider, other, 0, 3), slot(provider, SERVICE, 1, 3)));

  assertThat(groups).singleElement().satisfies(group ->
      assertThat(group.slots()).extracting(Result::serviceId).containsExactly(other, SERVICE, SERVICE));
 }

 @Test
 void emptyResultGivesNoGroups() {
  assertThat(NearbyRecommendations.groupByProvider(List.of())).isEmpty();
 }
}
