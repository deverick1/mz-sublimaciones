import { useQuery } from '@tanstack/react-query';
import { Image } from 'expo-image';
import { useRouter } from 'expo-router';
import { ArrowRight, Minus, Plus, ShoppingBag, Trash2 } from 'lucide-react-native';
import { useMemo } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { resolveAssetUrl } from '@/api/client';
import { cotizarCarritoApi } from '@/api/endpoints';
import { AppBadge, AppButton, EmptyState } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import { buildCotizacionRequest } from '@/features/checkout/checkoutPayload';
import { useCartStore } from '@/stores/cartStore';
import { useEditorDraftStore } from '@/stores/editorDraftStore';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Radii, SpacingScale, Typography } from '@/theme/tokens';

function formatTecnicaLabel(tecnica: string): string {
  if (tecnica === 'SUBLIMACION') return 'SUBLIMACIÓN';
  return tecnica;
}

export default function CarritoScreen() {
  const router = useRouter();
  const { palette } = useAppTheme();
  const items = useCartStore((s) => s.items);
  const updateQuantity = useCartStore((s) => s.updateQuantity);
  const removeItem = useCartStore((s) => s.removeItem);
  const setDraft = useEditorDraftStore((s) => s.setDraft);

  const cotizacionReq = useMemo(() => buildCotizacionRequest(items), [items]);
  const quoteKey = useMemo(() => JSON.stringify(cotizacionReq), [cotizacionReq]);

  const quoteQuery = useQuery({
    queryKey: ['carrito-cotizacion', quoteKey],
    queryFn: () => cotizarCarritoApi(cotizacionReq!),
    enabled: Boolean(cotizacionReq),
    placeholderData: (prev) => prev,
  });

  const serverQuote =
    quoteQuery.data && quoteQuery.data.items.length === items.length ? quoteQuery.data : null;

  const fallbackSubtotal = items.reduce((sum, item) => sum + item.precio * item.cantidad, 0);
  const totalFinal = serverQuote ? Number(serverQuote.total) : fallbackSubtotal;
  const ahorroTotal = serverQuote ? Number(serverQuote.ahorroTotalSublimacion || 0) : 0;
  const sena50 = serverQuote
    ? Number(serverQuote.montoSena50)
    : Math.round(totalFinal * 50) / 100;
  const totalUnits = serverQuote
    ? serverQuote.cantidadTotalUnidades
    : items.reduce((sum, item) => sum + item.cantidad, 0);
  const hasPhysicalItems = items.some((i) => i.tipo !== 'DIGITAL_PACK');

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top']}>
      {/* Sticky Top Header */}
      <View
        style={[
          styles.header,
          { backgroundColor: palette.bg, borderBottomColor: palette.border },
        ]}>
        <Text style={[styles.title, { color: palette.text }]} numberOfLines={1}>
          {items.length > 0
            ? `Tu carrito · ${totalUnits} ${totalUnits === 1 ? 'unidad' : 'unidades'}`
            : 'Tu carrito'}
        </Text>

        {quoteQuery.isFetching ? (
          <ActivityIndicator size="small" color={palette.primary} />
        ) : ahorroTotal > 0 ? (
          <AppBadge label="Mayorista" tone="success" />
        ) : null}
      </View>

      {/* Cart Items List */}
      <FlatList
        data={items}
        keyExtractor={(item) => item.cartItemId}
        contentContainerStyle={styles.listContent}
        showsVerticalScrollIndicator={false}
        ListEmptyComponent={
          <EmptyState
            icon={<ShoppingBag size={28} color={palette.textMuted} />}
            title="Tu carrito está vacío"
            description="Explorá el catálogo de básicos, tazas, packs digitales o prendas personalizables."
            actionLabel="Ir al catálogo"
            onAction={() => router.push('/(tabs)/catalogo')}
          />
        }
        renderItem={({ item, index }) => {
          const quotedLine = serverQuote?.items[index] ?? null;
          const unitPrice = quotedLine ? Number(quotedLine.precioUnitarioAplicado) : item.precio;
          const listPrice = quotedLine ? Number(quotedLine.precioListaUnitario) : unitPrice;
          const ahorroLinea = quotedLine ? Number(quotedLine.ahorroLinea || 0) : 0;
          const lineSubtotal = quotedLine
            ? Number(quotedLine.subtotal)
            : unitPrice * item.cantidad;

          const previewFromDesign = item.archivos.find((a) => a.localPreviewUri)?.localPreviewUri;
          const thumbUri = previewFromDesign ?? resolveAssetUrl(item.foto);
          const estampaInfo = quotedLine?.nombreEstampa || item.nombreEstampa;
          const subtitle = [
            item.sinEstampa ? 'Sin estampa' : null,
            item.tecnica !== 'NONE' ? formatTecnicaLabel(item.tecnica) : null,
            estampaInfo,
            item.medidaCm && (!estampaInfo || !estampaInfo.includes(item.medidaCm))
              ? `${item.medidaCm} cm`
              : null,
            item.color,
            item.talle ? `Talle ${item.talle}` : null,
          ]
            .filter(Boolean)
            .join(' · ');

          const handleEditDesign = () => {
            setDraft({
              cartItemId: item.cartItemId,
              isEditingCartItem: true,
              productId: item.productId,
              nombre: item.nombre,
              precioBase: item.precioBase ?? item.precio,
              precio: item.precio,
              precioMayorista: item.precioMayorista,
              cantidadMinimaMayorista: item.cantidadMinimaMayorista,
              cantidad: item.cantidad,
              tipo: item.tipo,
              categoriaComercial: item.categoriaComercial,
              tecnica: item.tecnica,
              tarifaEstampadoId: item.tarifaEstampadoId,
              nombreEstampa: item.nombreEstampa,
              medidaCm: item.medidaCm,
              insumoBaseId: item.insumoBaseId,
              color: item.color,
              talle: item.talle,
              foto: item.foto,
              remera: item.categoriaComercial === 'TEXTIL',
              taza: item.categoriaComercial === 'TAZA',
              disponibleBajoProduccion: item.disponibleBajoProduccion,
              notas: item.notas,
              archivosExistentes: item.archivos,
            });
            router.push('/editor');
          };

          const wholesaleApplied = ahorroLinea > 0 && listPrice > unitPrice;

          return (
            <View
              style={[
                styles.itemCard,
                { backgroundColor: palette.surface, borderColor: palette.border },
              ]}>
              <View style={styles.itemRow}>
                <View
                  style={[
                    styles.thumbBox,
                    { backgroundColor: palette.surface2, borderColor: palette.border },
                  ]}>
                  {thumbUri ? (
                    <Image source={{ uri: thumbUri }} style={styles.thumb} contentFit="cover" />
                  ) : (
                    <ShoppingBag size={22} color={palette.textMuted} />
                  )}
                </View>

                <View style={styles.itemInfo}>
                  <Text style={[styles.itemName, { color: palette.text }]} numberOfLines={2}>
                    {item.nombre}
                  </Text>

                  {subtitle ? (
                    <Text style={[styles.itemSub, { color: palette.textMuted }]}>{subtitle}</Text>
                  ) : null}

                  <View style={styles.badgesAndEditRow}>
                    {item.archivos.map((arch) => (
                      <View
                        key={`${arch.cara}-${arch.storageKey}`}
                        style={[styles.faceChip, { backgroundColor: palette.successSoft }]}>
                        <Text style={[styles.faceChipText, { color: palette.onSuccessSoft }]}>
                          {arch.cara === 'FRENTE'
                            ? 'FRENTE'
                            : arch.cara === 'ESPALDA'
                              ? 'ESPALDA'
                              : 'DISEÑO OK'}
                        </Text>
                      </View>
                    ))}

                    {quotedLine?.disponibleBajoProduccion || item.disponibleBajoProduccion ? (
                      <View style={[styles.faceChip, { backgroundColor: palette.warningSoft }]}>
                        <Text style={[styles.faceChipText, { color: palette.onWarningSoft }]}>
                          A producir
                        </Text>
                      </View>
                    ) : null}

                    {item.personalizable ? (
                      <Pressable onPress={handleEditDesign} hitSlop={6}>
                        <Text style={[styles.editDesignLink, { color: palette.primary }]}>
                          Editar diseño
                        </Text>
                      </Pressable>
                    ) : null}
                  </View>

                  {quotedLine?.faltanParaMayorista &&
                  quotedLine.faltanParaMayorista > 0 &&
                  quotedLine.precioMayoristaBase != null ? (
                    <Text style={[styles.wholesaleHint, { color: palette.success }]}>
                      Sumá {quotedLine.faltanParaMayorista}{' '}
                      {quotedLine.faltanParaMayorista === 1 ? 'unidad' : 'unidades'} más de este
                      producto para mayorista ({formatArsMoney(quotedLine.precioMayoristaBase)}{' '}
                      {estampaInfo ? 'la prenda' : 'c/u'})
                    </Text>
                  ) : null}
                </View>
              </View>

              {/* Card Footer: Price + Stepper & Trash */}
              <View style={[styles.itemFooter, { borderTopColor: palette.border }]}>
                <View style={styles.priceBlock}>
                  {wholesaleApplied ? (
                    <View style={styles.wholesaleMeta}>
                      <Text style={[styles.strikePrice, { color: palette.textMuted }]}>
                        {formatArsMoney(listPrice)} c/u
                      </Text>
                      <View
                        style={[
                          styles.appliedPill,
                          { backgroundColor: palette.successSoft },
                        ]}>
                        <Text
                          style={[styles.appliedPillText, { color: palette.onSuccessSoft }]}>
                          {quotedLine?.cantidadMinimaMayorista
                            ? `Mayorista (${quotedLine.cantidadMinimaMayorista}+ u.)`
                            : 'Mayorista aplicado'}
                        </Text>
                      </View>
                    </View>
                  ) : item.cantidad > 1 ? (
                    <Text style={[styles.unitMuted, { color: palette.textMuted }]}>
                      {formatArsMoney(unitPrice)} c/u
                    </Text>
                  ) : null}

                  <Text style={[styles.itemSubtotal, { color: palette.text }]}>
                    {formatArsMoney(lineSubtotal)}
                  </Text>
                </View>

                <View style={styles.qtyControls}>
                  <View
                    style={[
                      styles.stepper,
                      { backgroundColor: palette.surface2, borderColor: palette.border },
                    ]}>
                    <Pressable
                      onPress={() => updateQuantity(item.cartItemId, -1)}
                      style={styles.stepBtn}
                      accessibilityLabel="Restar unidad">
                      <Minus size={14} color={palette.text} strokeWidth={2} />
                    </Pressable>
                    <Text style={[styles.qtyValue, { color: palette.text }]}>
                      {item.cantidad}
                    </Text>
                    <Pressable
                      onPress={() => updateQuantity(item.cartItemId, 1)}
                      style={styles.stepBtn}
                      accessibilityLabel="Sumar unidad">
                      <Plus size={14} color={palette.text} strokeWidth={2} />
                    </Pressable>
                  </View>

                  <Pressable
                    onPress={() => removeItem(item.cartItemId)}
                    accessibilityLabel="Quitar producto"
                    style={({ pressed }) => [
                      styles.trashBtn,
                      {
                        backgroundColor: pressed ? palette.dangerSoft : 'transparent',
                      },
                    ]}>
                    <Trash2 size={17} color={palette.danger} strokeWidth={1.75} />
                  </Pressable>
                </View>
              </View>
            </View>
          );
        }}
      />

      {/* Sticky Bottom Checkout Summary */}
      {items.length > 0 ? (
        <View
          style={[
            styles.summaryBar,
            { backgroundColor: palette.surface, borderTopColor: palette.border },
          ]}>
          {ahorroTotal > 0 ? (
            <View style={styles.summaryRow}>
              <Text style={[styles.savingsLabel, { color: palette.success }]}>
                Descuento mayorista
              </Text>
              <Text style={[styles.savingsValue, { color: palette.success }]}>
                -{formatArsMoney(ahorroTotal)}
              </Text>
            </View>
          ) : null}

          <View style={styles.summaryRow}>
            <Text style={[styles.summaryLabel, { color: palette.text }]}>Total</Text>
            <Text style={[styles.summaryTotal, { color: palette.text }]}>
              {formatArsMoney(totalFinal)}
            </Text>
          </View>

          {hasPhysicalItems && sena50 > 0 ? (
            <Text style={[styles.senaHint, { color: palette.textMuted }]}>
              Podés señar el 50% en el pago ({formatArsMoney(sena50)})
            </Text>
          ) : null}

          <AppButton
            label="Continuar al pago"
            iconRight={<ArrowRight size={17} color={palette.primaryContrast} strokeWidth={2} />}
            onPress={() => router.push('/checkout')}
          />
        </View>
      ) : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
    paddingHorizontal: SpacingScale.lg,
    paddingVertical: 14,
    borderBottomWidth: 1,
  },
  title: {
    flex: 1,
    ...Typography.headlineLg,
    ...Typography.tabular,
  },
  listContent: {
    padding: SpacingScale.lg,
    gap: SpacingScale.md,
    flexGrow: 1,
  },
  itemCard: {
    borderRadius: Radii.card,
    borderWidth: 1,
    padding: SpacingScale.md,
    gap: SpacingScale.md,
  },
  itemRow: {
    flexDirection: 'row',
    gap: SpacingScale.md,
  },
  thumbBox: {
    width: 80,
    height: 80,
    borderRadius: Radii.md,
    borderWidth: 1,
    overflow: 'hidden',
    alignItems: 'center',
    justifyContent: 'center',
  },
  thumb: {
    width: '100%',
    height: '100%',
  },
  itemInfo: {
    flex: 1,
    gap: 4,
  },
  itemName: {
    ...Typography.titleMd,
  },
  itemSub: {
    ...Typography.bodySm,
  },
  badgesAndEditRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 6,
    paddingTop: 2,
  },
  faceChip: {
    paddingHorizontal: SpacingScale.sm,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  faceChipText: {
    ...Typography.labelSm,
  },
  editDesignLink: {
    ...Typography.labelSm,
    textDecorationLine: 'underline',
    marginLeft: 2,
  },
  wholesaleHint: {
    ...Typography.labelSm,
    marginTop: 2,
  },
  itemFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SpacingScale.sm,
    paddingTop: 10,
    borderTopWidth: 1,
  },
  priceBlock: {
    flex: 1,
    gap: 3,
  },
  wholesaleMeta: {
    flexDirection: 'column',
    alignItems: 'flex-start',
    gap: 3,
  },
  strikePrice: {
    ...Typography.bodySm,
    ...Typography.tabular,
    textDecorationLine: 'line-through',
  },
  unitMuted: {
    ...Typography.bodySm,
    ...Typography.tabular,
  },
  appliedPill: {
    paddingHorizontal: SpacingScale.sm,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  appliedPillText: {
    ...Typography.labelSm,
  },
  itemSubtotal: {
    ...Typography.headlineMd,
    ...Typography.tabular,
  },
  qtyControls: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  stepper: {
    flexDirection: 'row',
    alignItems: 'center',
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  stepBtn: {
    width: 38,
    height: 38,
    alignItems: 'center',
    justifyContent: 'center',
  },
  qtyValue: {
    minWidth: 26,
    textAlign: 'center',
    ...Typography.titleMd,
    ...Typography.tabular,
  },
  trashBtn: {
    width: 38,
    height: 38,
    borderRadius: Radii.md,
    alignItems: 'center',
    justifyContent: 'center',
  },
  summaryBar: {
    paddingHorizontal: SpacingScale.lg,
    paddingVertical: SpacingScale.md,
    borderTopWidth: 1,
    gap: SpacingScale.sm,
  },
  summaryRow: {
    flexDirection: 'row',
    alignItems: 'baseline',
    justifyContent: 'space-between',
  },
  savingsLabel: {
    ...Typography.bodyMd,
  },
  savingsValue: {
    ...Typography.titleMd,
    ...Typography.tabular,
  },
  summaryLabel: {
    ...Typography.headlineMd,
  },
  summaryTotal: {
    ...Typography.headlineLg,
    ...Typography.tabular,
  },
  senaHint: {
    ...Typography.bodySm,
    ...Typography.tabular,
    marginBottom: 2,
  },
});
