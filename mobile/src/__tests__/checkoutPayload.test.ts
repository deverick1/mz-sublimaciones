import {
  buildCheckoutProPayload,
  buildCotizacionRequest,
  buildTransferenciaPayload,
  buildWhatsAppComprobanteUrl,
  calcularProgresoSublimacionPct,
  isSoloDigitalCart,
  parsePagoRetornoUrl,
} from '@/features/checkout/checkoutPayload';
import type { CartItem } from '@/stores/cartStore';

function makeCartItem(overrides: Partial<CartItem> = {}): CartItem {
  return {
    cartItemId: 'ci-1',
    productId: 10,
    nombre: 'Remera Modal Blanca',
    precio: 15000,
    precioMayorista: 12000,
    cantidadMinimaMayorista: 10,
    cantidad: 3,
    tipo: 'FISICO_PERSONALIZADO',
    categoriaComercial: 'TEXTIL',
    tecnica: 'SUBLIMACION',
    tarifaEstampadoId: 4,
    nombreEstampa: 'A4 Frente',
    medidaCm: '21x29.7',
    insumoBaseId: 80,
    color: 'Blanco',
    talle: 'M',
    foto: '/storage/public/portadas/remera.jpg',
    personalizable: true,
    sinEstampa: false,
    disponibleBajoProduccion: false,
    notas: 'Centrar arriba',
    archivos: [
      {
        cara: 'FRENTE',
        storageKey: 'private/disenos-clientes/logo-1.png',
        nombreOriginal: 'logo.png',
        contentType: 'image/png',
        tamanoBytes: 150_000,
        posXPct: 50,
        posYPct: 45,
        anguloGrados: 0,
        anchoCm: 20,
        altoCm: 15,
        dpiCalculado: 300,
        localPreviewUri: 'file:///cache/logo.png',
      },
    ],
    ...overrides,
  };
}

describe('Checkout & Cotización Payload Builders (Fase 4)', () => {
  test('shouldBuildCotizacionRequest_whenCartItemsAreValid', () => {
    // ARRANGE
    const items = [makeCartItem()];

    // ACT
    const req = buildCotizacionRequest(items);

    // ASSERT
    expect(req).toEqual({
      items: [
        {
          productoId: 10,
          tarifaEstampadoId: 4,
          insumoBaseId: 80,
          tecnica: 'SUBLIMACION',
          cantidad: 3,
          talle: 'M',
          color: 'Blanco',
        },
      ],
    });
  });

  test('shouldReturnNullCotizacion_whenCartIsEmptyOrCustomizableTextileLacksTarifa', () => {
    // ARRANGE
    const empty: CartItem[] = [];
    const incomplete = [makeCartItem({ tarifaEstampadoId: null })];

    // ACT & ASSERT
    expect(buildCotizacionRequest(empty)).toBeNull();
    expect(buildCotizacionRequest(incomplete)).toBeNull();
  });

  test('shouldBuildCheckoutProPayloadWithGeometryAndMobileReturnUrl_whenPayingViaMercadoPago', () => {
    // ARRANGE
    const items = [makeCartItem()];

    // ACT
    const payload = buildCheckoutProPayload({
      items,
      tipoPago: 'SENA_50',
      formaEntrega: 'ENVIO',
      direccionEntrega: 'Av. 9 de Julio 500, Resistencia',
      notas: 'Llamar al llegar',
      mobileReturnUrl: 'exp://192.168.1.20:8081/--/pago-retorno',
    });

    // ASSERT
    expect(payload.tipoPago).toBe('SENA_50');
    expect(payload.formaEntrega).toBe('ENVIO');
    expect(payload.direccionEntrega).toBe('Av. 9 de Julio 500, Resistencia');
    expect(payload.mobileReturnUrl).toBe('exp://192.168.1.20:8081/--/pago-retorno');
    expect(payload.items).toHaveLength(1);
    expect(payload.items[0].archivos).toEqual([
      {
        cara: 'FRENTE',
        storageKey: 'private/disenos-clientes/logo-1.png',
        nombreOriginal: 'logo.png',
        contentType: 'image/png',
        tamanoBytes: 150_000,
        posXPct: 50,
        posYPct: 45,
        anguloGrados: 0,
        anchoCm: 20,
        altoCm: 15,
        dpiCalculado: 300,
      },
    ]);
  });

  test('shouldBuildTransferenciaPayloadExpandingUnits_whenPayingViaBankTransfer', () => {
    // ARRANGE
    const items = [makeCartItem({ cantidad: 2 })];

    // ACT
    const payload = buildTransferenciaPayload({
      items,
      nombre: 'Ana Pérez',
      telefono: '3624112233',
      email: 'ana@mz.com',
      formaEntrega: 'RETIRO',
      direccionEntrega: '',
      notas: 'Retiro sábado',
    });

    // ASSERT
    expect(payload.metodoPago).toBe('transferencia');
    expect(payload.formaEntrega).toBe('retiro');
    expect(payload.direccionEntrega).toBe('');
    expect(payload.items[0].unidades).toHaveLength(2);
    expect(payload.items[0].unidades[0].disenos).toEqual([
      {
        archivoClave: 'private/disenos-clientes/logo-1.png',
        archivoNombre: 'logo.png',
        notas: '',
      },
    ]);
  });

  test('shouldParsePagoStatusAndPedidoId_whenReceivingExpoGoOrCustomSchemeReturnUrl', () => {
    // ARRANGE
    const expoGoUrl = 'exp://192.168.1.20:8081/--/pago-retorno?pago=aprobado&pedidoId=42';
    const prodUrl = 'mzsublimaciones://pago-retorno?pago=rechazado&pedidoId=99';

    // ACT
    const parsedExpo = parsePagoRetornoUrl(expoGoUrl);
    const parsedProd = parsePagoRetornoUrl(prodUrl);

    // ASSERT
    expect(parsedExpo).toEqual({ pago: 'aprobado', pedidoId: 42 });
    expect(parsedProd).toEqual({ pago: 'rechazado', pedidoId: 99 });
  });

  test('shouldDetectPureDigitalCartAndComputeSublimacionProgress_correctly', () => {
    // ARRANGE
    const digitalOnly = [
      makeCartItem({ tipo: 'DIGITAL_PACK', categoriaComercial: 'DIGITAL', personalizable: false }),
    ];
    const mixed = [makeCartItem(), ...digitalOnly];

    // ACT & ASSERT
    expect(isSoloDigitalCart(digitalOnly)).toBe(true);
    expect(isSoloDigitalCart(mixed)).toBe(false);
    expect(calcularProgresoSublimacionPct(5)).toBe(50);
    expect(calcularProgresoSublimacionPct(14)).toBe(100);
    expect(buildWhatsAppComprobanteUrl('+54 9 362 494-1616', 77)).toContain(
      'https://wa.me/5493624941616?text='
    );
  });
});
