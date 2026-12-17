import { router, useLocalSearchParams } from 'expo-router';

import { api } from '@/api/endpoints';
import { ErrorNotice } from '@/components/ErrorNotice';
import { Button, Heading, Loading, Muted, Screen } from '@/components/ui';
import { useAsync } from '@/hooks/useAsync';
import { ManageBooking } from '@/screens/ManageBooking';

/** Foglalás kezelése a kezelő hivatkozással: részletek, időpont-módosítás és lemondás. */
export default function ManageBookingScreen() {
  const { id = '', token = '', confirmed } = useLocalSearchParams<{ id?: string; token?: string; confirmed?: string }>();
  const loaded = useAsync(() => api.booking(id, token), [id, token], !!id && !!token);

  if (!id || !token) return <InvalidLink />;
  if (loaded.loading) return <Screen><Loading /></Screen>;
  if (loaded.error?.type === 'not-found' || loaded.error?.type === 'validation') return <InvalidLink />;
  if (loaded.error || !loaded.data) {
    return <Screen>{loaded.error ? <ErrorNotice error={loaded.error} onRetry={loaded.reload} /> : null}</Screen>;
  }
  return <ManageBooking initial={loaded.data} token={token} justConfirmed={confirmed === '1'} />;
}

function InvalidLink() {
  return (
    <Screen>
      <Heading>A hivatkozás nem érvényes</Heading>
      <Muted>
        A hivatkozás hibás vagy már nem használható. Kérjen új kezelő hivatkozást az e-mail címére; a levélben minden
        jövőbeli foglalása szerepel.
      </Muted>
      <Button label="Új kezelő hivatkozás kérése" onPress={() => router.push('/bookings/manage-request')} />
    </Screen>
  );
}
