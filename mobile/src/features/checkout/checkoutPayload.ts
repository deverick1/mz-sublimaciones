import type {
  CheckoutArchivoRequestPayload,
  CheckoutPedidoTransferenciaRequest,
  CheckoutProRequest,
  CotizacionCarritoRequest,
  EstadoPagoRetorno,
  FormaEntrega,
  TipoPago,
} from '@/api/types';
import type { CartItem } from '@/stores/cartStore';

const PRIVATE_DESIGN_PREFIX = 'private/disenos-clientes/';

function toFiniteOrNull(val: number | null | undefined): number | null {
  return val != null && Number.isFinite(Number(val)) ? Number(val) : null;
}

export function buildCotizacionRequest(items: CartItem[]): CotizacionCarritoRequest | null {
  if (!Array.isArray(items) || items.length === 0) {
    return null;
  }

  const valid = items.filter(
    (item) =>
      Number.isInteger(item.productId) &&
      item.productId > 0 &&
      Number.isInteger(item.cantidad) &&
      item.cantidad >= 1
  );
  if (valid.length === 0) {
    return null;
  }

  const hasIncompleteCustomTextile = valid.some(
    (item) =>
      item.tipo === 'FISICO_PERSONALIZADO' &&
      item.categoriaComercial === 'TEXTIL' &&
      item.tarifaEstampadoId == null
  );
  if (hasIncompleteCustomTextile) {
    return null;
  }

  return {
    items: valid.map((item) => ({
      productoId: item.productId,
      tarifaEstampadoId: item.tarifaEstampadoId ?? null,
      insumoBaseId: item.insumoBaseId ?? null,
      tecnica: item.tecnica ?? null,
      cantidad: item.cantidad,
      talle: item.talle ?? null,
      color: item.color ?? null,
    })),
  };
}

export function extractValidCheckoutArchivos(item: CartItem): CheckoutArchivoRequestPayload[] {
  const seen = new Set<string>();
  const result: CheckoutArchivoRequestPayload[] = [];

  for (const arch of item.archivos ?? []) {
    const key = (arch.storageKey ?? '').trim();
    if (!key.startsWith(PRIVATE_DESIGN_PREFIX) || seen.has(key)) {
      continue;
    }
    seen.add(key);
    const dpiVal = toFiniteOrNull(arch.dpiCalculado);
    result.push({
      cara: arch.cara,
      storageKey: key,
      nombreOriginal: arch.nombreOriginal || key.split('/').pop() || 'diseno',
      contentType: arch.contentType ?? null,
      tamanoBytes: toFiniteOrNull(arch.tamanoBytes),
      posXPct: toFiniteOrNull(arch.posXPct),
      posYPct: toFiniteOrNull(arch.posYPct),
      anguloGrados: toFiniteOrNull(arch.anguloGrados),
      anchoCm: toFiniteOrNull(arch.anchoCm),
      altoCm: toFiniteOrNull(arch.altoCm),
      dpiCalculado: dpiVal != null ? Math.round(dpiVal) : null,
    });
  }

  return result;
}

export function buildCheckoutProPayload(params: {
  items: CartItem[];
  tipoPago: Exclude<TipoPago, 'SALDO_RESTANTE'>;
  formaEntrega: FormaEntrega;
  direccionEntrega: string;
  notas: string;
  mobileReturnUrl: string | null;
}): CheckoutProRequest {
  const dirClean = params.direccionEntrega.trim();
  const notasClean = params.notas.trim();

  return {
    tipoPago: params.tipoPago,
    formaEntrega: params.formaEntrega,
    direccionEntrega: params.formaEntrega === 'ENVIO' ? dirClean : null,
    notas: notasClean || null,
    mobileReturnUrl: params.mobileReturnUrl?.trim() || null,
    items: params.items.map((item) => ({
      productoId: item.productId,
      tarifaEstampadoId: item.tarifaEstampadoId ?? null,
      insumoBaseId: item.insumoBaseId ?? null,
      tecnica: item.tecnica ?? null,
      cantidad: item.cantidad,
      talle: item.talle ?? null,
      color: item.color ?? null,
      notasDiseno: item.notas?.trim() || null,
      archivos: extractValidCheckoutArchivos(item),
    })),
  };
}

export function buildTransferenciaPayload(params: {
  items: CartItem[];
  nombre: string;
  telefono: string;
  email: string;
  formaEntrega: FormaEntrega;
  direccionEntrega: string;
  notas: string;
  tipoCobro?: 'total' | 'senia';
}): CheckoutPedidoTransferenciaRequest {
  const entregaLower: 'retiro' | 'envio' | 'digital' =
    params.formaEntrega === 'ENVIO'
      ? 'envio'
      : params.formaEntrega === 'DIGITAL'
        ? 'digital'
        : 'retiro';

  return {
    nombre: params.nombre.trim(),
    telefono: params.telefono.trim(),
    email: params.email.trim(),
    formaEntrega: entregaLower,
    direccionEntrega: entregaLower === 'envio' ? params.direccionEntrega.trim() : '',
    notas: params.notas.trim(),
    metodoPago: 'transferencia',
    tipoCobro: params.tipoCobro ?? 'total',
    items: params.items.map((item) => {
      const disenos = (item.archivos ?? [])
        .filter((a) => Boolean(a.storageKey))
        .map((a) => ({
          archivoClave: a.storageKey,
          archivoNombre: a.nombreOriginal || '',
          notas: '',
        }));

      const unidades = Array.from({ length: Math.max(1, item.cantidad) }, () => ({
        archivoClave: null,
        archivoNombre: null,
        notas: item.notas?.trim() || '',
        disenos,
      }));

      return {
        productoId: item.productId,
        cantidad: item.cantidad,
        talle: item.talle ?? null,
        color: item.color ?? null,
        notas: item.notas?.trim() || '',
        unidades,
      };
    }),
  };
}

export function parsePagoRetornoUrl(rawUrl: string): {
  pago: EstadoPagoRetorno;
  pedidoId: number | null;
} {
  const queryStart = rawUrl.indexOf('?');
  const search = queryStart >= 0 ? rawUrl.slice(queryStart + 1) : '';
  const params = new URLSearchParams(search);
  const rawPago = (params.get('pago') ?? '').trim().toLowerCase();
  const pago: EstadoPagoRetorno =
    rawPago === 'aprobado' || rawPago === 'rechazado' || rawPago === 'pendiente'
      ? rawPago
      : 'pendiente';
  const rawId = params.get('pedidoId');
  const parsedId = rawId ? Number.parseInt(rawId, 10) : NaN;
  return {
    pago,
    pedidoId: Number.isInteger(parsedId) && parsedId > 0 ? parsedId : null,
  };
}

export function isSoloDigitalCart(items: CartItem[]): boolean {
  return items.length > 0 && items.every((item) => item.tipo === 'DIGITAL_PACK');
}

export function calcularProgresoSublimacionPct(cantidadSublimacionTotal: number): number {
  const safe = Math.max(0, Number(cantidadSublimacionTotal) || 0);
  return Math.min(100, Math.round((safe / 10) * 100));
}

export function buildWhatsAppComprobanteUrl(
  whatsappNumber: string | null | undefined,
  pedidoId: number
): string {
  const digits = String(whatsappNumber ?? '5493624941616').replace(/\D/g, '') || '5493624941616';
  const msg = encodeURIComponent(
    `¡Hola MZ Sublimaciones! Acabo de registrar el pedido #${pedidoId} por transferencia bancaria y te envío el comprobante de pago.`
  );
  return `https://wa.me/${digits}?text=${msg}`;
}
