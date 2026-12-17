import { router } from 'expo-router';
import { useState } from 'react';
import { Text } from 'react-native';

import { api } from '@/api/endpoints';
import type { AlternativeSlot, ApiError, PublicProvider } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { SlotCalendar } from '@/components/SlotCalendar';
import { SlotPicker } from '@/components/SlotPicker';
import { Button, Card, Checkbox, Field, Heading, Muted, Screen, Subheading, styles } from '@/components/ui';
import { formatDateTime } from '@/domain/format';
import { newIdempotencyKey } from '@/domain/idempotency';
import { type FieldErrors, hasErrors, validateBooking } from '@/domain/validation';
import { asApiError } from '@/hooks/useAsync';

/**
 * Foglalási űrlap. Egy foglalási kísérlet egy kérésazonosítót használ: az újrapróbálás (hálózati hiba, dupla
 * érintés) ugyanazt küldi, így legfeljebb egy foglalás jön létre; másik időpont választása új kulcsot ad.
 */
export function BookingForm({
  provider,
  serviceId,
  initialSlotId,
  openSlots,
}: {
  provider: PublicProvider;
  serviceId: string;
  initialSlotId: string;
  openSlots: { id: string; startsAt: string }[];
}) {
  const service = provider.services.find((candidate) => candidate.id === serviceId);
  const [slotId, setSlotId] = useState(initialSlotId);
  const [knownSlots, setKnownSlots] = useState(openSlots);
  const [idempotencyKey, setIdempotencyKey] = useState(newIdempotencyKey);
  const [guestName, setGuestName] = useState('');
  const [guestEmail, setGuestEmail] = useState('');
  const [privacyAccepted, setPrivacyAccepted] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [error, setError] = useState<ApiError>();
  const [alternatives, setAlternatives] = useState<AlternativeSlot[]>([]);
  const [busy, setBusy] = useState(false);

  const slot = knownSlots.find((candidate) => candidate.id === slotId);

  function chooseSlot(next: { id: string; startsAt: string }) {
    if (!knownSlots.some((candidate) => candidate.id === next.id)) setKnownSlots([...knownSlots, next]);
    setSlotId(next.id);
    setIdempotencyKey(newIdempotencyKey());
    setAlternatives([]);
    setError(undefined);
  }

  async function submit() {
    if (busy) return;
    const local = validateBooking({ guestName, guestEmail, privacyAccepted });
    setFieldErrors(local);
    if (hasErrors(local)) return;
    setBusy(true);
    setError(undefined);
    try {
      const accepted = await api.requestBooking(
        { availabilitySlotId: slotId, guestName: guestName.trim(), guestEmail: guestEmail.trim(), privacyAccepted },
        idempotencyKey,
      );
      router.replace({
        pathname: '/booking-requested',
        params: { expiresAt: accepted.confirmationExpiresAt ?? '', holdMinutes: String(accepted.holdMinutes) },
      });
    } catch (failure) {
      const apiError = asApiError(failure);
      setFieldErrors(apiError.fieldErrors);
      setAlternatives(apiError.type === 'conflict' ? apiError.alternatives : []);
      setError(apiError);
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Heading>Időpontfoglalás</Heading>
      <Card>
        <Text style={styles.subheading}>{provider.name}</Text>
        {provider.address ? <Text style={styles.text}>{provider.address}</Text> : null}
        <Text style={styles.text}>{service?.name ?? 'Szolgáltatás'}</Text>
        <Text style={styles.text} accessibilityLabel="Kiválasztott időpont">
          {slot ? formatDateTime(slot.startsAt) : 'Ez az időpont már nem foglalható; válasszon másikat lent.'}
        </Text>
      </Card>
      {!slot ? <SlotCalendar slots={knownSlots} selectedId={slotId} onSelect={chooseSlot} /> : null}

      <Field
        label="Név"
        value={guestName}
        onChangeText={setGuestName}
        error={fieldErrors.guestName}
        autoComplete="name"
        textContentType="name"
        maxLength={120}
      />
      <Field
        label="E-mail cím"
        value={guestEmail}
        onChangeText={setGuestEmail}
        error={fieldErrors.guestEmail}
        hint="Ide küldjük a megerősítő hivatkozást."
        autoComplete="email"
        keyboardType="email-address"
        autoCapitalize="none"
        textContentType="emailAddress"
      />
      <Checkbox
        label="Elfogadom az adatkezelési tájékoztatót: a nevemet és e-mail címemet a foglalás kezeléséhez használják."
        checked={privacyAccepted}
        onChange={setPrivacyAccepted}
        error={fieldErrors.privacyAccepted}
      />
      {fieldErrors.availabilitySlotId ? <Text style={styles.fieldError}>{fieldErrors.availabilitySlotId}</Text> : null}
      {error && error.type !== 'validation' ? <ErrorNotice error={error} onRetry={submit} /> : null}
      {alternatives.length > 0 ? (
        <>
          <Subheading>Szabad időpontok ennél a szakembernél</Subheading>
          <SlotPicker
            slots={alternatives.map((alternative) => ({ id: alternative.id, startsAt: alternative.startsAt }))}
            onSelect={chooseSlot}
          />
        </>
      ) : null}
      <Button label="Foglalás elküldése" onPress={submit} busy={busy} disabled={!slot} />
      <Muted>A foglalás a levélben kapott hivatkozással történő megerősítés után érvényes.</Muted>
    </Screen>
  );
}
