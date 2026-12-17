import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { api } from '@/api/endpoints';
import type { SettlementSuggestion } from '@/api/types';

import { colors, spacing } from './theme';
import { Field } from './ui';

/**
 * Településválasztó a beépített magyar listából: gépelés közben javaslatokat kér (`/api/settlements`), egy javaslat
 * kiválasztása a pontos címkét („4024 Debrecen”) írja a mezőbe, amelyet a szerver egyértelműen felold.
 */
export function SettlementInput({
  value,
  onChange,
  error,
}: {
  value: string;
  onChange: (value: string) => void;
  error?: string;
}) {
  // A javaslat a lekérdezéshez tartozik: csak akkor látszik, ha még ugyanaz a szöveg van a mezőben.
  const [fetched, setFetched] = useState<{ query: string; items: SettlementSuggestion[] }>({ query: '', items: [] });
  const [chosen, setChosen] = useState<string>();
  const query = value.trim();
  const wanted = query.length >= 2 && query !== chosen;
  const suggestions = wanted && fetched.query === query ? fetched.items : [];

  useEffect(() => {
    if (!wanted) return;
    let active = true;
    const timer = setTimeout(() => {
      api.settlements(query).then(
        (result) => {
          if (active) setFetched({ query, items: result.slice(0, 8) });
        },
        () => {
          if (active) setFetched({ query, items: [] });
        },
      );
    }, 250);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [query, wanted]);

  return (
    <View>
      <Field
        label="Kiinduló település"
        value={value}
        onChangeText={onChange}
        error={error}
        hint="Kezdje el gépelni, majd válasszon a listából."
        autoCorrect={false}
        autoComplete="off"
      />
      {suggestions.length > 0 ? (
        <View style={styles.list} accessibilityLabel="Településjavaslatok">
          {suggestions.map((suggestion) => (
            <Pressable
              key={suggestion.id}
              accessibilityRole="button"
              accessibilityLabel={suggestion.label}
              onPress={() => {
                setChosen(suggestion.label);
                onChange(suggestion.label);
              }}
              style={({ pressed }) => [styles.item, pressed && styles.pressed]}>
              <Text style={styles.text}>{suggestion.label}</Text>
            </Pressable>
          ))}
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  list: { borderWidth: 1, borderColor: colors.border, borderRadius: 6, backgroundColor: colors.surface, marginTop: spacing.xs },
  item: { minHeight: 44, justifyContent: 'center', paddingHorizontal: spacing.md, borderBottomWidth: 1, borderBottomColor: colors.border },
  pressed: { backgroundColor: colors.selected },
  text: { color: colors.text, fontSize: 15 },
});
