import { router, useLocalSearchParams } from 'expo-router';

import { api } from '@/api/endpoints';
import { ErrorNotice } from '@/components/ErrorNotice';
import { Button, Loading, Notice, Screen } from '@/components/ui';
import { useAsync } from '@/hooks/useAsync';
import { BookingForm } from '@/screens/BookingForm';

/** Foglalási űrlap egy kiválasztott időpontra (a szakember adatlapjáról vagy egy ajánlásból). */
export default function BookScreen() {
  const params = useLocalSearchParams<{ providerId: string; serviceId: string; slotId: string }>();
  const provider = useAsync(() => api.provider(params.providerId), [params.providerId]);
  const slots = useAsync(() => api.availability(params.providerId, params.serviceId), [params.providerId, params.serviceId]);

  if (provider.loading || slots.loading) return <Screen><Loading /></Screen>;
  const loadError = provider.error ?? slots.error;
  if (loadError || !provider.data || !slots.data) {
    return (
      <Screen>
        {loadError ? <ErrorNotice error={loadError} onRetry={() => { provider.reload(); slots.reload(); }} /> : null}
      </Screen>
    );
  }
  if (!provider.data.bookingEnabled) {
    return (
      <Screen>
        <Notice tone="info">
          Az online foglalás jelenleg nem érhető el. Kérjük, vegye fel a kapcsolatot a rendelővel.
        </Notice>
        <Button label="Vissza a keresőhöz" variant="secondary" onPress={() => router.navigate('/')} />
      </Screen>
    );
  }
  return (
    <BookingForm
      provider={provider.data}
      serviceId={params.serviceId}
      initialSlotId={params.slotId}
      openSlots={slots.data.map((slot) => ({ id: slot.id, startsAt: slot.localStartsAt }))}
    />
  );
}
