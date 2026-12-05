import { useQuery, useQueryClient } from '@tanstack/react-query';
import * as Linking from 'expo-linking';
import { useRouter } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';
import { LogIn, Monitor, User as UserIcon, UserPlus } from 'lucide-react-native';
import { useMemo, useState } from 'react';
import {
  Alert,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { ApiError } from '@/api/client';
import {
  fetchClienteDatosApi,
  fetchClienteDescargasApi,
  fetchClientePedidosApi,
  generarPreferenciaSaldoApi,
} from '@/api/endpoints';
import type { ClienteDescargaDto } from '@/api/types';
import { AppBadge, AppButton, AppCard, ErrorBanner, LoadingState } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import { parsePagoRetornoUrl } from '@/features/checkout/checkoutPayload';
import { DatosSection, SeguridadSection } from '@/features/perfil/DatosYSeguridadSections';
import { DescargasSection } from '@/features/perfil/DescargasSection';
import { PedidosSection } from '@/features/perfil/PedidosSection';
import { descargarYCompartirPack } from '@/features/perfil/packDownloadService';
import { calcularResumenPerfil, formatShortDate, type PerfilTab } from '@/features/perfil/perfilLogic';
import { useAuthStore } from '@/stores/authStore';
import { useCartStore } from '@/stores/cartStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

const TABS: { key: PerfilTab; label: string }[] = [
  { key: 'pedidos', label: 'Pedidos' },
  { key: 'descargas', label: 'Descargas' },
  { key: 'datos', label: 'Datos' },
  { key: 'seguridad', label: 'Seguridad' },
];

export default function PerfilScreen() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { palette } = useAppTheme();

  const user = useAuthStore((s) => s.user);
  const token = useAuthStore((s) => s.token);
  const logout = useAuthStore((s) => s.logout);
  const clearLocalSession = useAuthStore((s) => s.clearLocalSession);
  const hydrate = useAuthStore((s) => s.hydrate);
  const clearCart = useCartStore((s) => s.clearCart);

  const isCliente = user?.rol === 'CLIENTE';

  const [activeTab, setActiveTab] = useState<PerfilTab>('pedidos');
  const [payingPedidoId, setPayingPedidoId] = useState<number | null>(null);
  const [downloadingId, setDownloadingId] = useState<number | null>(null);
  const [downloadProgress, setDownloadProgress] = useState<number>(0);

  const datosQuery = useQuery({
    queryKey: ['cliente-datos'],
    queryFn: fetchClienteDatosApi,
    enabled: Boolean(token && isCliente),
  });

  const pedidosQuery = useQuery({
    queryKey: ['cliente-pedidos'],
    queryFn: fetchClientePedidosApi,
    enabled: Boolean(token && isCliente),
  });

  const descargasQuery = useQuery({
    queryKey: ['cliente-descargas'],
    queryFn: fetchClienteDescargasApi,
    enabled: Boolean(token && isCliente),
  });

  const pedidos = useMemo(() => pedidosQuery.data ?? [], [pedidosQuery.data]);
  const descargas = useMemo(() => descargasQuery.data ?? [], [descargasQuery.data]);
  const resumen = useMemo(
    () => calcularResumenPerfil(pedidos, descargas),
    [pedidos, descargas]
  );

  const refreshAll = async () => {
    await Promise.all([
      datosQuery.refetch(),
      pedidosQuery.refetch(),
      descargasQuery.refetch(),
    ]);
  };

  const handlePaySaldo = async (pedidoId: number) => {
    setPayingPedidoId(pedidoId);
    try {
      const mobileReturnUrl = Linking.createURL('pago-retorno');
      const res = await generarPreferenciaSaldoApi(pedidoId, mobileReturnUrl);
      if (!res.initPoint || !/^https?:\/\//i.test(res.initPoint)) {
        throw new Error('No se recibió un enlace válido de Mercado Pago.');
      }
      const browserResult = await WebBrowser.openAuthSessionAsync(res.initPoint, mobileReturnUrl);
      void queryClient.invalidateQueries({ queryKey: ['cliente-pedidos'] });
      void queryClient.invalidateQueries({ queryKey: ['cliente-descargas'] });

      if (browserResult.type === 'success' && browserResult.url) {
        const parsed = parsePagoRetornoUrl(browserResult.url);
        router.push({
          pathname: '/pago-retorno',
          params: {
            pago: parsed.pago,
            pedidoId: String(parsed.pedidoId ?? pedidoId),
            codigo: res.codigo ?? '',
          },
        });
      }
    } catch (err) {
      Alert.alert(
        'No se pudo iniciar el pago',
        err instanceof ApiError
          ? err.message
          : err instanceof Error
            ? err.message
            : 'Intentá nuevamente en unos segundos.'
      );
    } finally {
      setPayingPedidoId(null);
    }
  };

  const handleDownloadPack = async (item: ClienteDescargaDto) => {
    setDownloadingId(item.detalleId);
    setDownloadProgress(0);
    try {
      await descargarYCompartirPack(item, token, (pct) => setDownloadProgress(pct));
      void queryClient.invalidateQueries({ queryKey: ['cliente-descargas'] });
    } catch (err) {
      Alert.alert(
        'Error al descargar',
        err instanceof Error ? err.message : 'No se pudo descargar el archivo.'
      );
    } finally {
      setDownloadingId(null);
      setDownloadProgress(0);
    }
  };

  const initials = (datosQuery.data?.nombre || user?.nombre || 'MZ')
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => (part[0] ?? '').toUpperCase())
    .join('');

  if (!user) {
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top']}>
        <ScrollView contentContainerStyle={styles.content}>
          <Text style={[styles.pageTitle, { color: palette.text }]}>Mi Perfil</Text>

          <AppCard style={styles.guestCard}>
            <View style={[styles.avatarCircle, { backgroundColor: palette.primarySoft }]}>
              <UserIcon size={28} color={palette.primary} />
            </View>
            <Text style={[styles.guestTitle, { color: palette.text }]}>
              Iniciá sesión en tu cuenta
            </Text>
            <Text style={[styles.guestDesc, { color: palette.textMuted }]}>
              Seguí tus pedidos, pagá saldos con Mercado Pago y descargá tus packs digitales desde
              el celular.
            </Text>
            <View style={styles.guestBtns}>
              <AppButton
                label="Iniciar sesión"
                onPress={() => router.push('/(auth)/login')}
                icon={<LogIn size={17} color={palette.primaryContrast} />}
              />
              <AppButton
                label="Crear cuenta nueva"
                variant="secondary"
                onPress={() => router.push('/(auth)/registro')}
                icon={<UserPlus size={17} color={palette.text} />}
              />
            </View>
          </AppCard>

          <SeguridadSection
            isAuthenticated={false}
            isCliente={false}
            onLogout={() => void logout()}
            onAccountDeleted={() => undefined}
          />
        </ScrollView>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top']}>
      <ScrollView
        contentContainerStyle={styles.content}
        keyboardShouldPersistTaps="handled"
        refreshControl={
          isCliente ? (
            <RefreshControl
              refreshing={pedidosQuery.isRefetching || descargasQuery.isRefetching}
              onRefresh={() => void refreshAll()}
              tintColor={palette.primary}
            />
          ) : undefined
        }>
        <Text style={[styles.pageTitle, { color: palette.text }]}>Mi Perfil</Text>

        {/* Identity & KPIs Hero */}
        <AppCard style={styles.profileCard}>
          <View style={styles.identityRow}>
            <View style={[styles.avatarCircle, { backgroundColor: palette.primary }]}>
              <Text style={[styles.avatarText, { color: palette.primaryContrast }]}>
                {initials || 'U'}
              </Text>
            </View>
            <View style={styles.identityCopy}>
              <AppBadge
                label={isCliente ? 'Cuenta Cliente' : `Rol ${user.rol}`}
                tone={isCliente ? 'primary' : 'warning'}
              />
              <Text style={[styles.userName, { color: palette.text }]}>
                {datosQuery.data?.nombre || user.nombre}
              </Text>
              <Text style={[styles.userEmail, { color: palette.textMuted }]}>
                {user.email}
                {datosQuery.data?.fechaAlta
                  ? ` · Desde ${formatShortDate(datosQuery.data.fechaAlta)}`
                  : ''}
              </Text>
            </View>
          </View>

          {isCliente ? (
            <View style={[styles.kpiGrid, { backgroundColor: palette.surface2 }]}>
              <View style={styles.kpiCell}>
                <Text style={[styles.kpiLabel, { color: palette.textMuted }]}>Pedidos</Text>
                <Text style={[styles.kpiVal, { color: palette.text }]}>{resumen.totalPedidos}</Text>
              </View>
              <View style={styles.kpiCell}>
                <Text style={[styles.kpiLabel, { color: palette.textMuted }]}>Saldo pend.</Text>
                <Text
                  style={[
                    styles.kpiVal,
                    { color: resumen.saldoPendienteTotal > 0 ? palette.accent : palette.success },
                  ]}>
                  {formatArsMoney(resumen.saldoPendienteTotal)}
                </Text>
              </View>
              <View style={styles.kpiCell}>
                <Text style={[styles.kpiLabel, { color: palette.textMuted }]}>Packs</Text>
                <Text style={[styles.kpiVal, { color: palette.primary }]}>
                  {resumen.totalDescargas}
                </Text>
              </View>
            </View>
          ) : (
            <View
              style={[
                styles.staffNotice,
                { backgroundColor: palette.warningSoft, borderColor: palette.warning },
              ]}>
              <Monitor size={18} color={palette.warning} />
              <Text style={[styles.staffNoticeText, { color: palette.warning }]}>
                El panel interno de gestión ({user.rol}) se opera desde la versión web de PC. En
                esta app podés navegar la tienda pública normalmente.
              </Text>
            </View>
          )}
        </AppCard>

        {!isCliente ? (
          <SeguridadSection
            isAuthenticated={false}
            isCliente={false}
            onLogout={() => void logout()}
            onAccountDeleted={() => undefined}
          />
        ) : (
          <>
            {/* 4-Tab Bar */}
            <View style={styles.tabsRow}>
              {TABS.map((tab) => {
                const active = activeTab === tab.key;
                return (
                  <Pressable
                    key={tab.key}
                    onPress={() => setActiveTab(tab.key)}
                    style={[
                      styles.tabBtn,
                      {
                        backgroundColor: active ? palette.primary : palette.surface,
                        borderColor: active ? palette.primary : palette.border,
                      },
                    ]}>
                    <Text
                      style={[
                        styles.tabText,
                        { color: active ? palette.primaryContrast : palette.textMuted },
                      ]}>
                      {tab.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            {activeTab === 'pedidos' ? (
              pedidosQuery.isPending ? (
                <LoadingState label="Cargando tus pedidos..." />
              ) : pedidosQuery.isError ? (
                <ErrorBanner
                  message="No se pudieron cargar tus pedidos."
                  onRetry={() => void pedidosQuery.refetch()}
                />
              ) : (
                <PedidosSection
                  pedidos={pedidos}
                  payingPedidoId={payingPedidoId}
                  onPaySaldo={(id) => void handlePaySaldo(id)}
                  onGoCatalog={() => router.push('/(tabs)/catalogo')}
                />
              )
            ) : null}

            {activeTab === 'descargas' ? (
              descargasQuery.isPending ? (
                <LoadingState label="Cargando tus packs digitales..." />
              ) : descargasQuery.isError ? (
                <ErrorBanner
                  message="No se pudieron cargar tus descargas."
                  onRetry={() => void descargasQuery.refetch()}
                />
              ) : (
                <DescargasSection
                  descargas={descargas}
                  downloadingId={downloadingId}
                  downloadProgress={downloadProgress}
                  payingPedidoId={payingPedidoId}
                  onDownload={(item) => void handleDownloadPack(item)}
                  onPaySaldo={(id) => void handlePaySaldo(id)}
                  onExplorePacks={() =>
                    router.push({
                      pathname: '/(tabs)/catalogo',
                      params: { modo: 'DISENOS_LISTOS' },
                    })
                  }
                />
              )
            ) : null}

            {activeTab === 'datos' ? (
              <DatosSection
                datos={datosQuery.data}
                onSaved={() => {
                  void datosQuery.refetch();
                  void hydrate();
                }}
              />
            ) : null}

            {activeTab === 'seguridad' ? (
              <SeguridadSection
                isCliente
                onLogout={() => {
                  queryClient.clear();
                  void logout();
                }}
                onAccountDeleted={() => {
                  clearCart();
                  queryClient.clear();
                  void clearLocalSession();
                  Alert.alert('Cuenta eliminada', 'Tu cuenta fue eliminada correctamente.');
                }}
              />
            ) : null}
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  content: {
    padding: SpacingScale.lg,
    gap: SpacingScale.md,
    paddingBottom: 28,
  },
  pageTitle: { ...Typography.headlineLg },
  guestCard: {
    alignItems: 'center',
    gap: SpacingScale.md,
  },
  avatarCircle: {
    width: 58,
    height: 58,
    borderRadius: 29,
    alignItems: 'center',
    justifyContent: 'center',
  },
  avatarText: { fontFamily: Fonts.bold, fontSize: 20 },
  guestTitle: { fontFamily: Fonts.bold, fontSize: 19, textAlign: 'center' },
  guestDesc: { ...Typography.bodyMd, textAlign: 'center' },
  guestBtns: { alignSelf: 'stretch', gap: SpacingScale.sm, marginTop: 4 },
  profileCard: { gap: SpacingScale.md },
  identityRow: { flexDirection: 'row', alignItems: 'center', gap: SpacingScale.md },
  identityCopy: { flex: 1, gap: 3 },
  userName: { fontFamily: Fonts.bold, fontSize: 19 },
  userEmail: { ...Typography.bodySm },
  kpiGrid: {
    flexDirection: 'row',
    borderRadius: Radii.md,
    paddingVertical: 10,
    paddingHorizontal: 8,
  },
  kpiCell: { flex: 1, alignItems: 'center', gap: 2 },
  kpiLabel: { fontFamily: Fonts.semiBold, fontSize: 11 },
  kpiVal: { fontFamily: Fonts.bold, fontSize: 16, ...Typography.tabular },
  staffNotice: {
    flexDirection: 'row',
    gap: 10,
    padding: 12,
    borderRadius: Radii.md,
    borderWidth: 1,
    alignItems: 'flex-start',
  },
  staffNoticeText: { flex: 1, fontFamily: Fonts.semiBold, fontSize: 13, lineHeight: 18 },
  tabsRow: {
    flexDirection: 'row',
    gap: 6,
  },
  tabBtn: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 10,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  tabText: { fontFamily: Fonts.semiBold, fontSize: 12 },
});
