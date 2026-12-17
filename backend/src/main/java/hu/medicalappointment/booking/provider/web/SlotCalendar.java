package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.provider.web.PublicProviderViewController.AvailabilityView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Havi naptár a szabad időpontokhoz (spec 011): hétfői hétkezdés, napi szabadidőpont-szám, a kiválasztott nap
 * időpontjai óránként csoportosítva. A lapozás csak a szabad időpontokat tartalmazó hónapok között lehetséges.
 * Az időpontok már a rendelő időzónájában érkeznek.
 *
 * @param previous     az előző megjeleníthető hónap, vagy {@code null}
 * @param next         a következő megjeleníthető hónap, vagy {@code null}
 * @param selectedDay  a kiválasztott nap; {@code null}, ha a megjelenített hónapban nincs szabad időpont
 * @param firstSlotId  a kiválasztott nap első időpontja (alapértelmezett választás)
 */
public record SlotCalendar(YearMonth month, String title, List<List<Day>> weeks, YearMonth previous, YearMonth next,
    LocalDate selectedDay, String selectedDayLabel, List<HourGroup> hours, UUID firstSlotId) {

 private static final Locale HUNGARIAN = Locale.forLanguageTag("hu-HU");
 private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("yyyy. MMMM", HUNGARIAN);
 private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("yyyy. MMMM d., EEEE", HUNGARIAN);
 private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

 /** Egy naptári cella; a hónapon kívüli cellák csak a rács kitöltésére szolgálnak. */
 public record Day(LocalDate date, int dayOfMonth, boolean inMonth, int freeSlots, boolean selected, String label) {}

 /** Egy óra időpontjai, pl. „09:00–10:00”. */
 public record HourGroup(String label, List<AvailabilityView> slots) {}

 /**
  * @param requestedDay   a kért nap (érvénytelen vagy szabad időpont nélküli napnál figyelmen kívül marad)
  * @param requestedMonth a kért hónap (a szabad időpontok tartományán kívül figyelmen kívül marad)
  * @return {@code null}, ha nincs szabad időpont
  */
 static SlotCalendar of(List<AvailabilityView> slots, LocalDate requestedDay, YearMonth requestedMonth) {
  if (slots.isEmpty()) return null;
  TreeMap<LocalDate, List<AvailabilityView>> byDay = slots.stream()
      .sorted(Comparator.comparing(AvailabilityView::startsAt))
      .collect(Collectors.groupingBy(slot -> slot.startsAt().toLocalDate(), TreeMap::new, Collectors.toList()));
  YearMonth first = YearMonth.from(byDay.firstKey());
  YearMonth last = YearMonth.from(byDay.lastKey());

  YearMonth month;
  LocalDate selected;
  if (requestedDay != null && byDay.containsKey(requestedDay)) {
   selected = requestedDay;
   month = YearMonth.from(requestedDay);
  } else {
   month = requestedMonth != null && !requestedMonth.isBefore(first) && !requestedMonth.isAfter(last)
       ? requestedMonth : first;
   selected = byDay.ceilingKey(month.atDay(1));
   if (selected != null && !YearMonth.from(selected).equals(month)) selected = null;
  }

  List<List<Day>> weeks = new ArrayList<>();
  LocalDate cursor = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
  LocalDate end = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
  while (!cursor.isAfter(end)) {
   List<Day> week = new ArrayList<>(7);
   for (int i = 0; i < 7; i++, cursor = cursor.plusDays(1)) {
    int free = byDay.getOrDefault(cursor, List.of()).size();
    String label = cursor.format(DAY_LABEL) + (free == 0 ? ", nincs szabad időpont" : ", " + free + " szabad időpont");
    week.add(new Day(cursor, cursor.getDayOfMonth(), YearMonth.from(cursor).equals(month), free,
        cursor.equals(selected), label));
   }
   weeks.add(week);
  }

  List<HourGroup> hours = new ArrayList<>();
  UUID firstSlotId = null;
  if (selected != null) {
   Map<Integer, List<AvailabilityView>> byHour = byDay.get(selected).stream()
       .collect(Collectors.groupingBy(slot -> slot.startsAt().getHour(), LinkedHashMap::new, Collectors.toList()));
   byHour.forEach((hour, hourSlots) -> {
    var start = hourSlots.get(0).startsAt().withMinute(0);
    hours.add(new HourGroup(start.format(HOUR) + "–" + start.plusHours(1).format(HOUR), hourSlots));
   });
   firstSlotId = byDay.get(selected).get(0).id();
  }
  return new SlotCalendar(month, month.format(MONTH_TITLE), weeks,
      month.isAfter(first) ? month.minusMonths(1) : null, month.isBefore(last) ? month.plusMonths(1) : null,
      selected, selected == null ? null : selected.format(DAY_LABEL), hours, firstSlotId);
 }

 /** Lekérdezési paraméterből nap; érvénytelen értéknél {@code null}. */
 static LocalDate parseDay(String value) {
  try {
   return value == null || value.isBlank() ? null : LocalDate.parse(value);
  } catch (RuntimeException invalid) {
   return null;
  }
 }

 /** Lekérdezési paraméterből hónap ({@code yyyy-MM}); érvénytelen értéknél {@code null}. */
 static YearMonth parseMonth(String value) {
  try {
   return value == null || value.isBlank() ? null : YearMonth.parse(value);
  } catch (RuntimeException invalid) {
   return null;
  }
 }
}
