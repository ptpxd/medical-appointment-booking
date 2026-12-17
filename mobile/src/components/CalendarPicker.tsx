import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { toIsoDate } from '@/domain/format';

import { colors, spacing } from './theme';
import { Button, styles as ui } from './ui';

const MONTHS = [
  'január', 'február', 'március', 'április', 'május', 'június',
  'július', 'augusztus', 'szeptember', 'október', 'november', 'december',
];
const WEEKDAYS = ['H', 'K', 'Sze', 'Cs', 'P', 'Szo', 'V'];

interface YearMonth {
  year: number;
  month: number; // 1–12
}

/** A hónap napjai hétfői hétkezdéssel; a hónap előtti üres helyek `null`-ok. */
export function monthGrid({ year, month }: YearMonth): (number | null)[] {
  const first = new Date(Date.UTC(year, month - 1, 1)).getUTCDay(); // 0 = vasárnap
  const leading = (first + 6) % 7;
  const days = new Date(Date.UTC(year, month, 0)).getUTCDate();
  return [...Array(leading).fill(null), ...Array.from({ length: days }, (_, index) => index + 1)];
}

function shift({ year, month }: YearMonth, delta: number): YearMonth {
  const index = year * 12 + (month - 1) + delta;
  return { year: Math.floor(index / 12), month: (index % 12) + 1 };
}

/**
 * Naptári dátumválasztó óra nélkül (`yyyy-MM-dd`), minden platformon azonos. Az üres érték „nincs megadva”.
 */
export function CalendarPicker({
  label,
  value,
  onChange,
  error,
  today = new Date(),
}: {
  label: string;
  value: string | undefined;
  onChange: (value: string | undefined) => void;
  error?: string;
  today?: Date;
}) {
  const initial: YearMonth = value
    ? { year: Number(value.slice(0, 4)), month: Number(value.slice(5, 7)) }
    : { year: today.getFullYear(), month: today.getMonth() + 1 };
  const [shown, setShown] = useState<YearMonth>(initial);
  const [open, setOpen] = useState(false);

  return (
    <View style={ui.field}>
      <Text style={ui.label}>{label}</Text>
      <View style={ui.row}>
        <Button
          label={value ? value.replace(/-/g, '. ') + '.' : 'Nincs megadva'}
          variant="secondary"
          accessibilityHint="Naptár megnyitása"
          onPress={() => setOpen(!open)}
        />
        {value ? <Button label="Törlés" variant="secondary" onPress={() => onChange(undefined)} /> : null}
      </View>
      {open ? (
        <View style={styles.calendar} accessibilityLabel={`${label} naptár`}>
          <View style={styles.header}>
            <Pressable accessibilityRole="button" accessibilityLabel="Előző hónap" onPress={() => setShown(shift(shown, -1))} style={styles.nav}>
              <Text style={styles.navText}>‹</Text>
            </Pressable>
            <Text style={styles.title}>{`${shown.year}. ${MONTHS[shown.month - 1]}`}</Text>
            <Pressable accessibilityRole="button" accessibilityLabel="Következő hónap" onPress={() => setShown(shift(shown, 1))} style={styles.nav}>
              <Text style={styles.navText}>›</Text>
            </Pressable>
          </View>
          <View style={styles.week}>
            {WEEKDAYS.map((day) => (
              <Text key={day} style={styles.weekday}>
                {day}
              </Text>
            ))}
          </View>
          <View style={styles.grid}>
            {monthGrid(shown).map((day, index) => {
              if (day === null) return <View key={`empty-${index}`} style={styles.cell} />;
              const iso = toIsoDate({ ...shown, day });
              const selected = iso === value;
              return (
                <Pressable
                  key={iso}
                  accessibilityRole="button"
                  accessibilityLabel={`${shown.year}. ${MONTHS[shown.month - 1]} ${day}.`}
                  accessibilityState={{ selected }}
                  onPress={() => {
                    onChange(iso);
                    setOpen(false);
                  }}
                  style={[styles.cell, selected && styles.selected]}>
                  <Text style={[styles.dayText, selected && styles.selectedText]}>{day}</Text>
                </Pressable>
              );
            })}
          </View>
        </View>
      ) : null}
      {error ? (
        <Text accessibilityRole="alert" style={ui.fieldError}>
          {error}
        </Text>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  calendar: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    padding: spacing.sm,
    backgroundColor: colors.surface,
    maxWidth: 360,
  },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  nav: { minWidth: 44, minHeight: 44, alignItems: 'center', justifyContent: 'center' },
  navText: { fontSize: 24, color: colors.primary },
  title: { fontSize: 16, fontWeight: '600', color: colors.text },
  week: { flexDirection: 'row' },
  weekday: { width: '14.28%', textAlign: 'center', color: colors.muted, fontSize: 13 },
  grid: { flexDirection: 'row', flexWrap: 'wrap' },
  cell: { width: '14.28%', aspectRatio: 1, alignItems: 'center', justifyContent: 'center', borderRadius: 22 },
  selected: { backgroundColor: colors.primary },
  dayText: { color: colors.text, fontSize: 15 },
  selectedText: { color: colors.primaryText, fontWeight: '700' },
});
