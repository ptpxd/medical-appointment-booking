import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Image, Linking, ScrollView, StyleSheet, Text, View } from 'react-native';

import { api } from '@/api/endpoints';
import type { PublicProvider } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { RatingSummary } from '@/components/RatingStars';
import { SlotPicker } from '@/components/SlotPicker';
import { spacing } from '@/components/theme';
import { Button, Card, ChoiceList, Heading, Loading, Muted, Notice, Screen, Subheading, styles as ui } from '@/components/ui';
import { formatDateTime, formatDay } from '@/domain/format';
import { mapUrl } from '@/domain/map';
import { useAsync } from '@/hooks/useAsync';

/** Szakember adatlapja: adatok, térképhivatkozás, fotók, szolgáltatások, szabad időpontok, vélemények. */
export default function ProviderScreen() {
  const params = useLocalSearchParams<{ id: string; serviceId?: string }>();
  const provider = useAsync(() => api.provider(params.id), [params.id]);

  if (provider.loading) return <Screen><Loading /></Screen>;
  if (provider.error || !provider.data) {
    return (
      <Screen>
        {provider.error ? <ErrorNotice error={provider.error} onRetry={provider.reload} /> : null}
        <Button label="Vissza a keresőhöz" variant="secondary" onPress={() => router.navigate('/')} />
      </Screen>
    );
  }
  return <ProviderDetail provider={provider.data} initialServiceId={params.serviceId} />;
}

function ProviderDetail({ provider, initialServiceId }: { provider: PublicProvider; initialServiceId?: string }) {
  const [serviceId, setServiceId] = useState(
    provider.services.some((service) => service.id === initialServiceId) ? initialServiceId : provider.services[0]?.id,
  );
  const slots = useAsync(() => api.availability(provider.id, serviceId!), [provider.id, serviceId], !!serviceId);
  const reviews = useAsync(() => api.reviews(provider.id), [provider.id]);

  return (
    <Screen>
      <Heading>{provider.name}</Heading>
      <RatingSummary average={provider.rating?.average ?? null} total={provider.rating?.total ?? 0} />
      {provider.description ? <Text style={ui.text}>{provider.description}</Text> : null}
      <Card>
        {provider.address ? <Text style={ui.text}>{provider.address}</Text> : <Muted>A cím nincs megadva.</Muted>}
        {provider.publicContact ? <Text style={ui.text}>Elérhetőség: {provider.publicContact}</Text> : null}
        {provider.latitude !== null && provider.longitude !== null ? (
          <Button
            label="Megnyitás térképen"
            variant="secondary"
            accessibilityHint="Az OpenStreetMap térképet nyitja meg"
            onPress={() => Linking.openURL(mapUrl(provider.latitude!, provider.longitude!))}
          />
        ) : null}
      </Card>

      {provider.photos.length > 0 ? (
        <ScrollView horizontal contentContainerStyle={styles.photos} accessibilityLabel="Rendelőfotók">
          {provider.photos.map((photo) => (
            <View key={photo.id} style={styles.photo}>
              <Image
                source={{ uri: photo.url }}
                style={styles.image}
                accessibilityLabel={photo.caption ?? 'Rendelőfotó'}
                resizeMode="cover"
              />
              {photo.caption ? <Muted>{photo.caption}</Muted> : null}
            </View>
          ))}
        </ScrollView>
      ) : null}

      <Subheading>Időpontfoglalás</Subheading>
      {provider.services.length === 0 ? (
        <Muted>Ennél a szakembernél most nincs foglalható szolgáltatás.</Muted>
      ) : (
        <ChoiceList
          label="Szolgáltatás"
          value={serviceId}
          onChange={setServiceId}
          options={provider.services.map((service) => ({
            value: service.id,
            label: service.durationMinutes ? `${service.name} (${service.durationMinutes} perc)` : service.name,
          }))}
        />
      )}
      {slots.loading ? <Loading label="Szabad időpontok betöltése…" /> : null}
      {slots.error ? <ErrorNotice error={slots.error} onRetry={slots.reload} /> : null}
      {!provider.bookingEnabled ? (
        <Notice tone="info">{BOOKING_OFF}</Notice>
      ) : null}
      {slots.data && serviceId && !provider.bookingEnabled ? (
        slots.data.length === 0 ? (
          <Muted>Ehhez a szolgáltatáshoz jelenleg nincs szabad jövőbeli időpont.</Muted>
        ) : (
          slots.data.map((slot) => (
            <Text key={slot.id} style={ui.text}>
              {formatDateTime(slot.localStartsAt)}
            </Text>
          ))
        )
      ) : null}
      {slots.data && serviceId && provider.bookingEnabled ? (
        <SlotPicker
          slots={slots.data.map((slot) => ({ id: slot.id, startsAt: slot.localStartsAt }))}
          onSelect={(slot) =>
            router.push({ pathname: '/book', params: { providerId: provider.id, serviceId, slotId: slot.id } })
          }
        />
      ) : null}

      <Subheading>Vélemények</Subheading>
      {reviews.error ? <ErrorNotice error={reviews.error} onRetry={reviews.reload} /> : null}
      {reviews.data ? (
        <>
          <RatingSummary average={reviews.data.average} total={reviews.data.total} />
          {reviews.data.reviews.map((review, index) => (
            <Card key={`${review.publishedAt}-${index}`}>
              <Text style={ui.text}>
                <Text style={styles.bold}>{review.nickname}</Text>
                {`  ${'★'.repeat(review.rating)}${'☆'.repeat(5 - review.rating)}`}
              </Text>
              <Muted>{formatDay(review.publishedAt)}</Muted>
              <Text style={ui.text}>{review.body}</Text>
            </Card>
          ))}
        </>
      ) : null}
      {provider.bookingEnabled ? (
        <Button
          label="Vélemény írása"
          variant="secondary"
          onPress={() => router.push({ pathname: '/providers/[id]/review', params: { id: provider.id } })}
        />
      ) : (
        <Muted>Véleményt írni jelenleg nem lehet.</Muted>
      )}
    </Screen>
  );
}

const BOOKING_OFF =
  'Az online foglalás jelenleg nem érhető el. A szabad időpontok tájékoztató jellegűek; kérjük, vegye fel a kapcsolatot a rendelővel.';

const styles = StyleSheet.create({
  photos: { gap: spacing.md },
  photo: { width: 220, gap: spacing.xs },
  image: { width: 220, height: 150, borderRadius: 8, backgroundColor: '#e5e7eb' },
  bold: { fontWeight: '700' },
});
