import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';

import { api } from '@/api/endpoints';
import type { ApiError } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { Button, Heading, Muted, Screen } from '@/components/ui';
import { parseAppLink } from '@/domain/links';
import { asApiError } from '@/hooks/useAsync';
import { saveBooking } from '@/storage/savedBookings';

/** A levélben kapott megerősítő hivatkozás képernyője (ugyanaz az út, mint a weboldalon: `/bookings/confirm`). */
export default function ConfirmBookingScreen() {
  const { id = '', token = '' } = useLocalSearchParams<{ id?: string; token?: string }>();
  const valid = parseAppLink(`/bookings/confirm?id=${id}&token=${token}`) !== null;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError>();

  async function confirm() {
    setBusy(true);
    setError(undefined);
    try {
      const confirmed = await api.confirmBooking(id, token);
      await saveBooking(confirmed.booking, confirmed.manageToken);
      router.replace({ pathname: '/bookings/manage', params: { id, token: confirmed.manageToken, confirmed: '1' } });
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
        <Button label="Vissza a keresőhöz" variant="secondary" onPress={() => router.navigate('/')} />
      </Screen>
    );
  }

  const expired = error?.type === 'conflict' || error?.type === 'not-found';
  return (
    <Screen>
      <Heading>Foglalás megerősítése</Heading>
      <Muted>A megerősítéssel a foglalás véglegessé válik, és visszaigazoló levelet küldünk a kezelő hivatkozással.</Muted>
      {error ? <ErrorNotice error={error} onRetry={confirm} /> : null}
      {expired ? (
        <Button label="Új időpont keresése" variant="secondary" onPress={() => router.navigate('/')} />
      ) : (
        <Button label="Foglalás megerősítése" onPress={confirm} busy={busy} />
      )}
    </Screen>
  );
}
