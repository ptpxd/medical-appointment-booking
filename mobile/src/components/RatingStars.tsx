import { Pressable, StyleSheet, Text, View } from 'react-native';

import { formatDecimal } from '@/domain/format';

import { colors, spacing } from './theme';

/** Csak megjelenítés: „★★★★☆ 4,2 (12 vélemény)”. */
export function RatingSummary({ average, total }: { average: number | null; total: number }) {
  if (!total || average === null) return <Text style={styles.muted}>Még nincs vélemény</Text>;
  const rounded = Math.round(average);
  return (
    <Text accessibilityLabel={`Átlagos értékelés: ${formatDecimal(average)} az 5-ből, ${total} vélemény`} style={styles.summary}>
      <Text style={styles.stars}>{'★'.repeat(rounded) + '☆'.repeat(5 - rounded)}</Text>
      {` ${formatDecimal(average)} (${total} vélemény)`}
    </Text>
  );
}

/** Csillagválasztó 1–5 között, minden csillag külön gomb. */
export function RatingInput({ value, onChange, error }: { value: number; onChange: (value: number) => void; error?: string }) {
  return (
    <View style={styles.field}>
      <Text style={styles.label}>Értékelés</Text>
      <View style={styles.row} accessibilityRole="radiogroup" accessibilityLabel="Értékelés">
        {[1, 2, 3, 4, 5].map((star) => (
          <Pressable
            key={star}
            accessibilityRole="radio"
            accessibilityLabel={`${star} csillag`}
            accessibilityState={{ checked: value === star }}
            onPress={() => onChange(star)}
            style={styles.star}>
            <Text style={[styles.starText, star <= value && styles.starActive]}>{star <= value ? '★' : '☆'}</Text>
          </Pressable>
        ))}
      </View>
      {error ? (
        <Text accessibilityRole="alert" style={styles.error}>
          {error}
        </Text>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  summary: { color: colors.text, fontSize: 15 },
  stars: { color: '#b54708' },
  muted: { color: colors.muted, fontSize: 14 },
  field: { gap: spacing.xs },
  label: { fontSize: 15, fontWeight: '600', color: colors.text },
  row: { flexDirection: 'row' },
  star: { minWidth: 44, minHeight: 44, alignItems: 'center', justifyContent: 'center' },
  starText: { fontSize: 28, color: colors.muted },
  starActive: { color: '#b54708' },
  error: { color: colors.danger, fontSize: 14 },
});
