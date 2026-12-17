import { router } from 'expo-router';
import { useEffect, useState } from 'react';
import { Text } from 'react-native';

import { api } from '@/api/endpoints';
import type { ApiError, GuestBooking } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { SlotCalendar } from '@/components/SlotCalendar';
import type { SlotOption } from '@/components/SlotPicker';
import { Button, Card, Heading, Loading, Muted, Notice, Screen, Subheading, styles } from '@/components/ui';
import { formatDateTime, parseInstant } from '@/domain/format';
import { asApiError, useAsync } from '@/hooks/useAsync';
import { saveBooking } from '@/storage/savedBookings';

/**
 * Egy betöltött foglalás kezelése: részletek, módosítás másik szabad időpontra (sikertelenségnél a foglalás változatlan
 * és a lista frissül), lemondás megerősítő kérdéssel. Minden sikeres válasz a Foglalásaim listába is bekerül.
 */
export function ManageBooking({ initial, token, justConfirmed }: { initial: GuestBooking; token: string; justConfirmed: boolean }) {
  const [booking, setBooking] = useState(initial);
  const [notice, setNotice] = useState<string | undefined>(
    justConfirmed ? 'A foglalást megerősítettük. A visszaigazolást e-mailben is elküldtük.' : undefined,
  );
  const [error, setError] = useState<ApiError>();
  const [selected, setSelected] = useState<SlotOption>();
  const [confirmingCancel, setConfirmingCancel] = useState(false);
  const [busy, setBusy] = useState(false);
  const options = useAsync(
    () => api.availability(booking.provider.id, booking.service.id),
    [booking.provider.id, booking.service.id, booking.startsAt],
    booking.reschedulable,
  );

  // A szerver aktuális állapota a Foglalásaim listába is bekerül.
  useEffect(() => {
    saveBooking(booking, token).catch(() => undefined);
  }, [booking, token]);

  const currentStart = parseInstant(booking.startsAt).getTime();
  const slotOptions: SlotOption[] = (options.data ?? [])
    .map((slot) => ({ id: slot.id, startsAt: slot.localStartsAt }))
    .filter((slot) => parseInstant(slot.startsAt).getTime() !== currentStart);

  async function reschedule() {
    if (!selected) return;
    setBusy(true);
    setError(undefined);
    setNotice(undefined);
    try {
      setBooking(await api.rescheduleBooking(booking.id, token, selected.id));
      setSelected(undefined);
      setNotice('Az időpontot módosítottuk. A visszaigazolást e-mailben is elküldtük.');
    } catch (failure) {
      setError(asApiError(failure));
      setSelected(undefined);
      options.reload();
    } finally {
      setBusy(false);
    }
  }

  async function cancel() {
    setBusy(true);
    setError(undefined);
    setNotice(undefined);
    try {
      setBooking(await api.cancelBooking(booking.id, token));
      setConfirmingCancel(false);
      setNotice('A foglalást lemondtuk. Az időpont felszabadult.');
    } catch (failure) {
      setError(asApiError(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Heading>Foglalás</Heading>
      {notice ? <Notice tone="success">{notice}</Notice> : null}
      {error ? <ErrorNotice error={error} /> : null}
      <Card>
        <Text style={styles.subheading}>{booking.provider.name}</Text>
        {booking.provider.address ? <Text style={styles.text}>{booking.provider.address}</Text> : null}
        <Text style={styles.text}>{booking.service.name}</Text>
        <Text style={styles.text} accessibilityLabel="Időpont">
          {formatDateTime(booking.startsAt)}
        </Text>
        {booking.previousStartsAt ? <Muted>Korábbi időpont: {formatDateTime(booking.previousStartsAt)}</Muted> : null}
        <Text style={styles.text}>Állapot: {booking.statusLabel}</Text>
        <Muted>Foglaló: {booking.guestName}</Muted>
      </Card>

      {booking.reschedulable ? (
        <>
          <Subheading>Időpont módosítása</Subheading>
          <Muted>Ugyanennél a szakembernél, ugyanerre a szolgáltatásra választhat másik szabad időpontot.</Muted>
          {options.loading ? <Loading label="Szabad időpontok betöltése…" /> : null}
          {options.error ? <ErrorNotice error={options.error} onRetry={options.reload} /> : null}
          {options.data ? (
            <SlotCalendar
              slots={slotOptions}
              selectedId={selected?.id}
              onSelect={setSelected}
              emptyText="Most nincs másik szabad időpont."
            />
          ) : null}
          {selected ? (
            <Button
              label={`Módosítás erre: ${formatDateTime(selected.startsAt)}`}
              onPress={reschedule}
              busy={busy}
            />
          ) : null}
        </>
      ) : null}

      {booking.cancellable ? (
        <>
          <Subheading>Lemondás</Subheading>
          {confirmingCancel ? (
            <>
              <Muted>Biztosan lemondja a foglalást? A lemondás nem vonható vissza.</Muted>
              <Button label="Igen, lemondom" variant="danger" onPress={cancel} busy={busy} />
              <Button label="Mégsem" variant="secondary" onPress={() => setConfirmingCancel(false)} />
            </>
          ) : (
            <Button label="Foglalás lemondása" variant="secondary" onPress={() => setConfirmingCancel(true)} />
          )}
        </>
      ) : null}
      <Button label="Foglalásaim" variant="secondary" onPress={() => router.navigate('/my-bookings')} />
    </Screen>
  );
}
