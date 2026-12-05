import { useQuery } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { LinearGradient } from 'expo-linear-gradient';
import * as Linking from 'expo-linking';
import { useRouter } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import {
  ArrowRight,
  MapPin,
  MessageCircle,
  Moon,
  PenTool,
  Store,
  Sun,
  User as UserIcon,
} from 'lucide-react-native';
import { useMemo } from 'react';
import {
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { fetchTallerPublico } from '@/api/client';
import { fetchConfiguracionPagoPublica, fetchProductosPublicos } from '@/api/endpoints';
import type { ModoCatalogo } from '@/api/types';
import { AppButton, AppCard } from '@/components/ui';
import { ProductCard } from '@/features/catalogo/ProductCard';
import { toProductCardModel } from '@/features/catalogo/catalogLogic';
import { useAuthStore } from '@/stores/authStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Radii, SpacingScale, Typography } from '@/theme/tokens';

function splitTallerAddress(fullAddress?: string | null): { street: string; city: string } {
  const clean = (fullAddress ?? '').trim();
  if (!clean) {
    return {
      street: 'Pje. Vélez Sarsfield 1352',
      city: 'Resistencia, Chaco',
    };
  }
  const parts = clean.split(',').map((s) => s.trim()).filter(Boolean);
  if (parts.length <= 1) {
    return { street: clean, city: 'Resistencia, Chaco' };
  }
  return {
    street: parts[0],
    city: parts.slice(1, 3).join(', '),
  };
}

export default function HomeScreen() {
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const { palette, resolvedScheme, toggleTheme } = useAppTheme();
  const user = useAuthStore((s) => s.user);

  const productosQuery = useQuery({
    queryKey: ['productos-publicos'],
    queryFn: () => fetchProductosPublicos(),
  });

  const tallerQuery = useQuery({
    queryKey: ['public-taller'],
    queryFn: fetchTallerPublico,
  });

  const configPagoQuery = useQuery({
    queryKey: ['config-pago-publica'],
    queryFn: fetchConfiguracionPagoPublica,
  });

  const destacados = useMemo(() => {
    const raw = productosQuery.data ?? [];
    return raw.slice(0, 8).map(toProductCardModel);
  }, [productosQuery.data]);

  const tallerAddress = useMemo(
    () => splitTallerAddress(tallerQuery.data?.address),
    [tallerQuery.data?.address]
  );

  const openCatalogMode = (modo: ModoCatalogo) => {
    router.push({ pathname: '/(tabs)/catalogo', params: { modo } });
  };

  const openWhatsApp = () => {
    const rawNumber = configPagoQuery.data?.whatsappComprobante || '5493624941616';
    const digits = rawNumber.replace(/\D/g, '') || '5493624941616';
    const msg = encodeURIComponent('¡Hola MZ Sublimaciones! Quiero consultar por un pedido.');
    void Linking.openURL(`https://wa.me/${digits}?text=${msg}`);
  };

  return (
    <View style={[styles.screen, { backgroundColor: palette.bg }]}>
      <StatusBar style="light" />
      <ScrollView
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}
        refreshControl={
          <RefreshControl
            refreshing={productosQuery.isRefetching}
            onRefresh={() => {
              void productosQuery.refetch();
              void tallerQuery.refetch();
            }}
            tintColor={palette.primary}
          />
        }>
        {/* Full-Bleed Storefront Hero */}
        <View
          style={[
            styles.heroWrap,
            {
              height: 316 + insets.top,
              backgroundColor: palette.surface2,
            },
          ]}>
          <Image
            source={require('@/assets/mz/personalizar.jpg')}
            style={styles.heroImage}
            contentFit="cover"
          />

          <LinearGradient
            colors={['rgba(15, 23, 42, 0.34)', 'rgba(15, 23, 42, 0.20)', 'rgba(15, 23, 42, 0.90)']}
            locations={[0, 0.45, 1]}
            style={styles.heroGradient}>
            {/* Top floating utility bar */}
            <View style={[styles.heroTopRow, { paddingTop: insets.top + 8 }]}>
              <View style={styles.brandChip}>
                <Image
                  source={require('@/assets/mz/logo-mz.jpg')}
                  style={styles.brandLogo}
                  contentFit="cover"
                />
                <Text style={styles.brandChipText}>
                  {user ? `Hola, ${user.nombre}` : 'MZ Sublimaciones'}
                </Text>
              </View>

              <View style={styles.heroUtilityActions}>
                <Pressable
                  onPress={toggleTheme}
                  accessibilityLabel="Cambiar tema claro u oscuro"
                  style={({ pressed }) => [
                    styles.glassCircleBtn,
                    { opacity: pressed ? 0.8 : 1 },
                  ]}>
                  {resolvedScheme === 'dark' ? (
                    <Sun size={17} color="#FBBF24" />
                  ) : (
                    <Moon size={17} color="#FFFFFF" />
                  )}
                </Pressable>

                {!user ? (
                  <Pressable
                    onPress={() => router.push('/(auth)/login')}
                    style={({ pressed }) => [
                      styles.glassPillBtn,
                      { opacity: pressed ? 0.85 : 1 },
                    ]}>
                    <UserIcon size={14} color="#FFFFFF" />
                    <Text style={styles.glassPillText}>Ingresar</Text>
                  </Pressable>
                ) : null}
              </View>
            </View>

            {/* Bottom Hero Headline + Full-Width Primary CTA */}
            <View style={styles.heroBottom}>
              <Text style={styles.heroHeadline}>Crea tu prenda</Text>
              <Pressable
                onPress={() => openCatalogMode('PERSONALIZAR')}
                accessibilityRole="button"
                style={({ pressed }) => [
                  styles.heroPrimaryCta,
                  {
                    backgroundColor: palette.primary,
                    opacity: pressed ? 0.9 : 1,
                  },
                ]}>
                <PenTool size={20} color={palette.primaryContrast} strokeWidth={2} />
                <Text style={[styles.heroPrimaryCtaText, { color: palette.primaryContrast }]}>
                  Personalizar
                </Text>
                <ArrowRight size={20} color={palette.primaryContrast} strokeWidth={2} />
              </Pressable>
            </View>
          </LinearGradient>
        </View>

        {/* Main Storefront Content */}
        <View style={styles.main}>
          {/* 3-Item Storefront Collections */}
          <View style={styles.section}>
            <View style={styles.sectionHeader}>
              <Text style={[styles.sectionTitle, { color: palette.text }]}>Colecciones</Text>
              <Pressable onPress={() => openCatalogMode('PERSONALIZAR')} hitSlop={8}>
                <Text style={[styles.sectionLink, { color: palette.primary }]}>Ver todo</Text>
              </Pressable>
            </View>

            <View style={styles.collectionsTopRow}>
              {/* Básicos */}
              <Pressable
                onPress={() => openCatalogMode('BASICOS')}
                style={({ pressed }) => [
                  styles.collectionSquareCard,
                  {
                    borderColor: palette.border,
                    backgroundColor: palette.surface2,
                    opacity: pressed ? 0.92 : 1,
                  },
                ]}>
                <Image
                  source={require('@/assets/mz/basicos.jpg')}
                  style={styles.collectionImg}
                  contentFit="cover"
                />
                <View
                  style={[
                    styles.collectionOverlay,
                    {
                      backgroundColor: palette.primarySoft,
                      borderTopColor: palette.border,
                    },
                  ]}>
                  <Text
                    style={[styles.collectionTitle, { color: palette.onPrimarySoft }]}
                    numberOfLines={1}>
                    Básicos
                  </Text>
                  <Text
                    style={[styles.collectionSub, { color: palette.textMuted }]}
                    numberOfLines={1}>
                    Prendas textiles
                  </Text>
                </View>
              </Pressable>

              {/* Tazas y rígidos */}
              <Pressable
                onPress={() => openCatalogMode('TAZAS')}
                style={({ pressed }) => [
                  styles.collectionSquareCard,
                  {
                    borderColor: palette.border,
                    backgroundColor: palette.surface2,
                    opacity: pressed ? 0.92 : 1,
                  },
                ]}>
                <Image
                  source={require('@/assets/mz/basicos-tazas.jpg')}
                  style={styles.collectionImg}
                  contentFit="cover"
                />
                <View
                  style={[
                    styles.collectionOverlay,
                    {
                      backgroundColor: palette.primarySoft,
                      borderTopColor: palette.border,
                    },
                  ]}>
                  <Text
                    style={[styles.collectionTitle, { color: palette.onPrimarySoft }]}
                    numberOfLines={1}>
                    Tazas y rígidos
                  </Text>
                  <Text
                    style={[styles.collectionSub, { color: palette.textMuted }]}
                    numberOfLines={1}>
                    Accesorios y otros
                  </Text>
                </View>
              </Pressable>
            </View>

            {/* Full-Width Diseños descargables */}
            <Pressable
              onPress={() => openCatalogMode('DISENOS_LISTOS')}
              style={({ pressed }) => [
                styles.collectionWideCard,
                {
                  borderColor: palette.border,
                  backgroundColor: palette.surface2,
                  opacity: pressed ? 0.92 : 1,
                },
              ]}>
              <Image
                source={require('@/assets/mz/listos.jpg')}
                style={styles.collectionImg}
                contentFit="cover"
              />
              <View
                style={[
                  styles.collectionWideOverlay,
                  {
                    backgroundColor: palette.primarySoft,
                    borderTopColor: palette.border,
                  },
                ]}>
                <View style={styles.collectionWideCopy}>
                  <Text
                    style={[styles.collectionTitle, { color: palette.onPrimarySoft }]}
                    numberOfLines={1}>
                    Diseños descargables
                  </Text>
                  <Text
                    style={[styles.collectionSub, { color: palette.textMuted }]}
                    numberOfLines={1}>
                    Packs con diseños para imprimir
                  </Text>
                </View>
                <ArrowRight size={18} color={palette.onPrimarySoft} strokeWidth={2} />
              </View>
            </Pressable>
          </View>

          {/* Más vendidos Horizontal Carousel */}
          {destacados.length > 0 ? (
            <View style={styles.section}>
              <View style={styles.sectionHeader}>
                <Text style={[styles.sectionTitle, { color: palette.text }]}>Más vendidos</Text>
                <Pressable onPress={() => openCatalogMode('PERSONALIZAR')} hitSlop={8}>
                  <Text style={[styles.sectionLink, { color: palette.primary }]}>Explorar</Text>
                </Pressable>
              </View>

              <FlatList
                data={destacados}
                horizontal
                showsHorizontalScrollIndicator={false}
                keyExtractor={(item) => String(item.id)}
                style={styles.carouselEdgeBleed}
                contentContainerStyle={styles.carouselList}
                renderItem={({ item }) => (
                  <ProductCard
                    product={item}
                    compact
                    showSwatches
                    onPress={() =>
                      router.push({
                        pathname: '/producto/[id]',
                        params: {
                          id: String(item.id),
                          modo: item.personalizable
                            ? 'PERSONALIZAR'
                            : item.disenoListo || item.tipo === 'DIGITAL_PACK'
                              ? 'DISENOS_LISTOS'
                              : item.taza
                                ? 'TAZAS'
                                : 'BASICOS',
                        },
                      })
                    }
                  />
                )}
              />
            </View>
          ) : null}

          {/* Local Workshop Card */}
          <AppCard style={styles.tallerCard}>
            <View style={styles.tallerHead}>
              <View
                style={[
                  styles.tallerIconBox,
                  { backgroundColor: palette.primarySoft },
                ]}>
                <Store size={20} color={palette.onPrimarySoft} strokeWidth={1.75} />
              </View>
              <View style={styles.tallerCopy}>
                <Text style={[styles.tallerEyebrow, { color: palette.textMuted }]}>
                  Encontranos en
                </Text>
                <Text style={[styles.tallerStreet, { color: palette.text }]}>
                  {tallerAddress.street}
                </Text>
                <Text style={[styles.tallerCity, { color: palette.textMuted }]}>
                  {tallerAddress.city}
                </Text>
              </View>
            </View>

            <Text style={[styles.tallerDesc, { color: palette.textMuted }]}>
              Retirá tu pedido sin costo o escribinos para asesoramiento en telas y archivos.
            </Text>

            <View style={styles.tallerActions}>
              <AppButton
                label="Cómo llegar"
                variant="secondary"
                style={styles.flexBtn}
                icon={<MapPin size={16} color={palette.primary} strokeWidth={1.75} />}
                onPress={() => {
                  const url =
                    tallerQuery.data?.googleMapsUrl ??
                    'https://www.google.com/maps/search/?api=1&query=Pje.+Velez+Sarsfield+1352,+Resistencia,+Chaco';
                  void Linking.openURL(url);
                }}
              />
              <AppButton
                label="WhatsApp"
                variant="success"
                style={styles.flexBtn}
                icon={<MessageCircle size={17} color={palette.onSuccess} strokeWidth={2} />}
                onPress={openWhatsApp}
              />
            </View>
          </AppCard>
        </View>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1 },
  scrollContent: {
    paddingBottom: 28,
  },
  heroWrap: {
    width: '100%',
    position: 'relative',
    overflow: 'hidden',
  },
  heroImage: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
  },
  heroGradient: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    justifyContent: 'space-between',
    paddingHorizontal: SpacingScale.lg,
    paddingBottom: SpacingScale.lg,
  },
  heroTopRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
  },
  brandChip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: 'rgba(15, 23, 42, 0.52)',
    paddingLeft: 5,
    paddingRight: 12,
    paddingVertical: 5,
    borderRadius: Radii.pill,
  },
  brandLogo: {
    width: 24,
    height: 24,
    borderRadius: 12,
  },
  brandChipText: {
    ...Typography.labelMd,
    color: '#FFFFFF',
  },
  heroUtilityActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  glassCircleBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: 'rgba(15, 23, 42, 0.52)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  glassPillBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    height: 36,
    paddingHorizontal: 12,
    borderRadius: Radii.pill,
    backgroundColor: 'rgba(15, 23, 42, 0.52)',
  },
  glassPillText: {
    ...Typography.labelMd,
    color: '#FFFFFF',
  },
  heroBottom: {
    gap: SpacingScale.md,
  },
  heroHeadline: {
    ...Typography.displayMobile,
    color: '#FFFFFF',
  },
  heroPrimaryCta: {
    width: '100%',
    minHeight: 58,
    borderRadius: Radii.sm,
    paddingHorizontal: SpacingScale.xl,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: SpacingScale.sm,
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 6 },
    shadowOpacity: 0.22,
    shadowRadius: 12,
    elevation: 4,
  },
  heroPrimaryCtaText: {
    ...Typography.headlineMd,
  },
  main: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.lg,
    gap: SpacingScale.xl,
  },
  section: {
    gap: SpacingScale.md,
  },
  sectionHeader: {
    flexDirection: 'row',
    alignItems: 'baseline',
    justifyContent: 'space-between',
  },
  sectionTitle: {
    ...Typography.headlineMd,
  },
  sectionLink: {
    ...Typography.labelMd,
  },
  collectionsTopRow: {
    flexDirection: 'row',
    gap: SpacingScale.md,
  },
  collectionSquareCard: {
    flex: 1,
    aspectRatio: 1,
    borderRadius: Radii.sm,
    borderWidth: 1,
    overflow: 'hidden',
    position: 'relative',
  },
  collectionWideCard: {
    width: '100%',
    height: 148,
    borderRadius: Radii.sm,
    borderWidth: 1,
    overflow: 'hidden',
    position: 'relative',
  },
  collectionImg: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
  },
  collectionOverlay: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    borderTopWidth: 1,
    paddingHorizontal: SpacingScale.md,
    paddingVertical: SpacingScale.sm,
    gap: 1,
  },
  collectionWideOverlay: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    borderTopWidth: 1,
    paddingHorizontal: SpacingScale.md,
    paddingVertical: SpacingScale.sm,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
  },
  collectionWideCopy: {
    flex: 1,
    gap: 1,
  },
  collectionTitle: {
    ...Typography.headlineSm,
  },
  collectionSub: {
    ...Typography.bodySm,
  },
  carouselEdgeBleed: {
    marginHorizontal: -SpacingScale.lg,
  },
  carouselList: {
    paddingHorizontal: SpacingScale.lg,
    gap: SpacingScale.md,
    paddingBottom: 2,
  },
  tallerCard: {
    gap: SpacingScale.md,
  },
  tallerHead: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: SpacingScale.md,
  },
  tallerIconBox: {
    width: 40,
    height: 40,
    borderRadius: Radii.md,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tallerCopy: {
    flex: 1,
    gap: 2,
  },
  tallerEyebrow: {
    ...Typography.labelLg,
  },
  tallerStreet: {
    ...Typography.headlineSm,
  },
  tallerCity: {
    ...Typography.bodySm,
  },
  tallerDesc: {
    ...Typography.bodyMd,
  },
  tallerActions: {
    flexDirection: 'row',
    gap: SpacingScale.sm,
  },
  flexBtn: {
    flex: 1,
  },
});
