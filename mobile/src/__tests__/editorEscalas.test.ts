import type { TarifaPublicaDto } from '@/api/types';
import {
  calcularDpiFisico,
  calcularEscalaBloqueadaPorTarifa,
  calcularGeometriaNormalizada,
  clasificarCalidadDpi,
  isDobleCaraTarifa,
  limitarPosicionEnZona,
  MOCKUPS_CONFIG,
  normalizarAngulo,
  obtenerZonaPx,
  parsearMedidaCm,
} from '@/features/editor/math/editorEscalas';

function makeTarifa(overrides: Partial<TarifaPublicaDto> = {}): TarifaPublicaDto {
  return {
    id: 4,
    tecnica: 'SUBLIMACION',
    nombreEstampa: 'A4 Frente',
    medidaCm: '21x29.7',
    entranPorMetro: 4,
    precioTramo1: 15000,
    precioTramo2: 13500,
    precioTramo3: 12000,
    ...overrides,
  };
}

describe('EditorEscalas Math Parity (Fase 3)', () => {
  test('shouldParseDimensionsAndClampToPrintableArea_whenParsingTarifaMedidaCm', () => {
    // ARRANGE
    const areaW = 30;
    const areaH = 40;

    // ACT
    const logo = parsearMedidaCm('10x10 cm', areaW, areaH);
    const a4 = parsearMedidaCm('Formato A4', areaW, areaH);
    const doubleSide = parsearMedidaCm('2 x 20x28', areaW, areaH);
    const oversized = parsearMedidaCm('50x60', areaW, areaH);

    // ASSERT
    expect(logo).toEqual({ anchoCm: 10, altoCm: 10 });
    expect(a4).toEqual({ anchoCm: 21, altoCm: 29.7 });
    expect(doubleSide).toEqual({ anchoCm: 20, altoCm: 28 });
    expect(oversized).toEqual({ anchoCm: 30, altoCm: 40 });
  });

  test('shouldDetectDoubleSidedTarifa_whenNombreEstampaContainsFrenteAndEspalda', () => {
    // ARRANGE
    const single = makeTarifa({ nombreEstampa: 'Espalda A4' });
    const both = makeTarifa({ nombreEstampa: 'Frente y Espalda A4' });

    // ACT & ASSERT
    expect(isDobleCaraTarifa(single)).toBe(false);
    expect(isDobleCaraTarifa(both)).toBe(true);
  });

  test('shouldComputeLockedScaleAndConsistentPhysicalSize_regardlessOfMobileCanvasSize', () => {
    // ARRANGE
    const tarifa = makeTarifa({ medidaCm: '20x20' });
    const config = MOCKUPS_CONFIG.REMERA_FRENTE;
    const imgW = 2000;
    const imgH = 1000;

    // ACT
    const desktopScale = calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, config, 500);
    const iphoneScale = calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, config, 340);
    const zonaDesktop = obtenerZonaPx(config, 500);
    const zonaIphone = obtenerZonaPx(config, 340);

    const dpiDesktop = calcularDpiFisico(imgW, imgW * desktopScale.scaleLocked, zonaDesktop.width, config.cmAncho);
    const dpiIphone = calcularDpiFisico(imgW, imgW * iphoneScale.scaleLocked, zonaIphone.width, config.cmAncho);

    // ASSERT
    expect(desktopScale.anchoObjetivoCm).toBe(20);
    expect(iphoneScale.anchoObjetivoCm).toBe(20);
    expect(dpiIphone).toBe(dpiDesktop);
    expect(dpiIphone).toBe(254);
  });

  test('shouldClampStampInsidePrintableZone_whenDraggedOutsideBoundsOrRotated', () => {
    // ARRANGE
    const zonaPx = { left: 100, top: 80, width: 140, height: 180 };

    // ACT
    const clampedTopLeft = limitarPosicionEnZona(50, 20, 40, 20, 0, zonaPx);
    const clampedRotated = limitarPosicionEnZona(300, 300, 40, 20, 90, zonaPx);

    // ASSERT
    expect(clampedTopLeft).toEqual({ left: 120, top: 90 });
    expect(clampedRotated.left).toBeCloseTo(230, 5);
    expect(clampedRotated.top).toBeCloseTo(240, 5);
  });

  test('shouldNormalizeRotationAngleToRangeMinus180To180_whenGivenArbitraryAngles', () => {
    // ARRANGE & ACT & ASSERT
    expect(normalizarAngulo(0)).toBe(0);
    expect(normalizarAngulo(270)).toBe(-90);
    expect(normalizarAngulo(-270)).toBe(90);
    expect(normalizarAngulo(360)).toBe(0);
    expect(normalizarAngulo(-180)).toBe(-180);
  });

  test('shouldClassifyDpiQualityLevels_whenGivenLowGoodAndExcellentDpi', () => {
    // ARRANGE & ACT
    const baja = clasificarCalidadDpi(95);
    const buena = clasificarCalidadDpi(180);
    const excelente = clasificarCalidadDpi(300);

    // ASSERT
    expect(baja.clase).toBe('baja');
    expect(buena.clase).toBe('buena');
    expect(excelente.clase).toBe('excelente');
  });

  test('shouldProduceBackendValidNormalizedGeometry_whenComputingGeometryAtCenter', () => {
    // ARRANGE
    const config = MOCKUPS_CONFIG.REMERA_FRENTE;
    const zonaPx = obtenerZonaPx(config, 360);
    const centerX = zonaPx.left + zonaPx.width / 2;
    const centerY = zonaPx.top + zonaPx.height / 2;
    const scaledW = zonaPx.width * 0.5;
    const scaledH = zonaPx.height * 0.5;

    // ACT
    const geom = calcularGeometriaNormalizada({
      left: centerX,
      top: centerY,
      scaledW,
      scaledH,
      angle: 15,
      zonaPx,
      cmAncho: config.cmAncho,
      cmAlto: config.cmAlto,
      dpi: 280,
    });

    // ASSERT
    expect(geom).toEqual({
      posXPct: 50,
      posYPct: 50,
      anguloGrados: 15,
      anchoCm: 15,
      altoCm: 20,
      dpiCalculado: 280,
    });
  });
});
