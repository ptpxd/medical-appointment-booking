package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.provider.web.PublicProviderViewController.AvailabilityView;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SlotCalendarTest {
 private static final ZoneId BUDAPEST = ZoneId.of("Europe/Budapest");

 private static AvailabilityView slot(int year, int month, int day, int hour, int minute) {
  ZonedDateTime start = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, BUDAPEST);
  return new AvailabilityView(UUID.randomUUID(), start, start.plusMinutes(30), UUID.randomUUID());
 }

 @Test
 void noSlotsMeansNoCalendar() {
  assertThat(SlotCalendar.of(List.of(), null, null)).isNull();
 }

 @Test
 void showsTheFirstFreeDayWithCountsAndHourGroups() {
  var late = slot(2027, 2, 3, 9, 30);
  var early = slot(2027, 2, 3, 9, 0);
  var tenOClock = slot(2027, 2, 3, 10, 0);
  var later = slot(2027, 2, 5, 14, 0);
  SlotCalendar calendar = SlotCalendar.of(List.of(later, late, tenOClock, early), null, null);

  assertThat(calendar.month()).isEqualTo(YearMonth.of(2027, 2));
  assertThat(calendar.title()).isEqualTo("2027. február");
  assertThat(calendar.selectedDay()).isEqualTo(LocalDate.of(2027, 2, 3));
  assertThat(calendar.selectedDayLabel()).isEqualTo("2027. február 3., szerda");
  assertThat(calendar.firstSlotId()).isEqualTo(early.id());
  assertThat(calendar.hours()).extracting(SlotCalendar.HourGroup::label).containsExactly("09:00–10:00", "10:00–11:00");
  assertThat(calendar.hours().get(0).slots()).containsExactly(early, late);

  // 2027. február 1. hétfő: a rács hétfővel kezdődik, és teljes heteket tartalmaz.
  assertThat(calendar.weeks()).hasSize(4);
  assertThat(calendar.weeks()).allSatisfy(week -> assertThat(week).hasSize(7));
  var feb3 = calendar.weeks().get(0).get(2);
  assertThat(feb3.freeSlots()).isEqualTo(3);
  assertThat(feb3.selected()).isTrue();
  assertThat(feb3.label()).isEqualTo("2027. február 3., szerda, 3 szabad időpont");
  assertThat(calendar.weeks().get(0).get(3).label()).endsWith("nincs szabad időpont");
  assertThat(calendar.previous()).isNull();
  assertThat(calendar.next()).isNull();
 }

 @Test
 void monthNavigationStaysWithinTheFreeSlotRange() {
  var january = slot(2027, 1, 29, 8, 0);
  var march = slot(2027, 3, 2, 8, 0);
  SlotCalendar first = SlotCalendar.of(List.of(march, january), null, null);
  assertThat(first.month()).isEqualTo(YearMonth.of(2027, 1));
  assertThat(first.previous()).isNull();
  assertThat(first.next()).isEqualTo(YearMonth.of(2027, 2));
  assertThat(first.weeks().get(0).get(0).inMonth()).isFalse();

  SlotCalendar emptyMonth = SlotCalendar.of(List.of(march, january), null, YearMonth.of(2027, 2));
  assertThat(emptyMonth.selectedDay()).isNull();
  assertThat(emptyMonth.hours()).isEmpty();
  assertThat(emptyMonth.previous()).isEqualTo(YearMonth.of(2027, 1));
  assertThat(emptyMonth.next()).isEqualTo(YearMonth.of(2027, 3));

  SlotCalendar outOfRange = SlotCalendar.of(List.of(march, january), null, YearMonth.of(2030, 1));
  assertThat(outOfRange.month()).isEqualTo(YearMonth.of(2027, 1));
 }

 @Test
 void requestedDayIsSelectedOnlyWhenItHasFreeSlots() {
  var a = slot(2027, 1, 29, 8, 0);
  var b = slot(2027, 3, 2, 8, 0);
  assertThat(SlotCalendar.of(List.of(a, b), LocalDate.of(2027, 3, 2), null).selectedDay())
      .isEqualTo(LocalDate.of(2027, 3, 2));
  assertThat(SlotCalendar.of(List.of(a, b), LocalDate.of(2027, 3, 3), null).selectedDay())
      .isEqualTo(LocalDate.of(2027, 1, 29));
 }

 @Test
 void invalidQueryValuesAreIgnored() {
  assertThat(SlotCalendar.parseDay("2027-13-40")).isNull();
  assertThat(SlotCalendar.parseDay("")).isNull();
  assertThat(SlotCalendar.parseDay("2027-02-03")).isEqualTo(LocalDate.of(2027, 2, 3));
  assertThat(SlotCalendar.parseMonth("február")).isNull();
  assertThat(SlotCalendar.parseMonth("2027-02")).isEqualTo(YearMonth.of(2027, 2));
 }
}
