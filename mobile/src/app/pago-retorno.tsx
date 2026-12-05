import { useQueryClient } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { CheckCircle2, Clock, XCircle } from 'lucide-react-native';
import { useEffect } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import type { EstadoPagoRetorno } from '@/api/types';
import { AppBadge, AppButton, AppCard } from '@/components/ui';
import { useCartStore } from '@/stores/cartStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, SpacingScale, Typography } from '@/theme/tokens';

function parsePagoParam(raw?: string | string[]): EstadoPagoRetorno {
  const value = (Array.isArray(raw) ? raw[0] : raw ?? '').toLowerCase();
  if (value === 'aprobado' || value === 'rechazado' || value === 'pendiente') {
    return value;
  }
  return 'pendiente';
}

export default function PagoRetornoScreen() {
  const params = useLocalSearchParams<{
    pago?: string;
    pedidoId?: string;
    codigo?: string;
  }>();
  const router = useRouter();
  const queryClient = useQueryClient();
  const { palette } = useAppTheme();
  const clearCart = useCartStore((s) => s.clearCart);

  const pago = parsePagoParam(params.pago);
  const pedidoId = Array.isArray(params.pedidoId) ? params.pedidoId[0] : params.pedidoId;
  const codigo = Array.isArray(params.codigo) ? params.codigo[0] : params.codigo;

  useEffect(() => {
    if (pago === 'aprobado' || pago === 'pendiente') {
      clearCart();
      void queryClient.invalidateQueries({ queryKey: ['cliente-pedidos'] });
      void queryClient.invalidateQueries({ queryKey: ['cliente-descargas'] });
    }
  }, [pago, clearCart, queryClient]);

  const config =
    pago === 'aprobado'
      ? {
          icon: <CheckCircle2 size={42} color={palette.success} />,
          iconBg: palette.successSoft,
          badgeTone: 'success' as const,
          badgeText: 'Pago aprobado',
          title: '¡Recibimos tu pago!',
          desc: 'Tu pedido ya está confirmado. Podés seguir su estado en producción o descargar tus packs desde Mi Perfil.',
        }
      : pago === 'rechazado'
        ? {
            icon: <XCircle size={42} color={palette.danger} />,
            iconBg: palette.dangerSoft,
            badgeTone: 'danger' as const,
            badgeText: 'Pago rechazado',
            title: 'No se pudo completar el pago',
            desc: 'Conservamos tu carrito intacto para que puedas reintentar con otro medio de pago o elegir transferencia.',
          }
        : {
            icon: <Clock size={42} color={palette.warning} />,
            iconBg: palette.warningSoft,
            badgeTone: 'warning' as const,
            badgeText: 'Pago pendiente',
            title: 'Tu pago está en verificación',
            desc: 'Apenas Mercado Pago acredite la operación, tu pedido se actualizará automáticamente en Mi Perfil.',
          };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
      <View style={styles.wrap}>
        <AppCard style={styles.card}>
          <View style={[styles.iconCircle, { backgroundColor: config.iconBg }]}>{config.icon}</View>
          <AppBadge label={config.badgeText} tone={config.badgeTone} />
          {codigo || pedidoId ? (
            <Text style={[styles.orderCode, { color: palette.textMuted }]}>
              Pedido {codigo || `#${pedidoId}`}
            </Text>
          ) : null}
          <Text style={[styles.title, { color: palette.text }]}>{config.title}</Text>
          <Text style={[styles.desc, { color: palette.textMuted }]}>{config.desc}</Text>

          <View style={styles.actions}>
            {pago === 'rechazado' ? (
              <AppButton
                label="Volver al carrito"
                onPress={() => router.replace('/(tabs)/carrito')}
              />
            ) : (
              <AppButton
                label="Ver en Mi Perfil"
                onPress={() => router.replace('/(tabs)/perfil')}
              />
            )}
            <AppButton
              label="Ir al inicio"
              variant="secondary"
              onPress={() => router.replace('/')}
            />
          </View>
        </AppCard>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  wrap: {
    flex: 1,
    padding: SpacingScale.lg,
    justifyContent: 'center',
  },
  card: {
    alignItems: 'center',
    gap: SpacingScale.md,
  },
  iconCircle: {
    width: 76,
    height: 76,
    borderRadius: 38,
    alignItems: 'center',
    justifyContent: 'center',
  },
  orderCode: { fontFamily: Fonts.semiBold, fontSize: 13 },
  title: { ...Typography.headlineLg, textAlign: 'center' },
  desc: { ...Typography.bodyMd, textAlign: 'center' },
  actions: {
    alignSelf: 'stretch',
    gap: SpacingScale.sm,
    marginTop: 6,
  },
});
