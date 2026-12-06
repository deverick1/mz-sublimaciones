import { Image } from 'expo-image';
import { Coffee, FileArchive, Shirt } from 'lucide-react-native';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { resolveAssetUrl } from '@/api/client';
import { formatArsMoney, type ProductCardModel } from '@/features/catalogo/catalogLogic';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Radii, resolveColorSwatchHex, SpacingScale, Typography } from '@/theme/tokens';

interface ProductCardProps {
  product: ProductCardModel;
  onPress: () => void;
  compact?: boolean;
  showSwatches?: boolean;
}

function getPreviewSwatches(product: ProductCardModel): string[] {
  if (product.tipo === 'DIGITAL_PACK') return [];
  const keys = Object.keys(product.fotosPorColor ?? {})
    .map((k) => k.trim())
    .filter(Boolean);
  if (keys.length > 0) {
    return keys.slice(0, 4).map(resolveColorSwatchHex);
  }
  if (product.taza) {
    return ['#FFFFFF', '#4F46E5'];
  }
  if (product.remera || product.categoriaComercial === 'TEXTIL') {
    return ['#FFFFFF', '#0F172A', '#CBD5E1'];
  }
  return [];
}

export function ProductCard({
  product,
  onPress,
  compact = false,
  showSwatches = false,
}: ProductCardProps) {
  const { palette } = useAppTheme();
  const imageUri = resolveAssetUrl(product.photo);
  const swatches = showSwatches ? getPreviewSwatches(product) : [];

  const FallbackIcon =
    product.icon === 'shirt' ? Shirt : product.icon === 'mug' ? Coffee : FileArchive;

  return (
    <Pressable
      onPress={onPress}
      style={({ pressed }) => [
        styles.card,
        compact ? styles.cardCompact : null,
        {
          backgroundColor: palette.surface,
          borderColor: palette.border,
          opacity: pressed ? 0.92 : 1,
        },
      ]}>
      <View style={[styles.thumbWrap, { backgroundColor: palette.surface2 }]}>
        {imageUri ? (
          <Image source={{ uri: imageUri }} style={styles.thumb} contentFit="cover" transition={180} />
        ) : (
          <FallbackIcon size={32} color={palette.textMuted} strokeWidth={1.6} />
        )}
        {product.disponibleBajoProduccion ? (
          <View style={[styles.prodRibbon, { backgroundColor: palette.warningSoft }]}>
            <Text style={[styles.prodRibbonText, { color: palette.onWarningSoft }]}>
              A producir
            </Text>
          </View>
        ) : null}
      </View>

      <View style={styles.body}>
        <View style={styles.topMeta}>
          {swatches.length > 0 ? (
            <View style={styles.swatchesRow}>
              {swatches.map((hex, idx) => (
                <View
                  key={`${hex}-${idx}`}
                  style={[
                    styles.swatchDot,
                    { backgroundColor: hex, borderColor: palette.border },
                  ]}
                />
              ))}
            </View>
          ) : null}

          <Text style={[styles.name, { color: palette.text }]} numberOfLines={2}>
            {product.name}
          </Text>
        </View>

        <View style={styles.priceStack}>
          <Text style={[styles.price, { color: palette.text }]}>
            {formatArsMoney(product.price)}
          </Text>

          {product.tipo === 'DIGITAL_PACK' ? (
            <Text style={[styles.metaMuted, { color: palette.textMuted }]} numberOfLines={1}>
              Descarga inmediata
            </Text>
          ) : product.precioMayorista &&
            product.precioMayorista > 0 &&
            product.precioMayorista < product.price &&
            product.cantidadMinimaMayorista ? (
            <Text style={[styles.wholesale, { color: palette.success }]} numberOfLines={1}>
              {compact ? 'Mayorista' : 'May.'} ({product.cantidadMinimaMayorista}+){' '}
              {formatArsMoney(product.precioMayorista)}
            </Text>
          ) : null}
        </View>
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    flex: 1,
    borderRadius: Radii.card,
    borderWidth: 1,
    overflow: 'hidden',
  },
  cardCompact: {
    width: 176,
    flex: 0,
  },
  thumbWrap: {
    aspectRatio: 1,
    width: '100%',
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
  },
  thumb: {
    width: '100%',
    height: '100%',
  },
  prodRibbon: {
    position: 'absolute',
    top: SpacingScale.sm,
    left: SpacingScale.sm,
    paddingHorizontal: SpacingScale.sm,
    paddingVertical: 3,
    borderRadius: Radii.pill,
  },
  prodRibbonText: {
    ...Typography.labelSm,
  },
  body: {
    flex: 1,
    padding: SpacingScale.md,
    gap: SpacingScale.xs,
    justifyContent: 'space-between',
  },
  topMeta: {
    gap: 6,
  },
  swatchesRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
  },
  swatchDot: {
    width: 12,
    height: 12,
    borderRadius: 6,
    borderWidth: 1,
  },
  name: {
    ...Typography.titleMd,
  },
  priceStack: {
    paddingTop: SpacingScale.xs,
    gap: 2,
  },
  price: {
    ...Typography.titleLg,
    ...Typography.tabular,
  },
  wholesale: {
    ...Typography.labelSm,
    ...Typography.tabular,
  },
  metaMuted: {
    ...Typography.labelSm,
  },
});
