import { Pressable, StyleSheet, Text, View } from 'react-native';

import { formatTime, groupByDay } from '@/domain/format';

import { colors, spacing } from './theme';
import { Muted, styles as ui } from './ui';

export interface SlotOption {
  id: string;
  startsAt: string;
}

/** Szabad időpontok magyar naptári napok szerint csoportosítva; egy érintés kiválaszt. */
export function SlotPicker({
  slots,
  selectedId,
  onSelect,
  emptyText = 'Ehhez a szolgáltatáshoz most nincs szabad időpont.',
}: {
  slots: SlotOption[];
  selectedId?: string;
  onSelect: (slot: SlotOption) => void;
  emptyText?: string;
}) {
  if (slots.length === 0) return <Muted>{emptyText}</Muted>;
  return (
    <View style={styles.list}>
      {groupByDay(slots, (slot) => slot.startsAt).map((group) => (
        <View key={group.key} style={styles.day}>
          <Text style={styles.dayLabel}>{group.label}</Text>
          <View style={ui.row}>
            {group.items.map((slot) => {
              const selected = slot.id === selectedId;
              const time = formatTime(slot.startsAt);
              return (
                <Pressable
                  key={slot.id}
                  accessibilityRole="button"
                  accessibilityLabel={`${group.label} ${time}`}
                  accessibilityState={{ selected }}
                  onPress={() => onSelect(slot)}
                  style={({ pressed }) => [ui.chip, selected && ui.chipSelected, pressed && ui.pressed]}>
                  <Text style={[ui.chipText, selected && ui.chipTextSelected]}>{time}</Text>
                </Pressable>
              );
            })}
          </View>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  list: { gap: spacing.md },
  day: { gap: spacing.xs },
  dayLabel: { fontWeight: '600', color: colors.text, fontSize: 15 },
});
