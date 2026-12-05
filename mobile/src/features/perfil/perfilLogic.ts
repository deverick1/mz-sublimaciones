import { resolveAssetUrl } from '@/api/client';
import type { ClienteDescargaDto, PedidoClienteDto } from '@/api/types';

export type FiltroPedidos = 'todos' | 'activos' | 'entregados';
export type PerfilTab = 'pedidos' | 'descargas' | 'datos' | 'seguridad';

export interface ResumenPerfil {
  totalPedidos: number;
  pedidosActivos: number;
  saldoPendienteTotal: number;
  totalDescargas: number;
}

export type EstadoBadgeTone = 'primary' | 'accent' | 'success' | 'warning' | 'danger' | 'neutral';

export function resolverTotalPedido(pedido: PedidoClienteDto): number {
  if (pedido.totalDecimal != null && Number.isFinite(Number(pedido.totalDecimal))) {
    return Number(pedido.totalDecimal);
  }
  return Number(pedido.monto ?? 0) || 0;
}

export function resolverSaldoPedido(pedido: PedidoClienteDto): number {
  if (pedido.pagado) return 0;
  if (pedido.saldoPendiente != null && Number.isFinite(Number(pedido.saldoPendiente))) {
    return Math.max(0, Number(pedido.saldoPendiente));
  }
  if (pedido.saldoRestante != null && Number.isFinite(Number(pedido.saldoRestante))) {
    return Math.max(0, Number(pedido.saldoRestante));
  }
  return resolverTotalPedido(pedido);
}

export function resolverPagadoPedido(pedido: PedidoClienteDto): number {
  if (pedido.montoPagado != null && Number.isFinite(Number(pedido.montoPagado))) {
    return Math.max(0, Number(pedido.montoPagado));
  }
  return Math.max(0, resolverTotalPedido(pedido) - resolverSaldoPedido(pedido));
}

export function calcularResumenPerfil(
  pedidos: PedidoClienteDto[],
  descargas: ClienteDescargaDto[]
): ResumenPerfil {
  let pedidosActivos = 0;
  let saldoPendienteTotal = 0;

  for (const p of pedidos) {
    const estado = String(p.estado ?? 'pendiente').trim().toLowerCase();
    if (estado !== 'entregado' && estado !== 'cancelado') {
      pedidosActivos += 1;
    }
    if (estado !== 'cancelado') {
      const saldo = resolverSaldoPedido(p);
      if (saldo > 0) {
        saldoPendienteTotal += saldo;
      }
    }
  }

  return {
    totalPedidos: pedidos.length,
    pedidosActivos,
    saldoPendienteTotal,
    totalDescargas: descargas.length,
  };
}

export function filtrarPedidosPerfil(
  pedidos: PedidoClienteDto[],
  filtro: FiltroPedidos
): PedidoClienteDto[] {
  if (filtro === 'activos') {
    return pedidos.filter((p) => {
      const est = String(p.estado ?? '').trim().toLowerCase();
      return est !== 'entregado' && est !== 'cancelado';
    });
  }
  if (filtro === 'entregados') {
    return pedidos.filter((p) => String(p.estado ?? '').trim().toLowerCase() === 'entregado');
  }
  return pedidos;
}

export function puedePagarSaldoRestante(pedido: PedidoClienteDto): boolean {
  const est = String(pedido.estado ?? '').trim().toLowerCase();
  const estV3 = String(pedido.estadoV3 ?? '').trim().toUpperCase();
  if (est === 'cancelado' || estV3 === 'CANCELADO' || estV3 === 'PAGADO_DISPONIBLE') {
    return false;
  }
  if (pedido.pagado) {
    return false;
  }
  const saldo = resolverSaldoPedido(pedido);
  const pagado = resolverPagadoPedido(pedido);
  if (saldo <= 0 || pagado <= 0) {
    return false;
  }
  if (estV3 === 'PENDIENTE_PAGO' || estV3 === 'PENDIENTE_SENA') {
    return false;
  }
  return true;
}

export function resolverEstadoPedidoUi(pedido: PedidoClienteDto): {
  label: string;
  tone: EstadoBadgeTone;
} {
  const raw = String(pedido.estado || pedido.estadoV3 || 'pendiente')
    .trim()
    .toLowerCase();

  const MAP: Record<string, { label: string; tone: EstadoBadgeTone }> = {
    pendiente: { label: 'Pendiente', tone: 'warning' },
    pendiente_pago: { label: 'Esperando pago', tone: 'neutral' },
    pendiente_sena: { label: 'Esperando seña', tone: 'warning' },
    senado: { label: 'Señado 50%', tone: 'accent' },
    pagado_disponible: { label: 'Pagado · Disponible', tone: 'success' },
    confirmado: { label: 'Confirmado', tone: 'primary' },
    produccion: { label: 'En producción', tone: 'primary' },
    en_produccion: { label: 'En producción', tone: 'primary' },
    terminado: { label: 'Listo para retirar', tone: 'success' },
    entregado: { label: 'Entregado', tone: 'success' },
    cancelado: { label: 'Cancelado', tone: 'danger' },
  };

  return MAP[raw] ?? { label: raw || 'En curso', tone: 'neutral' };
}

export function formatFileSizeBytes(bytes: number | null | undefined): string {
  const n = Number(bytes ?? 0);
  if (!Number.isFinite(n) || n <= 0) return '—';
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / (1024 * 1024)).toFixed(1)} MB`;
}

export function sanitizeDownloadFileName(
  rawName: string | null | undefined,
  detalleId: number
): string {
  const stripped = String(rawName ?? '')
    .replace(/\\/g, '/')
    .split('/')
    .pop()
    ?.trim();
  if (!stripped) {
    return `pack-${detalleId}.zip`;
  }
  const safe = stripped.replace(/[^A-Za-z0-9._-]/g, '_').replace(/^_+/, '');
  return safe || `pack-${detalleId}.zip`;
}

export function buildProtectedDownloadRequest(
  descarga: ClienteDescargaDto,
  token: string | null
): {
  url: string;
  fileName: string;
  headers: { Authorization: string };
} {
  if (!token || !token.trim()) {
    throw new Error('Iniciá sesión para descargar este archivo.');
  }
  if (!descarga.descargaHabilitada) {
    throw new Error('Completá el saldo pendiente para habilitar la descarga.');
  }
  const rawUrl = descarga.descargaUrl || `/cliente/packs/descargar/${descarga.detalleId}`;
  const fullUrl = resolveAssetUrl(rawUrl);
  if (!fullUrl) {
    throw new Error('URL de descarga inválida.');
  }
  return {
    url: fullUrl,
    fileName: sanitizeDownloadFileName(descarga.archivoNombre, descarga.detalleId),
    headers: { Authorization: `Bearer ${token.trim()}` },
  };
}

export function formatShortDate(rawDate: string | null | undefined): string {
  if (!rawDate) return '—';
  const normalized = rawDate.includes('T') ? rawDate : `${rawDate}T00:00:00`;
  const parsed = new Date(normalized);
  if (Number.isNaN(parsed.getTime())) return rawDate;
  return parsed.toLocaleDateString('es-AR', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  });
}
