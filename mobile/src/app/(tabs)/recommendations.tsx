import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, Text } from 'react-native';

import { api } from '@/api/endpoints';
import type { ApiError, NearbyRecommendation } from '@/api/types';
import { CalendarPicker } from '@/components/CalendarPicker';
import { ErrorNotice } from '@/components/ErrorNotice';
import { SettlementInput } from '@/components/SettlementInput';
import { Button, Card, ChoiceList, Heading, Muted, Screen, styles } from '@/components/ui';
import { formatDateTime, formatDecimal } from '@/domain/format';
import { asApiError, useAsync } from '@/hooks/useAsync';

/**
 * Ajánlott időpontok kategória, kiinduló település és (opcionális) naptári időszak szerint, a távolság, majd az
 * időpont sorrendjében – ugyanaz a logika, mint a weboldalon.
 */
export default function RecommendationsScreen() {
  const categories = useAsync(() => api.categories(), []);
  const [categoryId, setCategoryId] = useState<string>();
  const [settlement, setSettlement] = useState('');
  const [from, setFrom] = useState<string>();
  const [to, setTo] = useState<string>();
  const [results, setResults] = useState<NearbyRecommendation[]>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<ApiError>();
  const [busy, setBusy] = useState(false);

  async function search() {
    setBusy(true);
    setError(undefined);
    setFieldErrors({});
    try {
      setResults(await api.nearbyRecommendations({ categoryId, settlement: settlement.trim(), from, to }));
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
      <Muted>A közeli szakemberek legkorábbi szabad időpontjai a választott településtől mért távolság szerint.</Muted>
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
        <Pressable
          key={result.slotId}
          accessibilityRole="button"
          accessibilityLabel={`${result.providerName}, ${formatDateTime(result.startsAt)} foglalása`}
          onPress={() =>
            router.push({
              pathname: '/book',
              params: { providerId: result.providerId, serviceId: result.serviceId, slotId: result.slotId },
            })
          }
          style={({ pressed }) => pressed && styles.pressed}>
          <Card>
            <Text style={styles.subheading}>{result.providerName}</Text>
            {result.address ? <Text style={styles.text}>{result.address}</Text> : null}
            <Text style={styles.text}>{result.serviceName}</Text>
            <Text style={styles.text}>{formatDateTime(result.startsAt)}</Text>
            <Muted>{`${formatDecimal(result.distanceKm)} km`}</Muted>
          </Card>
        </Pressable>
      ))}
    </Screen>
  );
}
