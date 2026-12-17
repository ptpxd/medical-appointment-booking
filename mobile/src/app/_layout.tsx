import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';

import { colors } from '@/components/theme';

SplashScreen.preventAutoHideAsync().catch(() => undefined);

/** Gyökér-navigáció: a lapok (kereső, ajánlás, foglalásaim) és fölöttük a részletképernyők. */
export default function RootLayout() {
  useEffect(() => {
    SplashScreen.hideAsync().catch(() => undefined);
  }, []);

  return (
    <>
      <StatusBar style="dark" />
      <Stack
        screenOptions={{
          headerTintColor: colors.primary,
          headerTitleStyle: { color: colors.text },
          headerBackTitle: 'Vissza',
          contentStyle: { backgroundColor: colors.background },
        }}>
        <Stack.Screen name="(tabs)" options={{ headerShown: false, title: 'Időpontfoglaló' }} />
        <Stack.Screen name="providers/[id]" options={{ title: 'Szakember' }} />
        <Stack.Screen name="providers/[id]/review" options={{ title: 'Vélemény írása' }} />
        <Stack.Screen name="book" options={{ title: 'Foglalás' }} />
        <Stack.Screen name="booking-requested" options={{ title: 'Nézze meg a leveleit' }} />
        <Stack.Screen name="bookings/confirm" options={{ title: 'Foglalás megerősítése' }} />
        <Stack.Screen name="bookings/manage" options={{ title: 'Foglalás kezelése' }} />
        <Stack.Screen name="bookings/manage-request" options={{ title: 'Kezelő hivatkozás kérése' }} />
        <Stack.Screen name="reviews/confirm" options={{ title: 'Vélemény megerősítése' }} />
      </Stack>
    </>
  );
}
