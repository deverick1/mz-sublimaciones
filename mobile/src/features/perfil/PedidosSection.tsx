import { CreditCard, Package } from 'lucide-react-native';
import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import type { PedidoClienteDto } from '@/api/types';
import { AppBadge, AppButton, AppCard, EmptyState } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import {
  filtrarPedidosPerfil,
  formatShortDate,
  puedePagarSaldoRestante,
  resolverEstadoPedidoUi,
  resolverPagadoPedido,
  resolverSaldoPedido,
  resolverTotalPedido,
  type FiltroPedidos,
} from '@/features/perfil/perfilLogic';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale, Typography } from '@/theme/tokens';

const FILTROS: { key: FiltroPedidos; label: string }[] = [
  { key: 'todos', label: 'Todos' },
  { key: 'activos', label: 'Activos' },
  { key: 'entregados', label: 'Entregados' },
];

export function PedidosSection({
  pedidos,
  payingPedidoId,
  onPaySaldo,
  onGoCatalog,
}: {
  pedidos: PedidoClienteDto[];
  payingPedidoId: number | null;
  onPaySaldo: (pedidoId: number) => void;
  onGoCatalog: () => void;
}) {
  const { palette } = useAppTheme();
  const [filtro, setFiltro] = useState<FiltroPedidos>('todos');

  const visibles = filtrarPedidosPerfil(pedidos, filtro);

  return (
    <View style={styles.wrap}>
      <View style={styles.filterRow}>
        {FILTROS.map((f) => {
          const active = filtro === f.key;
          return (
            <Pressable
              key={f.key}
              onPress={() => setFiltro(f.key)}
              style={[
                styles.chip,
                {
                  backgroundColor: active ? palette.primary : palette.surface,
                  borderColor: active ? palette.primary : palette.border,
                },
              ]}>
              <Text
                style={[
                  styles.chipText,
                  { color: active ? palette.primaryContrast : palette.textMuted },
                ]}>
                {f.label}
              </Text>
            </Pressable>
          );
        })}
      </View>

      {visibles.length === 0 ? (
        <EmptyState
          icon={<Package size={26} color={palette.textMuted} />}
          title="Todavía no hay pedidos aquí"
          description="Cuando realices un pedido vas a poder seguir su estado de producción y pagos en tiempo real."
          actionLabel="Explorar catálogo"
          onAction={onGoCatalog}
        />
      ) : (
        visibles.map((pedido) => {
          const statusUi = resolverEstadoPedidoUi(pedido);
          const total = resolverTotalPedido(pedido);
          const pagado = resolverPagadoPedido(pedido);
          const saldo = resolverSaldoPedido(pedido);
          const canPayBalance = puedePagarSaldoRestante(pedido);

          return (
            <AppCard key={pedido.id} style={styles.card}>
              <View style={styles.cardTop}>
                <View>
                  <Text style={[styles.orderCode, { color: palette.text }]}>
                    {pedido.codigo || `Pedido #${pedido.id}`}
                  </Text>
                  <Text style={[styles.orderDate, { color: palette.textMuted }]}>
                    {formatShortDate(pedido.fechaCreacion)}
                    {pedido.formaEntrega ? ` · ${pedido.formaEntrega}` : ''}
                  </Text>
                </View>
                <AppBadge label={statusUi.label} tone={statusUi.tone} />
              </View>

              {pedido.detalle ? (
                <Text style={[styles.detailText, { color: palette.textMuted }]} numberOfLines={3}>
                  {pedido.detalle}
                </Text>
              ) : null}

              <View style={[styles.moneyGrid, { backgroundColor: palette.surface2 }]}>
                <View style={styles.moneyCell}>
                  <Text style={[styles.moneyLabel, { color: palette.textMuted }]}>Total</Text>
                  <Text style={[styles.moneyVal, { color: palette.text }]}>
                    {formatArsMoney(total)}
                  </Text>
                </View>
                <View style={styles.moneyCell}>
                  <Text style={[styles.moneyLabel, { color: palette.textMuted }]}>Abonado</Text>
                  <Text style={[styles.moneyVal, { color: palette.success }]}>
                    {formatArsMoney(pagado)}
                  </Text>
                </View>
                <View style={styles.moneyCell}>
                  <Text style={[styles.moneyLabel, { color: palette.textMuted }]}>Saldo</Text>
                  <Text
                    style={[
                      styles.moneyVal,
                      { color: saldo > 0 ? palette.accent : palette.success },
                    ]}>
                    {formatArsMoney(saldo)}
                  </Text>
                </View>
              </View>

              {canPayBalance ? (
                <AppButton
                  label={`Pagar saldo restante (${formatArsMoney(saldo)})`}
                  variant="accent"
                  loading={payingPedidoId === pedido.id}
                  icon={<CreditCard size={16} color={palette.accentContrast} />}
                  onPress={() => onPaySaldo(pedido.id)}
                />
              ) : null}
            </AppCard>
          );
        })
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { gap: SpacingScale.md },
  filterRow: { flexDirection: 'row', gap: 8 },
  chip: {
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: Radii.pill,
    borderWidth: 1,
  },
  chipText: { fontFamily: Fonts.semiBold, fontSize: 12 },
  card: { gap: SpacingScale.md },
  cardTop: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
    gap: 8,
  },
  orderCode: { fontFamily: Fonts.bold, fontSize: 16 },
  orderDate: { fontFamily: Fonts.regular, fontSize: 12, marginTop: 2 },
  detailText: { fontFamily: Fonts.regular, fontSize: 13, lineHeight: 19 },
  moneyGrid: {
    flexDirection: 'row',
    borderRadius: Radii.md,
    padding: 10,
  },
  moneyCell: { flex: 1, alignItems: 'center', gap: 2 },
  moneyLabel: { fontFamily: Fonts.semiBold, fontSize: 11 },
  moneyVal: { fontFamily: Fonts.bold, fontSize: 14, ...Typography.tabular },
});
