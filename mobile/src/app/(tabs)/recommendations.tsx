import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, Text, View } from 'react-native';

import { api } from '@/api/endpoints';
import type { ApiError, NearbyProviderRecommendation } from '@/api/types';
import { CalendarPicker } from '@/components/CalendarPicker';
import { ErrorNotice } from '@/components/ErrorNotice';
import { SettlementInput } from '@/components/SettlementInput';
import { Button, Card, ChoiceList, Heading, Muted, Screen, styles } from '@/components/ui';
import { formatDateTime, formatDecimal } from '@/domain/format';
import { asApiError, useAsync } from '@/hooks/useAsync';

/**
 * Ajánlott rendelők kategória, kiinduló település és (opcionális) naptári időszak szerint: rendelőnként a legkorábbi
 * legfeljebb 3 szabad időpont, a rendelők távolság szerint – ugyanaz a logika, mint a weboldalon (spec 013).
 */
export default function RecommendationsScreen() {
  const categories = useAsync(() => api.categories(), []);
  const [categoryId, setCategoryId] = useState<string>();
  const [settlement, setSettlement] = useState('');
  const [from, setFrom] = useState<string>();
  const [to, setTo] = useState<string>();
  const [results, setResults] = useState<NearbyProviderRecommendation[]>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<ApiError>();
  const [busy, setBusy] = useState(false);

  async function search() {
    setBusy(true);
    setError(undefined);
    setFieldErrors({});
    try {
      setResults(await api.nearbyProviderRecommendations({ categoryId, settlement: settlement.trim(), from, to }));
    } catch (failure) {
      const apiError = asApiError(failure);
      setResults(undefined);
      setFieldErrors(apiError.fieldErrors);
      if (apiError.type !== 'validation' || Object.keys(apiError.fieldErrors).length === 0) setError(apiError);
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Heading>Ajánlott időpontok</Heading>
      <Muted>A közeli rendelők legkorábbi 3 szabad időpontja, a választott településtől mért távolság szerint.</Muted>
      {categories.error ? <ErrorNotice error={categories.error} onRetry={categories.reload} /> : null}
      {categories.data ? (
        categories.data.length === 0 ? (
          <Muted>Jelenleg nincs foglalható szolgáltatás.</Muted>
        ) : (
          <ChoiceList
            label="Ellátáskategória"
            value={categoryId}
            onChange={setCategoryId}
            error={fieldErrors.categoryId}
            options={categories.data.map((category) => ({ value: category.id, label: category.name }))}
          />
        )
      ) : null}
      <SettlementInput value={settlement} onChange={setSettlement} error={fieldErrors.settlement} />
      <CalendarPicker label="Ettől a naptól (nem kötelező)" value={from} onChange={setFrom} error={fieldErrors.from} />
      <CalendarPicker label="Eddig a napig (nem kötelező)" value={to} onChange={setTo} error={fieldErrors.to} />
      <Button label="Ajánlások keresése" onPress={search} busy={busy} />
      {error ? <ErrorNotice error={error} onRetry={search} /> : null}
      {results && results.length === 0 ? (
        <Muted>Most nincs megfelelő ajánlat. Próbáljon másik kategóriát, települést vagy időszakot.</Muted>
      ) : null}
      {results?.map((result) => (
        <Card key={result.providerId}>
          <Pressable
            accessibilityRole="link"
            accessibilityLabel={`${result.providerName} adatlapja`}
            onPress={() => router.push({ pathname: '/providers/[id]', params: { id: result.providerId } })}
            style={({ pressed }) => pressed && styles.pressed}>
            <Text style={styles.subheading}>{result.providerName}</Text>
          </Pressable>
          {result.address ? <Text style={styles.text}>{result.address}</Text> : null}
          <Muted>{`Távolság: ${formatDecimal(result.distanceKm)} km`}</Muted>
          <Text style={styles.text}>Legkorábbi szabad időpontok:</Text>
          <View style={styles.chips}>
            {result.slots.map((slot) => (
              <Pressable
                key={slot.slotId}
                accessibilityRole="button"
                accessibilityLabel={`${formatDateTime(slot.startsAt)}, ${slot.serviceName} foglalása`}
                onPress={() =>
                  router.push({
                    pathname: '/book',
                    params: { providerId: result.providerId, serviceId: slot.serviceId, slotId: slot.slotId },
                  })
                }
                style={({ pressed }) => [styles.chip, pressed && styles.pressed]}>
                <Text style={styles.chipTextSelected}>{formatDateTime(slot.startsAt)}</Text>
                <Muted>{slot.serviceName}</Muted>
              </Pressable>
            ))}
          </View>
          {result.totalSlots > result.slots.length ? (
            <Pressable
              accessibilityRole="link"
              onPress={() => router.push({ pathname: '/providers/[id]', params: { id: result.providerId } })}
              style={({ pressed }) => pressed && styles.pressed}>
              <Text style={styles.chipTextSelected}>{`Összes időpont (${result.totalSlots})`}</Text>
            </Pressable>
          ) : null}
        </Card>
      ))}
    </Screen>
  );
}
