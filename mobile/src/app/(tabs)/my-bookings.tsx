import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, Text } from 'react-native';

import { Button, Card, Field, Heading, Muted, Screen, Subheading, styles } from '@/components/ui';
import { formatDateTime } from '@/domain/format';
import { parseAppLink, routeFor } from '@/domain/links';
import { statusLabel } from '@/domain/status';
import { clearSavedBookings, listSavedBookings, removeSavedBooking, type SavedBooking } from '@/storage/savedBookings';

/**
 * Foglalásaim: az ezen az eszközön megnyitott foglalások, a levélből bemásolt hivatkozás megnyitása és új kezelő
 * hivatkozás kérése. A lista csak az eszközön van; törlése a foglalást nem mondja le.
 */
export default function MyBookingsScreen() {
  const [saved, setSaved] = useState<SavedBooking[]>([]);
  const [link, setLink] = useState('');
  const [linkError, setLinkError] = useState<string>();
  const [confirmingClear, setConfirmingClear] = useState(false);

  const refresh = useCallback(() => {
    listSavedBookings().then(setSaved, () => setSaved([]));
  }, []);
  useFocusEffect(refresh);

  function openLink() {
    const parsed = parseAppLink(link);
    if (!parsed) {
      setLinkError('Ez nem érvényes foglalási vagy vélemény-hivatkozás. Másolja be a levélben kapott teljes hivatkozást.');
      return;
    }
    setLinkError(undefined);
    setLink('');
    router.push(routeFor(parsed));
  }

  return (
    <Screen>
      <Heading>Foglalásaim</Heading>
      <Subheading>Hivatkozás megnyitása</Subheading>
      <Field
        label="Hivatkozás a levélből"
        placeholder="https://…/bookings/manage?id=…&token=…"
        value={link}
        onChangeText={setLink}
        error={linkError}
        autoCapitalize="none"
        autoCorrect={false}
        onSubmitEditing={openLink}
      />
      <Button label="Megnyitás" onPress={openLink} disabled={!link.trim()} />

      <Subheading>Ezen az eszközön</Subheading>
      {saved.length === 0 ? (
        <Muted>Még nincs mentett foglalás. A megerősített vagy megnyitott foglalások itt jelennek meg.</Muted>
      ) : (
        saved.map((booking) => (
          <Card key={booking.id}>
            <Pressable
              accessibilityRole="link"
              accessibilityLabel={`${booking.providerName}, ${formatDateTime(booking.startsAt)} megnyitása`}
              onPress={() => router.push({ pathname: '/bookings/manage', params: { id: booking.id, token: booking.token } })}>
              <Text style={styles.subheading}>{booking.providerName}</Text>
              <Text style={styles.text}>{booking.serviceName}</Text>
              <Text style={styles.text}>{formatDateTime(booking.startsAt)}</Text>
              <Muted>{statusLabel(booking.status)}</Muted>
            </Pressable>
            <Button
              label="Eltávolítás a listából"
              variant="secondary"
              accessibilityHint="A foglalást nem mondja le, csak erről az eszközről törli"
              onPress={() => removeSavedBooking(booking.id).then(refresh)}
            />
          </Card>
        ))
      )}
      {saved.length > 0 ? (
        confirmingClear ? (
          <>
            <Muted>Minden mentett foglalás törlődik erről az eszközről. A foglalások nem mondódnak le.</Muted>
            <Button
              label="Igen, mindet törlöm"
              variant="danger"
              onPress={() => clearSavedBookings().then(() => { setConfirmingClear(false); refresh(); })}
            />
            <Button label="Mégsem" variant="secondary" onPress={() => setConfirmingClear(false)} />
          </>
        ) : (
          <Button label="Összes törlése" variant="secondary" onPress={() => setConfirmingClear(true)} />
        )
      ) : null}

      <Subheading>Elveszett a levél?</Subheading>
      <Button label="Új kezelő hivatkozás kérése" variant="secondary" onPress={() => router.push('/bookings/manage-request')} />
    </Screen>
  );
}
