import { useMemo, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import {
  compareMonths, dayTitle, monthGrid, monthOf, monthTitle, shiftMonth, WEEKDAYS_SHORT, type YearMonth,
} from '@/domain/calendar';
import { dayKey, formatTime, parseInstant, toIsoDate } from '@/domain/format';

import type { SlotOption } from './SlotPicker';
import { colors, spacing } from './theme';
import { Muted, styles as ui } from './ui';

export interface HourGroup {
  label: string;
  slots: SlotOption[];
}

/** Egy nap időpontjai óránként, pl. „09:00–10:00”: 09:00, 09:30. */
export function groupByHour(slots: SlotOption[]): HourGroup[] {
  const groups: HourGroup[] = [];
  for (const slot of slots) {
    const hour = Number(formatTime(slot.startsAt).slice(0, 2));
    const label = `${String(hour).padStart(2, '0')}:00–${String((hour + 1) % 24).padStart(2, '0')}:00`;
    const last = groups[groups.length - 1];
    if (last && last.label === label) last.slots.push(slot);
    else groups.push({ label, slots: [slot] });
  }
  return groups;
}

/** Időrendbe tett időpontok magyar naptári napok szerint (`yyyy-MM-dd` → időpontok). */
export function slotsByDay(slots: SlotOption[]): Map<string, SlotOption[]> {
  const sorted = [...slots].sort((a, b) => parseInstant(a.startsAt).getTime() - parseInstant(b.startsAt).getTime());
  const days = new Map<string, SlotOption[]>();
  for (const slot of sorted) {
    const key = dayKey(slot.startsAt);
    days.set(key, [...(days.get(key) ?? []), slot]);
  }
  return days;
}

function firstDayIn(days: string[], month: YearMonth): string | undefined {
  return days.find((day) => compareMonths(monthOf(day), month) === 0);
}

/**
 * Havi naptár a szabad időpontokhoz (spec 011): minden napon a szabad időpontok száma, a kiválasztott nap időpontjai
 * óránként csoportosítva. A lapozás a szabad időpontok első és utolsó hónapja között lehetséges. `readOnly` esetén
 * az időpontok csak tájékoztatók (pl. kikapcsolt online foglalásnál).
 */
export function SlotCalendar({
  slots,
  selectedId,
  onSelect,
  readOnly = false,
  emptyText = 'Ehhez a szolgáltatáshoz most nincs szabad időpont.',
}: {
  slots: SlotOption[];
  selectedId?: string;
  onSelect?: (slot: SlotOption) => void;
  readOnly?: boolean;
  emptyText?: string;
}) {
  const byDay = useMemo(() => slotsByDay(slots), [slots]);
  const days = useMemo(() => [...byDay.keys()], [byDay]);
  const selectedSlotDay = selectedId ? slots.find((slot) => slot.id === selectedId) : undefined;
  const initialDay = selectedSlotDay ? dayKey(selectedSlotDay.startsAt) : days[0];
  const [chosenDay, setChosenDay] = useState<string | undefined>(initialDay);
  const [shownMonth, setShownMonth] = useState<YearMonth | undefined>(initialDay ? monthOf(initialDay) : undefined);

  if (days.length === 0) return <Muted>{emptyText}</Muted>;

  // Ha a lista közben változott (pl. frissítés), a választás akkor is érvényes napra mutasson.
  const month = shownMonth ?? monthOf(days[0]);
  const day = chosenDay && byDay.has(chosenDay) ? chosenDay : firstDayIn(days, month);
  const firstMonth = monthOf(days[0]);
  const lastMonth = monthOf(days[days.length - 1]);
  const canGoBack = compareMonths(month, firstMonth) > 0;
  const canGoForward = compareMonths(month, lastMonth) < 0;
  const visibleDay = day && compareMonths(monthOf(day), month) === 0 ? day : undefined;
  const hours = visibleDay ? groupByHour(byDay.get(visibleDay) ?? []) : [];

  const goTo = (target: YearMonth) => {
    setShownMonth(target);
    setChosenDay(firstDayIn(days, target));
  };

  return (
    <View style={styles.wrapper}>
      <View style={styles.calendar} accessibilityLabel="Naptár a szabad időpontok számával">
        <View style={styles.header}>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Előző hónap"
            accessibilityState={{ disabled: !canGoBack }}
            disabled={!canGoBack}
            onPress={() => goTo(shiftMonth(month, -1))}
            style={styles.nav}>
            <Text style={[styles.navText, !canGoBack && styles.navDisabled]}>‹</Text>
          </Pressable>
          <Text style={styles.title} accessibilityRole="header">{monthTitle(month)}</Text>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Következő hónap"
            accessibilityState={{ disabled: !canGoForward }}
            disabled={!canGoForward}
            onPress={() => goTo(shiftMonth(month, 1))}
            style={styles.nav}>
            <Text style={[styles.navText, !canGoForward && styles.navDisabled]}>›</Text>
          </Pressable>
        </View>
        <View style={styles.week}>
          {WEEKDAYS_SHORT.map((weekday) => (
            <Text key={weekday} style={styles.weekday}>{weekday}</Text>
          ))}
        </View>
        <View style={styles.grid}>
          {monthGrid(month).map((dayOfMonth, index) => {
            if (dayOfMonth === null) return <View key={`empty-${index}`} style={styles.cell} />;
            const iso = toIsoDate({ ...month, day: dayOfMonth });
            const free = byDay.get(iso)?.length ?? 0;
            const label = `${dayTitle(iso)}, ${free === 0 ? 'nincs szabad időpont' : `${free} szabad időpont`}`;
            if (free === 0) {
              return (
                <View key={iso} style={styles.cell} accessible accessibilityLabel={label}>
                  <Text style={styles.dayEmpty}>{dayOfMonth}</Text>
                </View>
              );
            }
            const selected = iso === visibleDay;
            return (
              <Pressable
                key={iso}
                accessibilityRole="button"
                accessibilityLabel={label}
                accessibilityState={{ selected }}
                onPress={() => setChosenDay(iso)}
                style={({ pressed }) => [styles.cell, styles.free, selected && styles.selected, pressed && ui.pressed]}>
                <Text style={[styles.dayText, selected && styles.selectedText]}>{dayOfMonth}</Text>
                <Text style={[styles.count, selected && styles.selectedText]}>{free}</Text>
              </Pressable>
            );
          })}
        </View>
      </View>

      {visibleDay ? (
        <View style={styles.hours}>
          <Text style={styles.dayLabel}>{dayTitle(visibleDay)}</Text>
          {hours.map((hour) => (
            <View key={hour.label} style={styles.hour}>
              <Text style={styles.hourLabel}>{hour.label}</Text>
              <View style={ui.row}>
                {hour.slots.map((slot) => {
                  const time = formatTime(slot.startsAt);
                  if (readOnly) {
                    return <Text key={slot.id} style={[ui.chip, ui.chipText]}>{time}</Text>;
                  }
                  const selected = slot.id === selectedId;
                  return (
                    <Pressable
                      key={slot.id}
                      accessibilityRole="button"
                      accessibilityLabel={`${dayTitle(visibleDay)} ${time}`}
                      accessibilityState={{ selected }}
                      onPress={() => onSelect?.(slot)}
                      style={({ pressed }) => [ui.chip, selected && ui.chipSelected, pressed && ui.pressed]}>
                      <Text style={[ui.chipText, selected && ui.chipTextSelected]}>{time}</Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>
          ))}
        </View>
      ) : (
        <Muted>Ebben a hónapban nincs szabad időpont; lapozzon a következő hónapra.</Muted>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: { gap: spacing.md },
  calendar: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    padding: spacing.sm,
    backgroundColor: colors.surface,
    maxWidth: 420,
  },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  nav: { minWidth: 44, minHeight: 44, alignItems: 'center', justifyContent: 'center' },
  navText: { fontSize: 24, color: colors.primary },
  navDisabled: { color: colors.border },
  title: { fontSize: 16, fontWeight: '600', color: colors.text },
  week: { flexDirection: 'row' },
  weekday: { width: '14.28%', textAlign: 'center', color: colors.muted, fontSize: 13 },
  grid: { flexDirection: 'row', flexWrap: 'wrap' },
  cell: { width: '14.28%', minHeight: 48, alignItems: 'center', justifyContent: 'center', borderRadius: 8, padding: 2 },
  free: { backgroundColor: colors.selected },
  selected: { backgroundColor: colors.primary },
  dayText: { color: colors.text, fontSize: 15, fontWeight: '600' },
  dayEmpty: { color: colors.muted, fontSize: 15, opacity: 0.6 },
  count: { color: colors.primary, fontSize: 11 },
  selectedText: { color: colors.primaryText },
  hours: { gap: spacing.sm },
  dayLabel: { fontWeight: '600', color: colors.text, fontSize: 15 },
  hour: { gap: spacing.xs },
  hourLabel: { color: colors.muted, fontSize: 13, fontWeight: '600' },
});
