import type { TarifaPublicaDto } from '@/api/types';

export const LOGICAL_CANVAS_SIZE = 500;
export const MOCKUP_BASE_SIZE = 1024;
export const MOCKUP_SCALE = LOGICAL_CANVAS_SIZE / MOCKUP_BASE_SIZE;

export type MockupKey = 'TAZA' | 'REMERA_FRENTE' | 'REMERA_ESPALDA';

export interface MockupZoneRect {
  readonly x: number;
  readonly y: number;
  readonly w: number;
  readonly h: number;
}

export interface MockupConfig {
  readonly key: MockupKey;
  readonly zona: MockupZoneRect;
  readonly cmAncho: number;
  readonly cmAlto: number;
}

export interface ZonaPx {
  left: number;
  top: number;
  width: number;
  height: number;
}

export interface EscalaBloqueadaResult {
  scaleLocked: number;
  boxWpx: number;
  boxHpx: number;
  anchoObjetivoCm: number;
  altoObjetivoCm: number;
}

export interface DpiCalidadResult {
  clase: 'baja' | 'buena' | 'excelente';
  texto: string;
}

export interface GeometriaNormalizada {
  posXPct: number;
  posYPct: number;
  anguloGrados: number;
  anchoCm: number;
  altoCm: number;
  dpiCalculado: number;
}

export const MOCKUPS_CONFIG: Record<MockupKey, MockupConfig> = {
  TAZA: {
    key: 'TAZA',
    zona: { x: 310, y: 310, w: 330, h: 380 },
    cmAncho: 20,
    cmAlto: 9.5,
  },
  REMERA_FRENTE: {
    key: 'REMERA_FRENTE',
    zona: { x: 300, y: 240, w: 424, h: 520 },
    cmAncho: 30,
    cmAlto: 40,
  },
  REMERA_ESPALDA: {
    key: 'REMERA_ESPALDA',
    zona: { x: 300, y: 220, w: 424, h: 540 },
    cmAncho: 30,
    cmAlto: 40,
  },
};

function redondear2(valor: number): number {
  return Math.round(valor * 100) / 100;
}

export function isDobleCaraTarifa(tarifa?: Pick<TarifaPublicaDto, 'nombreEstampa'> | null): boolean {
  if (!tarifa?.nombreEstampa) return false;
  const norm = String(tarifa.nombreEstampa).toLowerCase();
  return norm.includes('frente') && norm.includes('espalda');
}

export function obtenerZonaPx(config: MockupConfig, canvasSizePx: number): ZonaPx {
  const scale = canvasSizePx > 0 ? canvasSizePx / MOCKUP_BASE_SIZE : MOCKUP_SCALE;
  return {
    left: config.zona.x * scale,
    top: config.zona.y * scale,
    width: config.zona.w * scale,
    height: config.zona.h * scale,
  };
}

export function parsearMedidaCm(
  medidaCmStr: string | null | undefined,
  areaAnchoCm: number,
  areaAltoCm: number
): { anchoCm: number; altoCm: number } {
  const areaW = Number(areaAnchoCm) > 0 ? Number(areaAnchoCm) : 30;
  const areaH = Number(areaAltoCm) > 0 ? Number(areaAltoCm) : 40;
  const raw = String(medidaCmStr ?? '').trim().toLowerCase();

  let w = 10;
  let h = 10;

  const match = raw.match(/^(?:\d+\s*x\s+)?(\d+(?:[.,]\d+)?)\s*x\s*(\d+(?:[.,]\d+)?)/i);
  if (match) {
    w = parseFloat(match[1].replace(',', '.'));
    h = parseFloat(match[2].replace(',', '.'));
  } else if (raw.includes('a4')) {
    w = 21;
    h = 29.7;
  } else if (raw.includes('1m') || raw.includes('metro')) {
    w = areaW;
    h = areaH;
  }

  if (!Number.isFinite(w) || w <= 0) w = 10;
  if (!Number.isFinite(h) || h <= 0) h = 10;

  return {
    anchoCm: redondear2(Math.min(w, areaW)),
    altoCm: redondear2(Math.min(h, areaH)),
  };
}

export function calcularEscalaBloqueadaPorTarifa(
  imgW: number,
  imgH: number,
  tarifa: Pick<TarifaPublicaDto, 'medidaCm'> | null | undefined,
  configZona: MockupConfig,
  canvasSizePx: number = LOGICAL_CANVAS_SIZE
): EscalaBloqueadaResult {
  const w = Number(imgW);
  const h = Number(imgH);
  const scaleFactor = canvasSizePx > 0 ? canvasSizePx / MOCKUP_BASE_SIZE : MOCKUP_SCALE;

  if (!Number.isFinite(w) || w <= 0 || !Number.isFinite(h) || h <= 0) {
    return {
      scaleLocked: 1,
      boxWpx: 0,
      boxHpx: 0,
      anchoObjetivoCm: 0,
      altoObjetivoCm: 0,
    };
  }

  const areaW = configZona.cmAncho > 0 ? configZona.cmAncho : 30;
  const areaH = configZona.cmAlto > 0 ? configZona.cmAlto : 40;
  const zonaWpx = configZona.zona.w * scaleFactor;
  const zonaHpx = configZona.zona.h * scaleFactor;

  const objetivo = tarifa
    ? parsearMedidaCm(tarifa.medidaCm, areaW, areaH)
    : { anchoCm: redondear2(areaW * 0.85), altoCm: redondear2(areaH * 0.85) };

  const boxWpx = zonaWpx * (objetivo.anchoCm / areaW);
  const boxHpx = zonaHpx * (objetivo.altoCm / areaH);
  const scaleLocked = Math.min(boxWpx / w, boxHpx / h);

  return {
    scaleLocked,
    boxWpx,
    boxHpx,
    anchoObjetivoCm: objetivo.anchoCm,
    altoObjetivoCm: objetivo.altoCm,
  };
}

export function limitarPosicionEnZona(
  left: number,
  top: number,
  scaledW: number,
  scaledH: number,
  angleDeg: number,
  zonaPx: ZonaPx
): { left: number; top: number } {
  const rad = ((Number(angleDeg) || 0) * Math.PI) / 180;
  const cos = Math.abs(Math.cos(rad));
  const sin = Math.abs(Math.sin(rad));
  const objW = Math.max(0, Number(scaledW) || 0);
  const objH = Math.max(0, Number(scaledH) || 0);

  const halfW = (objW * cos + objH * sin) / 2;
  const halfH = (objW * sin + objH * cos) / 2;

  const minX = zonaPx.left + halfW;
  const maxX = zonaPx.left + zonaPx.width - halfW;
  const minY = zonaPx.top + halfH;
  const maxY = zonaPx.top + zonaPx.height - halfH;

  const clampedLeft =
    minX > maxX
      ? zonaPx.left + zonaPx.width / 2
      : Math.min(maxX, Math.max(minX, Number(left) || 0));

  const clampedTop =
    minY > maxY
      ? zonaPx.top + zonaPx.height / 2
      : Math.min(maxY, Math.max(minY, Number(top) || 0));

  return {
    left: clampedLeft,
    top: clampedTop,
  };
}

export function normalizarAngulo(angulo: number): number {
  const num = Number(angulo);
  if (!Number.isFinite(num)) return 0;

  let norm = ((Math.round(num) % 360) + 360) % 360;
  if (norm === 180 && num < 0) {
    return -180;
  }
  if (norm > 180) {
    norm -= 360;
  }
  return norm === 0 ? 0 : norm;
}

export function calcularDpiFisico(
  originalW: number,
  scaledW: number,
  zonaWpx: number,
  areaAnchoCm: number
): number {
  const orig = Number(originalW);
  const scaled = Number(scaledW);
  const zW = Number(zonaWpx);
  const areaCm = Number(areaAnchoCm);

  if (
    !Number.isFinite(orig) ||
    orig <= 0 ||
    !Number.isFinite(scaled) ||
    scaled <= 0 ||
    !Number.isFinite(zW) ||
    zW <= 0 ||
    !Number.isFinite(areaCm) ||
    areaCm <= 0
  ) {
    return 0;
  }

  const actualWidthCm = areaCm * (scaled / zW);
  const actualWidthInches = actualWidthCm / 2.54;
  if (actualWidthInches <= 0) return 0;

  return Math.round(orig / actualWidthInches);
}

export function clasificarCalidadDpi(dpi: number): DpiCalidadResult {
  const valor = Number(dpi) || 0;
  if (valor < 120) {
    return {
      clase: 'baja',
      texto: `Calidad baja (${valor} DPI) — Puede pixelarse al imprimir`,
    };
  }
  if (valor < 250) {
    return {
      clase: 'buena',
      texto: `Calidad buena (${valor} DPI)`,
    };
  }
  return {
    clase: 'excelente',
    texto: `Calidad excelente (${valor} DPI)`,
  };
}

export function calcularGeometriaNormalizada(params: {
  left: number;
  top: number;
  scaledW: number;
  scaledH: number;
  angle: number;
  zonaPx: ZonaPx;
  cmAncho: number;
  cmAlto: number;
  dpi: number;
}): GeometriaNormalizada {
  const zona =
    params.zonaPx.width > 0 && params.zonaPx.height > 0
      ? params.zonaPx
      : { left: 0, top: 0, width: LOGICAL_CANVAS_SIZE, height: LOGICAL_CANVAS_SIZE };
  const cmAncho = params.cmAncho > 0 ? params.cmAncho : 30;
  const cmAlto = params.cmAlto > 0 ? params.cmAlto : 40;

  const rawPctX = ((params.left - zona.left) / zona.width) * 100;
  const rawPctY = ((params.top - zona.top) / zona.height) * 100;

  const posXPct = Number.isFinite(rawPctX) ? Math.min(100, Math.max(0, redondear2(rawPctX))) : 50;
  const posYPct = Number.isFinite(rawPctY) ? Math.min(100, Math.max(0, redondear2(rawPctY))) : 50;
  const anchoCm = Number.isFinite(params.scaledW)
    ? Math.max(0.1, redondear2(cmAncho * (params.scaledW / zona.width)))
    : 0.1;
  const altoCm = Number.isFinite(params.scaledH)
    ? Math.max(0.1, redondear2(cmAlto * (params.scaledH / zona.height)))
    : 0.1;

  return {
    posXPct,
    posYPct,
    anguloGrados: normalizarAngulo(params.angle || 0),
    anchoCm,
    altoCm,
    dpiCalculado: Math.min(10000, Math.max(0, Math.round(params.dpi || 0))),
  };
}
