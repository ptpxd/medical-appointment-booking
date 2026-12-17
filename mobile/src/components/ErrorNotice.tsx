import { StyleSheet, Text, View } from 'react-native';

import type { ApiError } from '@/api/types';

import { colors, spacing } from './theme';
import { Button } from './ui';

/**
 * Egy hiba magyar szövege és (ha értelmes) „Újra” gomb. Mezőhibákat a hívó az űrlapmezőknél mutat; itt csak az
 * összefoglaló üzenet jelenik meg.
 */
export function ErrorNotice({ error, onRetry }: { error: ApiError; onRetry?: () => void }) {
  const retryable = ['network', 'unavailable', 'internal', 'too-many-requests'].includes(error.type);
  return (
    <View accessibilityRole="alert" style={styles.box}>
      <Text style={styles.text}>{error.detail}</Text>
      {onRetry && retryable ? <Button label="Újra" variant="secondary" onPress={onRetry} /> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    backgroundColor: colors.dangerBackground,
    borderColor: colors.danger,
    borderWidth: 1,
    borderRadius: 6,
    padding: spacing.md,
    gap: spacing.sm,
  },
  text: { color: colors.danger, fontSize: 15 },
});
