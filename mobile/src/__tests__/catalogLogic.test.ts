import type { InsumoVariantePublicaDto, ProductoPublicDto } from '@/api/types';
import {
  construirFiltrosDinamicos,
  filtrarProductosPorModo,
  formatArsMoney,
  resolverColoresDisponibles,
  resolverComportamientoDetalle,
  resolverTallesProducto,
  toProductCardModel,
} from '@/features/catalogo/catalogLogic';

function makeProduct(overrides: Partial<ProductoPublicDto> = {}): ProductoPublicDto {
  return {
    id: 1,
    nombre: 'Remera Modal Blanca',
    precio: 12000,
    precioMayorista: 9500,
    cantidadMinimaMayorista: 10,
    categoria: 'insumo',
    etiqueta: 'Remera',
    talles: ['S', 'M', 'L', 'XL'],
    personalizable: true,
    basico: true,
    disenoListo: false,
    remera: true,
    taza: false,
    descripcion: 'Remera apta sublimación',
    stock: 20,
    foto: '/storage/public/portadas/remera.jpg',
    fotosPorColor: {},
    tipo: 'FISICO_PERSONALIZADO',
    categoriaComercial: 'TEXTIL',
    tecnicaDefault: 'SUBLIMACION',
    precioFijo: 12000,
    imagenPortadaUrl: '/storage/public/portadas/remera.jpg',
    insumoBaseId: 5,
    disponibleBajoProduccion: false,
    ...overrides,
  };
}

describe('Catalogo & DetalleProducto Logic (Fase 2)', () => {
  test('shouldFilterProductsByEachOfTheFourModes_whenCatalogContainsMixedItems', () => {
    // ARRANGE
    const remera = toProductCardModel(makeProduct({ id: 1 }));
    const taza = toProductCardModel(
      makeProduct({
        id: 2,
        nombre: 'Taza Cerámica AAA',
        etiqueta: 'Taza',
        talles: [],
        personalizable: true,
        basico: false,
        remera: false,
        taza: true,
        categoriaComercial: 'TAZA',
        tecnicaDefault: 'NONE',
      })
    );
    const pack = toProductCardModel(
      makeProduct({
        id: 3,
        nombre: 'Pack Vectores Día del Padre',
        etiqueta: 'Pack digital',
        talles: [],
        personalizable: false,
        basico: false,
        disenoListo: true,
        remera: false,
        taza: false,
        tipo: 'DIGITAL_PACK',
        categoriaComercial: 'DIGITAL',
        tecnicaDefault: 'NONE',
      })
    );
    const all = [remera, taza, pack];

    // ACT
    const personalizar = filtrarProductosPorModo(all, 'PERSONALIZAR');
    const basicos = filtrarProductosPorModo(all, 'BASICOS');
    const tazas = filtrarProductosPorModo(all, 'TAZAS');
    const disenosListos = filtrarProductosPorModo(all, 'DISENOS_LISTOS');

    // ASSERT
    expect(personalizar.map((p) => p.id)).toEqual([1, 2]);
    expect(basicos.map((p) => p.id)).toEqual([1]);
    expect(tazas.map((p) => p.id)).toEqual([2]);
    expect(disenosListos.map((p) => p.id)).toEqual([3]);
  });

  test('shouldBuildSortedDynamicTagChipsWithTotalCount_whenGivenCatalogItems', () => {
    // ARRANGE
    const items = [
      toProductCardModel(makeProduct({ id: 1, etiqueta: 'Taza' })),
      toProductCardModel(makeProduct({ id: 2, etiqueta: 'Buzo' })),
      toProductCardModel(makeProduct({ id: 3, etiqueta: 'Taza' })),
    ];

    // ACT
    const chips = construirFiltrosDinamicos(items);

    // ASSERT
    expect(chips).toEqual([
      { slug: 'todos', label: 'Todos', count: 3 },
      { slug: 'buzo', label: 'Buzo', count: 1 },
      { slug: 'taza', label: 'Taza', count: 2 },
    ]);
  });

  test('shouldRouteToEditorOnlyInPersonalizarMode_whenProductIsCustomizableTextile', () => {
    // ARRANGE
    const remera = toProductCardModel(makeProduct({ id: 1 }));

    // ACT
    const enPersonalizar = resolverComportamientoDetalle(remera, 'PERSONALIZAR');
    const enBasicos = resolverComportamientoDetalle(remera, 'BASICOS');

    // ASSERT
    expect(enPersonalizar.irAEditor).toBe(true);
    expect(enPersonalizar.mostrarTecnica).toBe(true);
    expect(enPersonalizar.textoBoton).toBe('Diseñar prenda en el Editor');
    expect(enBasicos.irAEditor).toBe(false);
    expect(enBasicos.mostrarTecnica).toBe(false);
    expect(enBasicos.sinEstampa).toBe(true);
    expect(enBasicos.tipoCarrito).toBe('FISICO_LISO');
    expect(enBasicos.textoBoton).toBe('Agregar al carrito');
  });

  test('shouldHideVariantsAndSendDirectToCart_whenProductIsDigitalPack', () => {
    // ARRANGE
    const pack = toProductCardModel(
      makeProduct({
        id: 9,
        nombre: 'Pack PDF Sublimación',
        personalizable: false,
        basico: false,
        disenoListo: true,
        remera: false,
        tipo: 'DIGITAL_PACK',
        categoriaComercial: 'DIGITAL',
        talles: [],
      })
    );

    // ACT
    const comp = resolverComportamientoDetalle(pack, 'DISENOS_LISTOS');

    // ASSERT
    expect(comp.mostrarVariantes).toBe(false);
    expect(comp.mostrarTecnica).toBe(false);
    expect(comp.irAEditor).toBe(false);
    expect(comp.tipoCarrito).toBe('DIGITAL_PACK');
  });

  test('shouldDeduplicateTallesAndResolveColorsFromInsumos_whenBackendVariantsExist', () => {
    // ARRANGE
    const remera = toProductCardModel(makeProduct({ talles: ['S', 'm', 'M', ' L '] }));
    const insumos: InsumoVariantePublicaDto[] = [
      { id: 10, nombre: 'Remera Sub', categoria: 'TEXTIL_SUBLIMACION', talle: 'M', color: 'Blanco', disponibleBajoProduccion: false },
      { id: 11, nombre: 'Remera Sub', categoria: 'TEXTIL_SUBLIMACION', talle: 'L', color: 'Gris Melange', disponibleBajoProduccion: true },
      { id: 12, nombre: 'Remera DTF', categoria: 'TEXTIL_DTF', talle: 'M', color: 'Negro', disponibleBajoProduccion: false },
    ];

    // ACT
    const talles = resolverTallesProducto(remera);
    const coloresSub = resolverColoresDisponibles(remera, 'SUBLIMACION', insumos);
    const coloresDtf = resolverColoresDisponibles(remera, 'DTF', insumos);

    // ASSERT
    expect(talles).toEqual(['S', 'm', 'L']);
    expect(coloresSub).toEqual(['Blanco', 'Gris Melange']);
    expect(coloresDtf).toEqual(['Negro']);
  });

  test('shouldFormatArgentinePesoCurrency_whenFormattingPrices', () => {
    // ARRANGE
    const amount = 14500;

    // ACT
    const formatted = formatArsMoney(amount);

    // ASSERT
    expect(formatted).toMatch(/^\$14[.,]500$/);
  });

  test('shouldPreserveCustomWholesaleMinimumOrNull_whenMappingProductCardModel', () => {
    // ARRANGE
    const conMayorista = makeProduct({ id: 10, precioMayorista: 9500, cantidadMinimaMayorista: 6 });
    const sinMayorista = makeProduct({ id: 11, precioMayorista: null, cantidadMinimaMayorista: null });

    // ACT
    const cardCon = toProductCardModel(conMayorista);
    const cardSin = toProductCardModel(sinMayorista);

    // ASSERT
    expect(cardCon.precioMayorista).toBe(9500);
    expect(cardCon.cantidadMinimaMayorista).toBe(6);
    expect(cardSin.precioMayorista).toBeNull();
    expect(cardSin.cantidadMinimaMayorista).toBeNull();
  });
});
