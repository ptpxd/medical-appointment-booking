import { router, useLocalSearchParams } from 'expo-router';

import { Button, Heading, Muted, Notice, Screen } from '@/components/ui';
import { formatDateTime } from '@/domain/format';

/** Sikeres foglalási kérés után: a foglalást a levélben kapott hivatkozással kell megerősíteni. */
export default function BookingRequestedScreen() {
  const { expiresAt, holdMinutes } = useLocalSearchParams<{ expiresAt?: string; holdMinutes?: string }>();
  return (
    <Screen>
      <Heading>Nézze meg a leveleit</Heading>
      <Notice tone="success">
        {expiresAt
          ? `Megerősítő levelet küldtünk. Az időpontot ${formatDateTime(expiresAt)}-ig tartjuk fenn; addig erősítse meg a levélben lévő hivatkozással.`
          : `Megerősítő levelet küldtünk. Az időpontot ${holdMinutes ?? '30'} percig tartjuk fenn; addig erősítse meg a levélben lévő hivatkozással.`}
      </Notice>
      <Muted>
        A levélben lévő hivatkozás böngészőben is működik. Ha az alkalmazásban szeretné megerősíteni, koppintson a
        „Megnyitás az alkalmazásban” hivatkozásra, vagy másolja be a hivatkozást a Foglalásaim lapon.
      </Muted>
      <Button label="Hivatkozás beillesztése" onPress={() => router.navigate('/my-bookings')} />
      <Button label="Vissza a keresőhöz" variant="secondary" onPress={() => router.navigate('/')} />
    </Screen>
  );
}
