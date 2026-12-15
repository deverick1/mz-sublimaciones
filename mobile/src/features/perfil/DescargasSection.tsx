import { Image } from 'expo-image';
import { CreditCard, Download, FileArchive, Lock } from 'lucide-react-native';
import { StyleSheet, Text, View } from 'react-native';

import { resolveAssetUrl } from '@/api/client';
import type { ClienteDescargaDto } from '@/api/types';
import { AppBadge, AppButton, AppCard, EmptyState } from '@/components/ui';
import { formatArsMoney } from '@/features/catalogo/catalogLogic';
import { formatFileSizeBytes } from '@/features/perfil/perfilLogic';
import { useAppTheme } from '@/theme/ThemeProvider';
import { Fonts, Radii, SpacingScale } from '@/theme/tokens';

export function DescargasSection({
  descargas,
  downloadingId,
  downloadProgress,
  payingPedidoId,
  onDownload,
  onPaySaldo,
  onExplorePacks,
}: {
  descargas: ClienteDescargaDto[];
  downloadingId: number | null;
  downloadProgress: number;
  payingPedidoId: number | null;
  onDownload: (item: ClienteDescargaDto) => void;
  onPaySaldo: (pedidoId: number) => void;
  onExplorePacks: () => void;
}) {
  const { palette } = useAppTheme();

  if (descargas.length === 0) {
    return (
      <EmptyState
        icon={<FileArchive size={26} color={palette.textMuted} />}
        title="Sin packs digitales todavía"
        description="Comprá packs PDF/ZIP desde 'Diseños listos' y descargalos directo a tu celular apenas completes el pago."
        actionLabel="Ver Diseños listos"
        onAction={onExplorePacks}
      />
    );
  }

  return (
    <View style={styles.wrap}>
      {descargas.map((item) => {
        const coverUri = resolveAssetUrl(item.imagenPortadaUrl);
        const isDownloading = downloadingId === item.detalleId;
        const estadoFin = String(item.estadoFinanciero || '').toUpperCase();
        const total = Number(item.totalPedido ?? 0);
        const saldo = Number(item.saldoPendiente ?? total);
        const tienePagoParcial =
          estadoFin === 'SENIADO' || (total > 0 && saldo > 0 && saldo < total);

        return (
          <AppCard key={item.detalleId} style={styles.card}>
            <View style={styles.row}>
              <View style={[styles.thumbBox, { backgroundColor: palette.surface2 }]}>
                {coverUri ? (
                  <Image source={{ uri: coverUri }} style={styles.thumb} contentFit="cover" />
                ) : (
                  <FileArchive size={24} color={palette.accent} />
                )}
              </View>

              <View style={styles.info}>
                <AppBadge
                  label={
                    item.descargaHabilitada
                      ? 'Disponible'
                      : tienePagoParcial
                        ? 'Seña abonada — Saldo pendiente'
                        : 'Pendiente de pago'
                  }
                  tone={item.descargaHabilitada ? 'success' : 'warning'}
                />
                <Text style={[styles.title, { color: palette.text }]} numberOfLines={2}>
                  {item.nombrePack}
                </Text>
                <Text style={[styles.meta, { color: palette.textMuted }]} numberOfLines={1}>
                  {item.archivoNombre || 'Archivo digital'} ·{' '}
                  {formatFileSizeBytes(item.archivoTamanoBytes)}
                </Text>
                <Text style={[styles.meta, { color: palette.textMuted }]}>
                  Pedido #{item.pedidoId} · Descargas: {item.descargasRealizadas}
                </Text>
              </View>
            </View>

            {item.descargaHabilitada ? (
              <AppButton
                label={
                  isDownloading
                    ? downloadProgress > 0
                      ? `Descargando ${downloadProgress}%...`
                      : 'Descargando archivo...'
                    : 'Descargar y abrir archivo'
                }
                loading={isDownloading}
                icon={<Download size={16} color={palette.primaryContrast} />}
                onPress={() => onDownload(item)}
              />
            ) : (
              <View style={styles.lockedWrap}>
                <View style={[styles.lockedNote, { backgroundColor: palette.warningSoft }]}>
                  <Lock size={14} color={palette.warning} />
                  <Text style={[styles.lockedText, { color: palette.warning }]}>
                    {tienePagoParcial
                      ? `Saldo pendiente: ${formatArsMoney(saldo)} — Completá el 100% para habilitar la descarga.`
                      : `Pago pendiente de acreditación (${formatArsMoney(saldo)}). La descarga se habilitará automáticamente al confirmarse el 100% del pago.`}
                  </Text>
                </View>
                {tienePagoParcial && saldo > 0 ? (
                  <AppButton
                    label={`Saldar con Mercado Pago (${formatArsMoney(saldo)})`}
                    variant="accent"
                    loading={payingPedidoId === item.pedidoId}
                    icon={<CreditCard size={16} color={palette.accentContrast} />}
                    onPress={() => onPaySaldo(item.pedidoId)}
                  />
                ) : null}
              </View>
            )}
          </AppCard>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { gap: SpacingScale.md },
  card: { gap: SpacingScale.md },
  row: { flexDirection: 'row', gap: SpacingScale.md },
  thumbBox: {
    width: 70,
    height: 70,
    borderRadius: Radii.md,
    overflow: 'hidden',
    alignItems: 'center',
    justifyContent: 'center',
  },
  thumb: { width: '100%', height: '100%' },
  info: { flex: 1, gap: 4 },
  title: { fontFamily: Fonts.bold, fontSize: 15 },
  meta: { fontFamily: Fonts.regular, fontSize: 12 },
  lockedWrap: { gap: 8 },
  lockedNote: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    padding: 10,
    borderRadius: Radii.md,
  },
  lockedText: { flex: 1, fontFamily: Fonts.semiBold, fontSize: 12, lineHeight: 17 },
});
