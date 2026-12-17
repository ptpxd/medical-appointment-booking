import { router } from 'expo-router';
import { useState } from 'react';
import { Linking, Pressable, Text, View } from 'react-native';

import { apiBaseUrl } from '@/api/client';
import { api } from '@/api/endpoints';
import type { ApiError, PublicProvider } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { RatingSummary } from '@/components/RatingStars';
import { Button, Card, ChoiceList, Field, Heading, Loading, Muted, Screen, styles } from '@/components/ui';
import { asApiError, useAsync } from '@/hooks/useAsync';

const ALL = 'all';

/** Szakemberkereső: szöveg és ellátáskategória szerint; „nincs találat” csak tényleges keresés után. */
export default function SearchScreen() {
  const categories = useAsync(() => api.categories(), []);
  const [query, setQuery] = useState('');
  const [categoryId, setCategoryId] = useState<string>(ALL);
  const [results, setResults] = useState<PublicProvider[]>();
  const [searched, setSearched] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError>();

  async function search() {
    setBusy(true);
    setError(undefined);
    try {
      setResults(await api.searchProviders(query, categoryId === ALL ? undefined : categoryId));
      setSearched(true);
    } catch (failure) {
      setError(asApiError(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Heading>Szakember keresése</Heading>
      <Muted>Foglaljon időpontot fiók nélkül: név és e-mail cím elég, a foglalást e-mailben erősíti meg.</Muted>
      <Field
        label="Keresett kifejezés"
        placeholder="Név, szolgáltatás vagy város"
        value={query}
        onChangeText={setQuery}
        onSubmitEditing={search}
        returnKeyType="search"
        maxLength={120}
      />
      {categories.error ? <ErrorNotice error={categories.error} onRetry={categories.reload} /> : null}
      {categories.data && categories.data.length > 0 ? (
        <ChoiceList
          label="Ellátáskategória"
          value={categoryId}
          onChange={setCategoryId}
          options={[{ value: ALL, label: 'Összes' }, ...categories.data.map((c) => ({ value: c.id, label: c.name }))]}
        />
      ) : null}
      <Button label="Keresés" onPress={search} busy={busy} />
      {error ? <ErrorNotice error={error} onRetry={search} /> : null}
      {busy && !results ? <Loading /> : null}
      {searched && results && results.length === 0 ? (
        <Muted>Nincs találat. Próbáljon más keresőszót vagy kategóriát.</Muted>
      ) : null}
      {results?.map((provider) => <ProviderCard key={provider.id} provider={provider} />)}
      <Muted>Szolgáltató vagy kezelő? A rendelő és az időpontok kezelése a weboldalon történik.</Muted>
      <Button
        label="Szolgáltatóknak: belépés a weboldalon"
        variant="secondary"
        accessibilityHint="A weboldal belépési oldalát nyitja meg"
        onPress={() => Linking.openURL(`${apiBaseUrl()}/login`)}
      />
    </Screen>
  );
}

function ProviderCard({ provider }: { provider: PublicProvider }) {
  return (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={`${provider.name} adatlapja`}
      onPress={() => router.push({ pathname: '/providers/[id]', params: { id: provider.id } })}
      style={({ pressed }) => pressed && styles.pressed}>
      <Card>
        <Text style={styles.subheading}>{provider.name}</Text>
        {provider.address ? <Text style={styles.text}>{provider.address}</Text> : null}
        <RatingSummary average={provider.rating?.average ?? null} total={provider.rating?.total ?? 0} />
        {provider.services.length > 0 ? (
          <View>
            <Muted>{provider.services.map((service) => service.name).join(' · ')}</Muted>
          </View>
        ) : null}
      </Card>
    </Pressable>
  );
}
