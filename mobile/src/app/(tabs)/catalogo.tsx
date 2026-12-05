import { useQuery } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { Search, Store, X } from 'lucide-react-native';
import { useEffect, useMemo, useState } from 'react';
import {
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { fetchProductosPublicos } from '@/api/endpoints';
import type { ModoCatalogo } from '@/api/types';
import { EmptyState, ErrorBanner, LoadingState } from '@/components/ui';
import { ProductCard } from '@/features/catalogo/ProductCard';
import {
  CATALOG_MODE_ORDER,
  construirFiltrosDinamicos,
  filtrarProductosPorModo,
  toProductCardModel,
} from '@/features/catalogo/catalogLogic';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Radii, SpacingScale, Typography } from '@/theme/tokens';

const SEGMENT_LABELS: Record<ModoCatalogo, string> = {
  PERSONALIZAR: 'Personalizar',
  BASICOS: 'Básicos',
  TAZAS: 'Tazas',
  DISENOS_LISTOS: 'Diseños',
};

function parseModo(raw?: string | string[]): ModoCatalogo {
  const val = Array.isArray(raw) ? raw[0] : raw;
  if (val === 'PERSONALIZAR' || val === 'BASICOS' || val === 'TAZAS' || val === 'DISENOS_LISTOS') {
    return val;
  }
  return 'PERSONALIZAR';
}

export default function CatalogoScreen() {
  const params = useLocalSearchParams<{ modo?: string }>();
  const router = useRouter();
  const { palette } = useAppTheme();

  const [modo, setModo] = useState<ModoCatalogo>(() => parseModo(params.modo));
  const [selectedTag, setSelectedTag] = useState<string>('todos');
  const [searchText, setSearchText] = useState('');

  useEffect(() => {
    if (params.modo) {
      const next = parseModo(params.modo);
      setModo(next);
      setSelectedTag('todos');
    }
  }, [params.modo]);

  const productosQuery = useQuery({
    queryKey: ['productos-publicos'],
    queryFn: () => fetchProductosPublicos(),
  });

  const allModels = useMemo(
    () => (productosQuery.data ?? []).map(toProductCardModel),
    [productosQuery.data]
  );

  const productsByMode = useMemo(
    () => filtrarProductosPorModo(allModels, modo),
    [allModels, modo]
  );

  const dynamicChips = useMemo(
    () => construirFiltrosDinamicos(productsByMode),
    [productsByMode]
  );

  const filteredProducts = useMemo(() => {
    const q = searchText.trim().toLowerCase();
    return productsByMode.filter((item) => {
      const matchTag = selectedTag === 'todos' || item.etiquetaSlug === selectedTag;
      const matchQuery =
        !q ||
        item.name.toLowerCase().includes(q) ||
        item.desc.toLowerCase().includes(q) ||
        item.etiqueta.toLowerCase().includes(q);
      return matchTag && matchQuery;
    });
  }, [productsByMode, selectedTag, searchText]);

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: palette.bg }]} edges={['top']}>
      {/* Sticky Header + 4-Mode Segmented Control */}
      <View
        style={[
          styles.headerArea,
          { backgroundColor: palette.bg, borderBottomColor: palette.border },
        ]}>
        <Text style={[styles.pageTitle, { color: palette.text }]}>Catálogo</Text>

        <View
          accessibilityRole="tablist"
          style={[
            styles.segmentedBar,
            { backgroundColor: palette.surface2, borderColor: palette.border },
          ]}>
          {CATALOG_MODE_ORDER.map((m) => {
            const active = m === modo;
            return (
              <Pressable
                key={m}
                accessibilityRole="tab"
                accessibilityState={{ selected: active }}
                onPress={() => {
                  setModo(m);
                  setSelectedTag('todos');
                }}
                style={[
                  styles.segmentItem,
                  active
                    ? [styles.segmentItemActive, { backgroundColor: palette.surface }]
                    : null,
                ]}>
                <Text
                  numberOfLines={1}
                  adjustsFontSizeToFit
                  minimumFontScale={0.85}
                  style={[
                    styles.segmentText,
                    { color: active ? palette.primary : palette.textMuted },
                  ]}>
                  {SEGMENT_LABELS[m]}
                </Text>
              </Pressable>
            );
          })}
        </View>
      </View>

      {/* Search + Dynamic Filter Chips */}
      <View style={styles.filtersSection}>
        <View
          style={[
            styles.searchBox,
            { backgroundColor: palette.surface, borderColor: palette.border },
          ]}>
          <Search size={16} color={palette.textMuted} strokeWidth={1.75} />
          <TextInput
            value={searchText}
            onChangeText={setSearchText}
            placeholder="Buscar prendas, tazas o packs..."
            placeholderTextColor={palette.textMuted}
            returnKeyType="search"
            style={[styles.searchInput, { color: palette.text }]}
          />
          {searchText ? (
            <Pressable onPress={() => setSearchText('')} hitSlop={8}>
              <X size={16} color={palette.textMuted} />
            </Pressable>
          ) : null}
        </View>

        {dynamicChips.length > 1 ? (
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            style={styles.chipsBleed}
            contentContainerStyle={styles.chipsBar}>
            {dynamicChips.map((chip) => {
              const active = chip.slug === selectedTag;
              return (
                <Pressable
                  key={chip.slug}
                  onPress={() => setSelectedTag(chip.slug)}
                  style={[
                    styles.tagChip,
                    {
                      backgroundColor: active ? palette.primary : palette.surface,
                      borderColor: active ? palette.primary : palette.border,
                    },
                  ]}>
                  <Text
                    style={[
                      styles.tagChipText,
                      { color: active ? palette.primaryContrast : palette.textMuted },
                    ]}>
                    {chip.label} ({chip.count})
                  </Text>
                </Pressable>
              );
            })}
          </ScrollView>
        ) : null}
      </View>

      {/* 2-Column Product Grid */}
      {productosQuery.isPending ? (
        <LoadingState label="Cargando catálogo..." />
      ) : productosQuery.isError ? (
        <View style={styles.errorWrap}>
          <ErrorBanner
            message="No pudimos cargar los productos del servidor."
            onRetry={() => void productosQuery.refetch()}
          />
        </View>
      ) : (
        <FlatList
          data={filteredProducts}
          numColumns={2}
          keyExtractor={(item) => String(item.id)}
          columnWrapperStyle={styles.gridRow}
          contentContainerStyle={styles.gridContent}
          showsVerticalScrollIndicator={false}
          refreshControl={
            <RefreshControl
              refreshing={productosQuery.isRefetching}
              onRefresh={() => void productosQuery.refetch()}
              tintColor={palette.primary}
            />
          }
          ListEmptyComponent={
            <EmptyState
              icon={<Store size={26} color={palette.textMuted} />}
              title="Sin resultados"
              description="No encontramos productos para este filtro. Probá otra categoría o limpiá la búsqueda."
              actionLabel={searchText || selectedTag !== 'todos' ? 'Limpiar filtros' : undefined}
              onAction={() => {
                setSearchText('');
                setSelectedTag('todos');
              }}
            />
          }
          renderItem={({ item }) => (
            <View style={styles.gridCell}>
              <ProductCard
                product={item}
                onPress={() =>
                  router.push({
                    pathname: '/producto/[id]',
                    params: { id: String(item.id), modo },
                  })
                }
              />
            </View>
          )}
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  headerArea: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.md,
    paddingBottom: SpacingScale.md,
    gap: SpacingScale.md,
    borderBottomWidth: 1,
  },
  pageTitle: {
    ...Typography.headlineLg,
  },
  segmentedBar: {
    flexDirection: 'row',
    alignItems: 'center',
    padding: SpacingScale.xs,
    gap: SpacingScale.xs,
    borderRadius: Radii.md,
    borderWidth: 1,
  },
  segmentItem: {
    flex: 1,
    minHeight: 40,
    paddingHorizontal: 4,
    borderRadius: Radii.sm,
    alignItems: 'center',
    justifyContent: 'center',
  },
  segmentItemActive: {
    shadowColor: '#0F172A',
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.08,
    shadowRadius: 3,
    elevation: 1,
  },
  segmentText: {
    ...Typography.labelSm,
  },
  filtersSection: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.lg,
    paddingBottom: SpacingScale.sm,
    gap: SpacingScale.md,
  },
  searchBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    borderWidth: 1,
    borderRadius: Radii.md,
    paddingHorizontal: SpacingScale.md,
    minHeight: 48,
  },
  searchInput: {
    flex: 1,
    ...Typography.bodyMd,
  },
  chipsBleed: {
    marginHorizontal: -SpacingScale.lg,
  },
  chipsBar: {
    paddingHorizontal: SpacingScale.lg,
    gap: SpacingScale.sm,
    paddingBottom: 2,
  },
  tagChip: {
    minHeight: 36,
    paddingHorizontal: SpacingScale.md,
    borderRadius: Radii.pill,
    borderWidth: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  tagChipText: {
    ...Typography.labelMd,
    ...Typography.tabular,
  },
  errorWrap: {
    padding: SpacingScale.lg,
  },
  gridContent: {
    paddingHorizontal: SpacingScale.lg,
    paddingTop: SpacingScale.sm,
    paddingBottom: SpacingScale.xl,
    gap: SpacingScale.md,
    flexGrow: 1,
  },
  gridRow: {
    gap: SpacingScale.md,
  },
  gridCell: {
    flex: 1,
    maxWidth: '48.5%',
  },
});
