import { configureApiClient } from '@/api/client';
import type { ClienteDescargaDto, PedidoClienteDto } from '@/api/types';
import {
  buildProtectedDownloadRequest,
  calcularResumenPerfil,
  filtrarPedidosPerfil,
  formatFileSizeBytes,
  puedePagarSaldoRestante,
  resolverEstadoPedidoUi,
  sanitizeDownloadFileName,
} from '@/features/perfil/perfilLogic';

function makePedido(overrides: Partial<PedidoClienteDto> = {}): PedidoClienteDto {
  return {
    id: 1,
    codigo: 'MZ-2026-AAA1',
    detalle: '2 × Remera Modal',
    cantidad: 2,
    monto: 30000,
    totalDecimal: 30000,
    montoPagado: 15000,
    saldoPendiente: 15000,
    saldoRestante: 15000,
    estado: 'confirmado',
    estadoV3: 'CONFIRMADO',
    estadoFinanciero: 'Señado',
    pagado: false,
    formaEntrega: 'retiro',
    direccionEntrega: null,
    fechaCreacion: '2026-12-01T14:30:00',
    fechaEntrega: null,
    notas: null,
    ...overrides,
  };
}

function makeDescarga(overrides: Partial<ClienteDescargaDto> = {}): ClienteDescargaDto {
  return {
    detalleId: 55,
    pedidoId: 10,
    productoId: 3,
    nombrePack: 'Pack Vectores Día del Padre',
    imagenPortadaUrl: '/storage/public/portadas/pack.jpg',
    archivoNombre: 'pack-dia-padre.zip',
    archivoTamanoBytes: 15_728_640,
    estadoPedido: 'PAGADO_DISPONIBLE',
    totalPedido: 8000,
    saldoPendiente: 0,
    descargaHabilitada: true,
    descargaUrl: '/cliente/packs/descargar/55',
    descargasRealizadas: 1,
    ...overrides,
  };
}

describe('Perfil, Pedidos y Descargas Logic (Fase 5)', () => {
  beforeEach(() => {
    configureApiClient({ baseUrl: 'http://192.168.1.20:8080' });
  });

  test('shouldComputeSummaryKpisExcludingCancelledBalance_whenCalculatingPerfilResumen', () => {
    // ARRANGE
    const pedidos: PedidoClienteDto[] = [
      makePedido({ id: 1, estado: 'confirmado', saldoPendiente: 15000, saldoRestante: 15000 }),
      makePedido({ id: 2, estado: 'entregado', pagado: true, saldoPendiente: 0, saldoRestante: 0 }),
      makePedido({ id: 3, estado: 'cancelado', saldoPendiente: 20000, saldoRestante: 20000 }),
    ];
    const descargas = [makeDescarga()];

    // ACT
    const resumen = calcularResumenPerfil(pedidos, descargas);

    // ASSERT
    expect(resumen).toEqual({
      totalPedidos: 3,
      pedidosActivos: 1,
      saldoPendienteTotal: 15000,
      totalDescargas: 1,
    });
  });

  test('shouldFilterOrdersByTodosActivosAndEntregados_whenApplyingFilter', () => {
    // ARRANGE
    const pedidos = [
      makePedido({ id: 1, estado: 'produccion' }),
      makePedido({ id: 2, estado: 'entregado' }),
      makePedido({ id: 3, estado: 'cancelado' }),
    ];

    // ACT
    const todos = filtrarPedidosPerfil(pedidos, 'todos');
    const activos = filtrarPedidosPerfil(pedidos, 'activos');
    const entregados = filtrarPedidosPerfil(pedidos, 'entregados');

    // ASSERT
    expect(todos.map((p) => p.id)).toEqual([1, 2, 3]);
    expect(activos.map((p) => p.id)).toEqual([1]);
    expect(entregados.map((p) => p.id)).toEqual([2]);
  });

  test('shouldAllowPayRemainingBalanceOnlyWhenDepositedAndUnpaid_whenEvaluatingPedido', () => {
    // ARRANGE
    const senado = makePedido({ montoPagado: 15000, saldoPendiente: 15000, pagado: false, estado: 'confirmado' });
    const pagado = makePedido({ montoPagado: 30000, saldoPendiente: 0, saldoRestante: 0, pagado: true });
    const sinPagoInicial = makePedido({ montoPagado: 0, saldoPendiente: 30000, pagado: false, estadoV3: 'PENDIENTE_SENA' });
    const cancelado = makePedido({ montoPagado: 15000, saldoPendiente: 15000, estado: 'cancelado', estadoV3: 'CANCELADO' });

    // ACT & ASSERT
    expect(puedePagarSaldoRestante(senado)).toBe(true);
    expect(puedePagarSaldoRestante(pagado)).toBe(false);
    expect(puedePagarSaldoRestante(sinPagoInicial)).toBe(false);
    expect(puedePagarSaldoRestante(cancelado)).toBe(false);
  });

  test('shouldMapOrderStatesToFriendlyLabelAndTone_whenRenderingOrderBadges', () => {
    // ARRANGE & ACT
    const terminado = resolverEstadoPedidoUi(makePedido({ estado: 'terminado' }));
    const cancelado = resolverEstadoPedidoUi(makePedido({ estado: 'cancelado' }));
    const produccion = resolverEstadoPedidoUi(makePedido({ estado: 'produccion' }));

    // ASSERT
    expect(terminado).toEqual({ label: 'Listo para retirar', tone: 'success' });
    expect(cancelado).toEqual({ label: 'Cancelado', tone: 'danger' });
    expect(produccion).toEqual({ label: 'En producción', tone: 'primary' });
  });

  test('shouldBuildAuthenticatedDownloadRequest_whenPackIsUnlockedAndTokenPresent', () => {
    // ARRANGE
    const pack = makeDescarga({ archivoNombre: '../carpeta/pack final.pdf' });

    // ACT
    const req = buildProtectedDownloadRequest(pack, 'jwt-client-999');

    // ASSERT
    expect(req.url).toBe('http://192.168.1.20:8080/cliente/packs/descargar/55');
    expect(req.headers).toEqual({ Authorization: 'Bearer jwt-client-999' });
    expect(req.fileName).toBe('pack_final.pdf');
  });

  test('shouldRejectDownloadRequest_whenPackIsLockedOrSessionMissing', () => {
    // ARRANGE
    const lockedPack = makeDescarga({ descargaHabilitada: false, saldoPendiente: 4000 });
    const openPack = makeDescarga({ descargaHabilitada: true });

    // ACT & ASSERT
    expect(() => buildProtectedDownloadRequest(lockedPack, 'jwt-ok')).toThrow('saldo pendiente');
    expect(() => buildProtectedDownloadRequest(openPack, null)).toThrow('sesión');
    expect(formatFileSizeBytes(15_728_640)).toBe('15.0 MB');
    expect(sanitizeDownloadFileName('', 7)).toBe('pack-7.zip');
  });
});
