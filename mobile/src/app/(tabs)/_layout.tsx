import { Tabs } from 'expo-router';
import { Home, LayoutGrid, ShoppingBag, User } from 'lucide-react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { useCartStore } from '@/stores/cartStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts } from '@/theme/tokens';

export default function TabsLayout() {
  const { palette } = useAppTheme();
  const insets = useSafeAreaInsets();
  const cartCount = useCartStore((s) => s.items.reduce((sum, item) => sum + item.cantidad, 0));

  const bottomPad = Math.max(8, insets.bottom);

  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: palette.primary,
        tabBarInactiveTintColor: palette.textMuted,
        tabBarStyle: {
          backgroundColor: palette.surface,
          borderTopColor: palette.border,
          borderTopWidth: 1,
          height: 58 + bottomPad,
          paddingBottom: bottomPad,
          paddingTop: 8,
        },
        tabBarLabelStyle: {
          fontFamily: Fonts.bodySemiBold,
          fontSize: 11,
          letterSpacing: 0.2,
          marginTop: 2,
        },
      }}>
      <Tabs.Screen
        name="index"
        options={{
          title: 'Inicio',
          tabBarIcon: ({ color, focused }) => (
            <Home size={20} color={color} strokeWidth={focused ? 2 : 1.75} />
          ),
        }}
      />
      <Tabs.Screen
        name="catalogo"
        options={{
          title: 'Catálogo',
          tabBarIcon: ({ color, focused }) => (
            <LayoutGrid size={20} color={color} strokeWidth={focused ? 2 : 1.75} />
          ),
        }}
      />
      <Tabs.Screen
        name="carrito"
        options={{
          title: 'Carrito',
          tabBarBadge: cartCount > 0 ? cartCount : undefined,
          tabBarBadgeStyle: {
            backgroundColor: palette.danger,
            color: palette.onDanger,
            fontFamily: Fonts.bodySemiBold,
            fontSize: 11,
            minWidth: 20,
            height: 20,
            lineHeight: 19,
            borderRadius: 10,
          },
          tabBarIcon: ({ color, focused }) => (
            <ShoppingBag size={20} color={color} strokeWidth={focused ? 2 : 1.75} />
          ),
        }}
      />
      <Tabs.Screen
        name="perfil"
        options={{
          title: 'Perfil',
          tabBarIcon: ({ color, focused }) => (
            <User size={20} color={color} strokeWidth={focused ? 2 : 1.75} />
          ),
        }}
      />
    </Tabs>
  );
}
