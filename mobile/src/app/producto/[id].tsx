import { useQuery } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { useLocalSearchParams, useRouter } from 'expo-router';
import {
  ArrowLeft,
  ChevronDown,
  Coffee,
  FileArchive,
  Minus,
  PenTool,
  Plus,
  Shirt,
  ShoppingBag,
} from 'lucide-react-native';
import { useEffect, useMemo, useRef, useState, type ComponentRef } from 'react';
import {
  Alert,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
} from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';

import { resolveAssetUrl } from '@/api/client';
import {
  fetchInsumosDisponibles,
  fetchProductosPublicos,
  fetchTarifasPublicas,
} from '@/api/endpoints';
import type { ModoCatalogo, TecnicaEstampado } from '@/api/types';
import { AppBadge, AppButton, AppCard, ErrorBanner, LoadingState } from '@/components/ui';
import {
  CATALOG_MODES_META,
  formatArsMoney,
  resolverColoresDisponibles,
  resolverComportamientoDetalle,
  resolverTallesProducto,
  toProductCardModel,
} from '@/features/catalogo/catalogLogic';
import { createCartItemId, useCartStore } from '@/stores/cartStore';
import { useEditorDraftStore } from '@/stores/editorDraftStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Radii, resolveColorSwatchHex, SpacingScale, Typography } from '@/theme/tokens';

function parseModo(raw?: string | string[]): ModoCatalogo {
  const val = Array.isArray(raw) ? raw[0] : raw;
  if (val === 'PERSONALIZAR' || val === 'BASICOS' || val === 'TAZAS' || val === 'DISENOS_LISTOS') {
    return val;
  }
  return 'PERSONALIZAR';
}

export default function ProductoDetalleScreen() {
  const params = useLocalSearchParams<{ id?: string; modo?: string }>();
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const { width: screenWidth } = useWindowDimensions();
  const { palette, resolvedScheme } = useAppTheme();
  const addItem = useCartStore((s) => s.addItem);
  const setDraft = useEditorDraftStore((s) => s.setDraft);

  const productId = Number(Array.isArray(params.id) ? params.id[0] : params.id);
  const modo = parseModo(params.modo);

  const productosQuery = useQuery({
    queryKey: ['productos-publicos'],
    queryFn: () => fetchProductosPublicos(),
  });

  const tarifasQuery = useQuery({
    queryKey: ['tarifas-publicas'],
    queryFn: () => fetchTarifasPublicas(),
  });

  const insumosQuery = useQuery({
    queryKey: ['insumos-disponibles'],
    queryFn: () => fetchInsumosDisponibles(),
  });

  const product = useMemo(() => {
    const found = (productosQuery.data ?? []).find((p) => Number(p.id) === productId);
    return found ? toProductCardModel(found) : null;
  }, [productosQuery.data, productId]);

  const comportamiento = useMemo(
    () => (product ? resolverComportamientoDetalle(product, modo) : null),
    [product, modo]
  );

  const [tecnica, setTecnica] = useState<TecnicaEstampado>('SUBLIMACION');
  const [selectedColor, setSelectedColor] = useState<string | null>(null);
  const [selectedTalle, setSelectedTalle] = useState<string | null>(null);
  const [cantidad, setCantidad] = useState<number>(1);
  const [descExpanded, setDescExpanded] = useState<boolean>(false);
  const [activeSlide, setActiveSlide] = useState<number>(0);
  const galleryRef = useRef<ComponentRef<typeof ScrollView> | null>(null);

  useEffect(() => {
    if (comportamiento) {
      setTecnica(comportamiento.tecnicaInicial);
    }
  }, [comportamiento?.tecnicaInicial]);

  const colores = useMemo(() => {
    if (!product || !comportamiento?.mostrarVariantes) return [];
    return resolverColoresDisponibles(product, tecnica, insumosQuery.data ?? []);
  }, [product, comportamiento?.mostrarVariantes, tecnica, insumosQuery.data]);

  const talles = useMemo(() => (product ? resolverTallesProducto(product) : []), [product]);

  useEffect(() => {
    if (colores.length > 0 && (!selectedColor || !colores.includes(selectedColor))) {
      setSelectedColor(colores[0]);
    }
    if (colores.length === 0) {
      setSelectedColor(null);
    }
  }, [colores, selectedColor]);

  useEffect(() => {
    if (talles.length > 0 && (!selectedTalle || !talles.includes(selectedTalle))) {
      setSelectedTalle(talles[0]);
    }
    if (talles.length === 0) {
      setSelectedTalle(null);
    }
  }, [talles, selectedTalle]);

  const matchedInsumo = useMemo(() => {
    if (!product || !comportamiento?.mostrarVariantes) return null;
    const list = insumosQuery.data ?? [];
    const esTaza = product.taza || product.categoriaComercial === 'TAZA';
    const expectedCategory = esTaza
      ? 'TAZA'
      : tecnica === 'DTF'
        ? 'TEXTIL_DTF'
        : 'TEXTIL_SUBLIMACION';
    return (
      list.find(
        (v) =>
          (tecnica === 'NONE' || v.categoria === expectedCategory) &&
          (!selectedColor || v.color === selectedColor) &&
          (!selectedTalle || !v.talle || v.talle === selectedTalle)
      ) ?? null
    );
  }, [product, comportamiento?.mostrarVariantes, insumosQuery.data, tecnica, selectedColor, selectedTalle]);

  const tarifaReferencia = useMemo(() => {
    if (!comportamiento?.mostrarTecnica) return null;
    return (tarifasQuery.data ?? []).find((t) => t.tecnica === tecnica) ?? null;
  }, [comportamiento?.mostrarTecnica, tarifasQuery.data, tecnica]);

  const colorPhotoPath =
    product && selectedColor && product.fotosPorColor[selectedColor]
      ? product.fotosPorColor[selectedColor]
      : product?.photo ?? null;

  const galleryUris = useMemo(() => {
    if (!product) return [];
    const rawPaths: string[] = [];
    if (colorPhotoPath) rawPaths.push(colorPhotoPath);
    if (product.photo && !rawPaths.includes(product.photo)) rawPaths.push(product.photo);
    for (const p of Object.values(product.fotosPorColor ?? {})) {
      if (p && !rawPaths.includes(p)) rawPaths.push(p);
    }
    return rawPaths
      .map((p) => resolveAssetUrl(p))
      .filter((u): u is string => Boolean(u));
  }, [product, colorPhotoPath]);

  useEffect(() => {
    setActiveSlide(0);
    galleryRef.current?.scrollTo({ x: 0, animated: false });
  }, [selectedColor, productId]);

  if (productosQuery.isPending) {
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
        <LoadingState label="Cargando producto..." />
      </SafeAreaView>
    );
  }

  if (!product || !comportamiento) {
    return (
      <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]}>
        <View style={styles.notFoundWrap}>
          <ErrorBanner message="No encontramos este producto en el catálogo." />
          <AppButton label="Volver al catálogo" onPress={() => router.back()} />
        </View>
      </SafeAreaView>
    );
  }

  const bajoProduccion = matchedInsumo
    ? matchedInsumo.disponibleBajoProduccion
    : product.disponibleBajoProduccion;

  const FallbackIcon =
    product.icon === 'shirt' ? Shirt : product.icon === 'mug' ? Coffee : FileArchive;

  const estampaDesde = comportamiento.mostrarTecnica ? (tarifaReferencia?.precioTramo1 ?? 0) : 0;
  const unitEstimated = product.price + estampaDesde;
  const totalEstimated = unitEstimated * cantidad;
  const showWholesaleBanner =
    product.tipo !== 'DIGITAL_PACK' &&
    Boolean(
      product.precioMayorista &&
        product.precioMayorista > 0 &&
        product.precioMayorista < product.price &&
        product.cantidadMinimaMayorista != null &&
        product.cantidadMinimaMayorista >= 1
    );

  const handleGalleryMomentumEnd = (e: NativeSyntheticEvent<NativeScrollEvent>) => {
    const idx = Math.round(e.nativeEvent.contentOffset.x / Math.max(1, screenWidth));
    setActiveSlide(idx);
  };

  const handlePrimaryAction = () => {
    if (comportamiento.irAEditor) {
      setDraft({
        cartItemId: createCartItemId(),
        isEditingCartItem: false,
        productId: product.id,
        nombre: product.name,
        precioBase: product.price,
        precio: product.price + (tarifaReferencia?.precioTramo1 ?? 0),
        precioMayorista: product.precioMayorista,
        cantidadMinimaMayorista: product.cantidadMinimaMayorista,
        cantidad,
        tipo: comportamiento.tipoCarrito,
        categoriaComercial: product.categoriaComercial,
        tecnica: comportamiento.mostrarTecnica ? tecnica : 'NONE',
        tarifaEstampadoId: tarifaReferencia?.id ?? null,
        nombreEstampa: tarifaReferencia?.nombreEstampa ?? null,
        medidaCm: tarifaReferencia?.medidaCm ?? null,
        insumoBaseId: matchedInsumo?.id ?? product.insumoBaseId,
        color: comportamiento.mostrarVariantes ? selectedColor : null,
        talle: comportamiento.mostrarVariantes && talles.length > 0 ? selectedTalle : null,
        foto: colorPhotoPath,
        remera: product.remera,
        taza: product.taza,
        disponibleBajoProduccion: bajoProduccion,
        notas: '',
        archivosExistentes: [],
      });
      router.push('/editor');
      return;
    }

    addItem({
      cartItemId: createCartItemId(),
      productId: product.id,
      nombre: product.name,
      precio: product.price,
      precioMayorista: product.precioMayorista,
      cantidadMinimaMayorista: product.cantidadMinimaMayorista,
      cantidad,
      tipo: comportamiento.tipoCarrito,
      categoriaComercial: product.categoriaComercial,
      tecnica: comportamiento.mostrarTecnica ? tecnica : 'NONE',
      tarifaEstampadoId: null,
      insumoBaseId: matchedInsumo?.id ?? product.insumoBaseId,
      color: comportamiento.mostrarVariantes ? selectedColor : null,
      talle: comportamiento.mostrarVariantes && talles.length > 0 ? selectedTalle : null,
      foto: colorPhotoPath,
      personalizable: false,
      sinEstampa: comportamiento.sinEstampa,
      disponibleBajoProduccion: bajoProduccion,
      notas: '',
      archivos: [],
    });

    Alert.alert('¡Agregado al carrito!', `${cantidad} × ${product.name}`, [
      { text: 'Seguir viendo', style: 'cancel' },
      { text: 'Ir al carrito', onPress: () => router.push('/(tabs)/carrito') },
    ]);
  };

  const heroHeight = Math.round(screenWidth * 0.78);
  const floatingBg =
    resolvedScheme === 'dark' ? 'rgba(17, 19, 24, 0.88)' : 'rgba(255, 255, 255, 0.90)';

  return (
    <View style={[styles.safe, { backgroundColor: palette.bg }]}>
      <ScrollView
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}>
        {/* Edge-to-Edge Hero Photo Gallery + Floating Translucent Back Button */}
        <View
          style={[
            styles.heroWrap,
            { height: heroHeight + insets.top, backgroundColor: palette.surface2 },
          ]}>
          {galleryUris.length > 1 ? (
            <ScrollView
              ref={galleryRef}
              horizontal
              pagingEnabled
              showsHorizontalScrollIndicator={false}
              onMomentumScrollEnd={handleGalleryMomentumEnd}
              style={StyleSheet.absoluteFill}>
              {galleryUris.map((uri, idx) => (
                <Image
                  key={`${uri}-${idx}`}
                  source={{ uri }}
                  style={{ width: screenWidth, height: heroHeight + insets.top }}
                  contentFit="cover"
                  transition={180}
                />
              ))}
            </ScrollView>
          ) : galleryUris.length === 1 ? (
            <Image
              source={{ uri: galleryUris[0] }}
              style={styles.heroImg}
              contentFit="cover"
              transition={180}
            />
          ) : (
            <View style={styles.heroFallback}>
              <FallbackIcon size={56} color={palette.textMuted} strokeWidth={1.5} />
            </View>
          )}

          {/* Floating Back Button */}
          <Pressable
            onPress={() => router.back()}
            accessibilityLabel="Volver al catálogo"
            style={({ pressed }) => [
              styles.floatingBackBtn,
              {
                top: insets.top + 12,
                backgroundColor: floatingBg,
                borderColor: palette.border,
                opacity: pressed ? 0.8 : 1,
              },
            ]}>
            <ArrowLeft size={20} color={palette.text} strokeWidth={1.75} />
          </Pressable>

          {/* Gallery Pagination Dots */}
          {galleryUris.length > 1 ? (
            <View style={[styles.dotsPill, { backgroundColor: floatingBg }]}>
              {galleryUris.map((_, idx) => {
                const isCurrent = idx === activeSlide;
                return (
                  <View
                    key={idx}
                    style={[
                      isCurrent ? styles.dotActive : styles.dotInactive,
                      {
                        backgroundColor: isCurrent
                          ? palette.primary
                          : `${palette.textMuted}66`,
                      },
                    ]}
                  />
                );
              })}
            </View>
          ) : null}
        </View>

        {/* Main Details Content */}
        <View style={styles.body}>
          {/* Badges, Title & Collapsible Description */}
          <View style={styles.titleBlock}>
            <View style={styles.badgesRow}>
              <AppBadge
                label={
                  comportamiento.irAEditor
                    ? CATALOG_MODES_META[modo].titulo
                    : product.etiqueta
                }
                tone="primary"
              />
              {bajoProduccion ? (
                <AppBadge label="Disponible bajo producción" tone="warning" />
              ) : null}
            </View>

            <Text style={[styles.productTitle, { color: palette.text }]}>{product.name}</Text>

            <Pressable
              onPress={() => setDescExpanded((v) => !v)}
              accessibilityRole="button"
              style={[styles.descAccordion, { borderBottomColor: palette.border }]}>
              <View style={styles.descAccordionHeader}>
                <Text style={[styles.descAccordionTitle, { color: palette.text }]}>
                  Ver descripción
                </Text>
                <ChevronDown
                  size={18}
                  color={palette.textMuted}
                  strokeWidth={1.75}
                  style={descExpanded ? styles.chevronRotated : undefined}
                />
              </View>
              {descExpanded ? (
                <Text style={[styles.productDesc, { color: palette.textMuted }]}>
                  {product.desc}
                </Text>
              ) : null}
            </Pressable>
          </View>

          {/* Invoice-Style Price Breakdown Card */}
          <AppCard style={styles.priceCard}>
            <View style={[styles.priceHeaderRow, { borderBottomColor: palette.border }]}>
              <Text style={[styles.priceEyebrow, { color: palette.textMuted }]}>
                DETALLE DE PRECIO
              </Text>
              <Text style={[styles.priceQtyTag, { color: palette.textMuted }]}>
                {cantidad} {cantidad === 1 ? 'unidad' : 'unidades'}
              </Text>
            </View>

            <View style={styles.priceRows}>
              <View style={styles.priceRow}>
                <Text style={[styles.priceRowLabel, { color: palette.textMuted }]}>
                  {product.tipo === 'DIGITAL_PACK'
                    ? 'Pack digital (descarga inmediata)'
                    : comportamiento.mostrarTecnica
                      ? 'Prenda base'
                      : 'Precio unitario'}
                </Text>
                <Text style={[styles.priceRowVal, { color: palette.text }]}>
                  {formatArsMoney(product.price)}
                </Text>
              </View>

              {comportamiento.mostrarTecnica && tarifaReferencia ? (
                <View style={styles.priceRow}>
                  <Text style={[styles.priceRowLabel, { color: palette.textMuted }]}>
                    Adicional de estampa (desde)
                  </Text>
                  <Text style={[styles.priceRowVal, { color: palette.text }]}>
                    {formatArsMoney(tarifaReferencia.precioTramo1)}
                  </Text>
                </View>
              ) : null}
            </View>

            <View style={[styles.priceTotalRow, { borderTopColor: palette.border }]}>
              <Text style={[styles.priceTotalLabel, { color: palette.text }]}>
                Total estimado
              </Text>
              <Text style={[styles.priceTotalVal, { color: palette.text }]}>
                {formatArsMoney(totalEstimated)}
              </Text>
            </View>

            {showWholesaleBanner ? (
              <View
                style={[styles.wholesaleBanner, { backgroundColor: palette.successSoft }]}>
                <Text
                  style={[styles.wholesaleBannerCopy, { color: palette.onSuccessSoft }]}>
                  Descuento mayorista llevando {product.cantidadMinimaMayorista} o más{' '}
                  {product.taza ? 'unidades' : 'prendas'} de este producto
                </Text>
                <Text
                  style={[styles.wholesaleBannerPrice, { color: palette.onSuccessSoft }]}>
                  {formatArsMoney(product.precioMayorista)} c/u
                </Text>
              </View>
            ) : null}
          </AppCard>

          {/* Técnica Selector */}
          {comportamiento.mostrarTecnica ? (
            <View style={styles.optionBlock}>
              <Text style={[styles.optionLabel, { color: palette.text }]}>Elegí la técnica</Text>
              <View style={styles.techniqueGrid}>
                {(['SUBLIMACION', 'DTF'] as TecnicaEstampado[]).map((tec) => {
                  const active = tecnica === tec;
                  return (
                    <Pressable
                      key={tec}
                      accessibilityRole="tab"
                      accessibilityState={{ selected: active }}
                      onPress={() => setTecnica(tec)}
                      style={[
                        styles.techniquePill,
                        {
                          backgroundColor: active ? palette.primarySoft : palette.surface,
                          borderColor: active ? palette.primary : palette.border,
                          borderWidth: active ? 1.5 : 1,
                        },
                      ]}>
                      <Text
                        style={[
                          styles.techniquePillText,
                          { color: active ? palette.onPrimarySoft : palette.textMuted },
                        ]}>
                        {tec === 'SUBLIMACION' ? 'Sublimación' : 'DTF'}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
              <Text style={[styles.optionHint, { color: palette.textMuted }]}>
                {tecnica === 'DTF'
                  ? 'DTF: ideal para algodón y colores oscuros o claros, con acabado vibrante.'
                  : 'Sublimación: ideal para telas claras y poliéster, con tacto cero.'}
              </Text>
            </View>
          ) : null}

          {/* Color / Modelo Selector with Circular Swatches */}
          {comportamiento.mostrarVariantes && colores.length > 0 ? (
            <View style={styles.optionBlock}>
              <Text style={[styles.optionLabel, { color: palette.text }]}>
                {product.taza ? 'Color / Modelo' : 'Color'}
                {selectedColor ? `: ${selectedColor}` : ''}
              </Text>
              <View style={styles.chipRow}>
                {colores.map((c) => {
                  const active = selectedColor === c;
                  const swatchHex = resolveColorSwatchHex(c);
                  return (
                    <Pressable
                      key={c}
                      accessibilityState={{ selected: active }}
                      onPress={() => setSelectedColor(c)}
                      style={[
                        styles.colorPill,
                        {
                          backgroundColor: palette.surface,
                          borderColor: active ? palette.primary : palette.border,
                          borderWidth: active ? 2 : 1,
                        },
                      ]}>
                      <View
                        style={[
                          styles.colorSwatch,
                          {
                            backgroundColor: swatchHex,
                            borderColor: palette.border,
                          },
                        ]}
                      />
                      <Text
                        style={[
                          styles.colorPillText,
                          { color: active ? palette.text : palette.textMuted },
                        ]}>
                        {c}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>
          ) : null}

          {/* Talles Pill Grid */}
          {comportamiento.mostrarVariantes && talles.length > 0 ? (
            <View style={styles.optionBlock}>
              <Text style={[styles.optionLabel, { color: palette.text }]}>Talle</Text>
              <View style={styles.tallesGrid}>
                {talles.map((t) => {
                  const active = selectedTalle === t;
                  return (
                    <Pressable
                      key={t}
                      accessibilityState={{ selected: active }}
                      onPress={() => setSelectedTalle(t)}
                      style={[
                        styles.tallePill,
                        {
                          backgroundColor: active ? palette.primarySoft : palette.surface,
                          borderColor: active ? palette.primary : palette.border,
                          borderWidth: active ? 2 : 1,
                        },
                      ]}>
                      <Text
                        style={[
                          styles.tallePillText,
                          { color: active ? palette.onPrimarySoft : palette.textMuted },
                        ]}>
                        {t}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>
          ) : null}

          {/* Cantidad Inline Row */}
          {product.tipo !== 'DIGITAL_PACK' ? (
            <View style={styles.qtyRow}>
              <Text style={[styles.optionLabel, { color: palette.text }]}>Cantidad</Text>
              <View
                style={[
                  styles.stepper,
                  { backgroundColor: palette.surface, borderColor: palette.border },
                ]}>
                <Pressable
                  onPress={() => setCantidad((q) => Math.max(1, q - 1))}
                  accessibilityLabel="Restar unidad"
                  style={styles.stepBtn}>
                  <Minus size={16} color={palette.text} strokeWidth={2} />
                </Pressable>
                <Text style={[styles.qtyText, { color: palette.text }]}>{cantidad}</Text>
                <Pressable
                  onPress={() => setCantidad((q) => q + 1)}
                  accessibilityLabel="Sumar unidad"
                  style={styles.stepBtn}>
                  <Plus size={16} color={palette.text} strokeWidth={2} />
                </Pressable>
              </View>
            </View>
          ) : null}
        </View>
      </ScrollView>

      {/* Sticky Bottom Primary CTA */}
      <View
        style={[
          styles.footerBar,
          {
            backgroundColor: palette.surface,
            borderTopColor: palette.border,
            paddingBottom: Math.max(SpacingScale.lg, insets.bottom),
          },
        ]}>
        <AppButton
          label={comportamiento.textoBoton}
          variant="primary"
          icon={
            comportamiento.irAEditor ? (
              <PenTool size={17} color={palette.primaryContrast} strokeWidth={2} />
            ) : (
              <ShoppingBag size={17} color={palette.primaryContrast} strokeWidth={2} />
            )
          }
          onPress={handlePrimaryAction}
        />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  scrollContent: {
    paddingBottom: SpacingScale.xl,
  },
  heroWrap: {
    width: '100%',
    position: 'relative',
    overflow: 'hidden',
  },
  heroImg: {
    width: '100%',
    height: '100%',
  },
  heroFallback: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  floatingBackBtn: {
    position: 'absolute',
    left: SpacingScale.lg,
    width: 46,
    height: 46,
    borderRadius: 23,
    borderWidth: 1,
    alignItems: 'center',
    justifyContent: 'center',
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.1,
    shadowRadius: 6,
    elevation: 3,
  },
  dotsPill: {
    position: 'absolute',
    bottom: SpacingScale.md,
    alignSelf: 'center',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: Radii.pill,
  },
  dotActive: {
    width: 8,
    height: 8,
    borderRadius: 4,
  },
  dotInactive: {
    width: 6,
    height: 6,
    borderRadius: 3,
  },
  body: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.lg,
    gap: SpacingScale.lg,
  },
  titleBlock: {
    gap: SpacingScale.sm,
  },
  badgesRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SpacingScale.sm,
  },
  productTitle: {
    ...Typography.headlineLg,
  },
  descAccordion: {
    borderBottomWidth: 1,
    paddingVertical: 6,
    gap: SpacingScale.sm,
  },
  descAccordionHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  descAccordionTitle: {
    ...Typography.labelLg,
  },
  chevronRotated: {
    transform: [{ rotate: '180deg' }],
  },
  productDesc: {
    ...Typography.bodyMd,
    paddingBottom: 4,
  },
  priceCard: {
    gap: SpacingScale.sm,
  },
  priceHeaderRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderBottomWidth: 1,
    borderStyle: 'dashed',
    paddingBottom: SpacingScale.sm,
  },
  priceEyebrow: {
    ...Typography.labelSm,
    letterSpacing: 0.7,
  },
  priceQtyTag: {
    ...Typography.labelSm,
    ...Typography.tabular,
  },
  priceRows: {
    gap: 6,
    paddingVertical: 4,
  },
  priceRow: {
    flexDirection: 'row',
    alignItems: 'baseline',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
  },
  priceRowLabel: {
    ...Typography.bodySm,
  },
  priceRowVal: {
    ...Typography.bodyMd,
    ...Typography.tabular,
  },
  priceTotalRow: {
    flexDirection: 'row',
    alignItems: 'baseline',
    justifyContent: 'space-between',
    borderTopWidth: 1,
    borderStyle: 'dashed',
    paddingTop: SpacingScale.sm,
  },
  priceTotalLabel: {
    ...Typography.titleMd,
  },
  priceTotalVal: {
    ...Typography.headlineSm,
    ...Typography.tabular,
  },
  wholesaleBanner: {
    marginTop: 4,
    paddingHorizontal: SpacingScale.md,
    paddingVertical: 10,
    borderRadius: Radii.md,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
  },
  wholesaleBannerCopy: {
    flex: 1,
    ...Typography.labelMd,
  },
  wholesaleBannerPrice: {
    ...Typography.labelMd,
    ...Typography.tabular,
  },
  optionBlock: {
    gap: SpacingScale.sm,
  },
  optionLabel: {
    ...Typography.titleMd,
  },
  optionHint: {
    ...Typography.bodySm,
  },
  techniqueGrid: {
    flexDirection: 'row',
    gap: SpacingScale.sm,
  },
  techniquePill: {
    flex: 1,
    minHeight: 48,
    borderRadius: Radii.pill,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: SpacingScale.md,
  },
  techniquePillText: {
    ...Typography.labelLg,
  },
  chipRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SpacingScale.sm,
  },
  colorPill: {
    minHeight: 44,
    paddingHorizontal: SpacingScale.md,
    borderRadius: Radii.pill,
    flexDirection: 'row',
    alignItems: 'center',
    gap: SpacingScale.sm,
  },
  colorSwatch: {
    width: 16,
    height: 16,
    borderRadius: 8,
    borderWidth: 1,
  },
  colorPillText: {
    ...Typography.labelMd,
  },
  tallesGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SpacingScale.sm,
  },
  tallePill: {
    minWidth: '22%',
    flexGrow: 1,
    minHeight: 46,
    paddingHorizontal: SpacingScale.md,
    borderRadius: Radii.pill,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tallePillText: {
    ...Typography.labelLg,
  },
  qtyRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingTop: SpacingScale.xs,
  },
  stepper: {
    flexDirection: 'row',
    alignItems: 'center',
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  stepBtn: {
    width: 44,
    height: 44,
    alignItems: 'center',
    justifyContent: 'center',
  },
  qtyText: {
    minWidth: 36,
    textAlign: 'center',
    ...Typography.titleLg,
    ...Typography.tabular,
  },
  footerBar: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.md,
    borderTopWidth: 1,
  },
  notFoundWrap: {
    padding: SpacingScale.lg,
    gap: SpacingScale.md,
  },
});
