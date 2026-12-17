import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';

import { api } from '@/api/endpoints';
import type { ApiError } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { Button, Heading, Muted, Notice, Screen } from '@/components/ui';
import { parseAppLink } from '@/domain/links';
import { asApiError } from '@/hooks/useAsync';

/** A levélben kapott vélemény-megerősítő hivatkozás képernyője (`/reviews/confirm`, mint a weboldalon). */
export default function ConfirmReviewScreen() {
  const { id = '', token = '' } = useLocalSearchParams<{ id?: string; token?: string }>();
  const valid = parseAppLink(`/reviews/confirm?id=${id}&token=${token}`) !== null;
  const [providerId, setProviderId] = useState<string>();
  const [error, setError] = useState<ApiError>();
  const [busy, setBusy] = useState(false);

  async function confirm() {
    setBusy(true);
    setError(undefined);
    try {
      setProviderId((await api.confirmReview(id, token)).providerId);
    } catch (failure) {
      setError(asApiError(failure));
    } finally {
      setBusy(false);
    }
  }

  if (!valid) {
    return (
      <Screen>
        <Heading>A hivatkozás nem érvényes</Heading>
        <Muted>Ellenőrizze, hogy a levélben kapott teljes hivatkozást nyitotta-e meg.</Muted>
      </Screen>
    );
  }
  if (providerId) {
    return (
      <Screen>
        <Heading>Vélemény megerősítve</Heading>
        <Notice tone="success">Köszönjük! A vélemény megjelent a szakember adatlapján (csak a becenévvel).</Notice>
        <Button
          label="Szakember adatlapja"
          onPress={() => router.replace({ pathname: '/providers/[id]', params: { id: providerId } })}
        />
      </Screen>
    );
  }
  return (
    <Screen>
      <Heading>Vélemény megerősítése</Heading>
      <Muted>A megerősítés után a vélemény a becenévvel megjelenik a szakember adatlapján.</Muted>
      {error ? <ErrorNotice error={error} onRetry={confirm} /> : null}
      {error?.type === 'not-found' || error?.type === 'conflict' ? null : (
        <Button label="Vélemény megerősítése" onPress={confirm} busy={busy} />
      )}
    </Screen>
  );
}
