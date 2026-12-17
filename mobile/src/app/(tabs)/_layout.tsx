import { Tabs } from 'expo-router/tabs';
import { Text, type ColorValue } from 'react-native';

import { colors } from '@/components/theme';

function TabIcon({ symbol, color }: { symbol: string; color: ColorValue }) {
  return <Text style={{ color, fontSize: 18 }}>{symbol}</Text>;
}

/** Fő lapok; ugyanaz telefonon és böngészőben. */
export default function TabsLayout() {
  return (
    <Tabs
      screenOptions={{
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.muted,
        headerTitleStyle: { color: colors.text },
      }}>
      <Tabs.Screen
        name="index"
        options={{ title: 'Kereső', tabBarIcon: ({ color }) => <TabIcon symbol="⌕" color={color} /> }}
      />
      <Tabs.Screen
        name="recommendations"
        options={{ title: 'Ajánlás', tabBarIcon: ({ color }) => <TabIcon symbol="★" color={color} /> }}
      />
      <Tabs.Screen
        name="my-bookings"
        options={{ title: 'Foglalásaim', tabBarIcon: ({ color }) => <TabIcon symbol="☰" color={color} /> }}
      />
    </Tabs>
  );
}
