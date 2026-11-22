(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.EditorEscalas = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const LOGICAL_CANVAS_SIZE = 500;
  const MOCKUP_BASE_SIZE = 1024;
  const MOCKUP_SCALE = LOGICAL_CANVAS_SIZE / MOCKUP_BASE_SIZE;

  const MOCKUPS_CONFIG = Object.freeze({
    TAZA: Object.freeze({
      imagen: '/img/mockups/mug_isolated_on_background.jpg',
      zona: Object.freeze({ x: 310, y: 310, w: 330, h: 380 }),
      cmAncho: 20,
      cmAlto: 9.5
    }),
    REMERA_FRENTE: Object.freeze({
      imagen: '/img/mockups/remera.jpg',
      zona: Object.freeze({ x: 300, y: 240, w: 424, h: 520 }),
      cmAncho: 30,
      cmAlto: 40
    }),
    REMERA_ESPALDA: Object.freeze({
      imagen: '/img/mockups/remera_espalda.jpg',
      zona: Object.freeze({ x: 300, y: 220, w: 424, h: 540 }),
      cmAncho: 30,
      cmAlto: 40
    })
  });

  const CONTROLES_SOLO_ROTACION = Object.freeze({
    tl: false,
    tr: false,
    bl: false,
    br: false,
    ml: false,
    mr: false,
    mt: false,
    mb: false,
    mtr: true
  });

  function redondear2(valor) {
    return Math.round(valor * 100) / 100;
  }

  function isDobleCaraTarifa(tarifa) {
    if (!tarifa || !tarifa.nombreEstampa) return false;
    const norm = String(tarifa.nombreEstampa).toLowerCase();
    return norm.includes('frente') && norm.includes('espalda');
  }

  function parsearMedidaCm(medidaCmStr, areaAnchoCm, areaAltoCm) {
    const areaW = Number(areaAnchoCm) > 0 ? Number(areaAnchoCm) : 30;
    const areaH = Number(areaAltoCm) > 0 ? Number(areaAltoCm) : 40;
    const raw = String(medidaCmStr || '').trim().toLowerCase();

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
      altoCm: redondear2(Math.min(h, areaH))
    };
  }

  function calcularEscalaBloqueadaPorTarifa(imgW, imgH, tarifa, configZona, mockupScale) {
    const w = Number(imgW);
    const h = Number(imgH);
    const scaleFactor = Number(mockupScale) > 0 ? Number(mockupScale) : MOCKUP_SCALE;

    if (!Number.isFinite(w) || w <= 0 || !Number.isFinite(h) || h <= 0 || !configZona || !configZona.zona) {
      return {
        scaleLocked: 1,
        boxWpx: 0,
        boxHpx: 0,
        anchoObjetivoCm: 0,
        altoObjetivoCm: 0
      };
    }

    const areaW = Number(configZona.cmAncho) > 0 ? Number(configZona.cmAncho) : 30;
    const areaH = Number(configZona.cmAlto) > 0 ? Number(configZona.cmAlto) : 40;
    const zonaWpx = configZona.zona.w * scaleFactor;
    const zonaHpx = configZona.zona.h * scaleFactor;

    const objetivo = tarifa
      ? parsearMedidaCm(tarifa.medidaCm, areaW, areaH)
      : { anchoCm: redondear2(areaW * 0.85), altoCm: redondear2(areaH * 0.85) };

    const boxWpx = zonaWpx * (objetivo.anchoCm / areaW);
    const boxHpx = zonaHpx * (objetivo.altoCm / areaH);
    const scaleLocked = Math.min(boxWpx / w, boxHpx / h);

    return {
      scaleLocked: scaleLocked,
      boxWpx: boxWpx,
      boxHpx: boxHpx,
      anchoObjetivoCm: objetivo.anchoCm,
      altoObjetivoCm: objetivo.altoCm
    };
  }

  function crearOpcionesBloqueoEscala(scaleLocked) {
    const scale = Number.isFinite(Number(scaleLocked)) && Number(scaleLocked) > 0 ? Number(scaleLocked) : 1;
    return {
      scaleX: scale,
      scaleY: scale,
      lockScalingX: true,
      lockScalingY: true,
      lockUniScaling: true,
      lockSkewingX: true,
      lockSkewingY: true,
      lockScalingFlip: true,
      originX: 'center',
      originY: 'center'
    };
  }

  function limitarPosicionEnZona(left, top, scaledW, scaledH, angleDeg, zonaPx) {
    if (!zonaPx) {
      return { left: Number(left) || 0, top: Number(top) || 0 };
    }

    const rad = ((Number(angleDeg) || 0) * Math.PI) / 180;
    const cos = Math.abs(Math.cos(rad));
    const sin = Math.abs(Math.sin(rad));
    const objW = Math.max(0, Number(scaledW) || 0);
    const objH = Math.max(0, Number(scaledH) || 0);

    const halfW = ((objW * cos) + (objH * sin)) / 2;
    const halfH = ((objW * sin) + (objH * cos)) / 2;

    const minX = zonaPx.left + halfW;
    const maxX = zonaPx.left + zonaPx.width - halfW;
    const minY = zonaPx.top + halfH;
    const maxY = zonaPx.top + zonaPx.height - halfH;

    const clampedLeft = minX > maxX
      ? zonaPx.left + (zonaPx.width / 2)
      : Math.min(maxX, Math.max(minX, Number(left) || 0));

    const clampedTop = minY > maxY
      ? zonaPx.top + (zonaPx.height / 2)
      : Math.min(maxY, Math.max(minY, Number(top) || 0));

    return {
      left: clampedLeft,
      top: clampedTop
    };
  }

  function normalizarAngulo(angulo) {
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

  function calcularDpiFisico(originalW, scaledW, zonaWpx, areaAnchoCm) {
    const orig = Number(originalW);
    const scaled = Number(scaledW);
    const zW = Number(zonaWpx);
    const areaCm = Number(areaAnchoCm);

    if (!Number.isFinite(orig) || orig <= 0 || !Number.isFinite(scaled) || scaled <= 0
      || !Number.isFinite(zW) || zW <= 0 || !Number.isFinite(areaCm) || areaCm <= 0) {
      return 0;
    }

    const actualWidthCm = areaCm * (scaled / zW);
    const actualWidthInches = actualWidthCm / 2.54;
    if (actualWidthInches <= 0) return 0;

    return Math.round(orig / actualWidthInches);
  }

  function clasificarCalidadDpi(dpi) {
    const valor = Number(dpi) || 0;
    if (valor < 120) {
      return {
        clase: 'baja',
        texto: `⚠️ Calidad baja (${valor} DPI) - Puede verse pixelado en la impresión`
      };
    }
    if (valor < 250) {
      return {
        clase: 'buena',
        texto: `👍 Calidad buena (${valor} DPI)`
      };
    }
    return {
      clase: 'excelente',
      texto: `✨ Calidad excelente (${valor} DPI)`
    };
  }

  function calcularDesplazamientoTeclado(key, shiftKey) {
    const step = shiftKey ? 10 : 2;
    switch (key) {
      case 'ArrowUp':
        return { dx: 0, dy: -step };
      case 'ArrowDown':
        return { dx: 0, dy: step };
      case 'ArrowLeft':
        return { dx: -step, dy: 0 };
      case 'ArrowRight':
        return { dx: step, dy: 0 };
      default:
        return null;
    }
  }

  function obtenerConfigControlesCanvas(isCoarsePointer) {
    if (Boolean(isCoarsePointer)) {
      return {
        cornerSize: 18,
        touchCornerSize: 36,
        padding: 14,
        rotatingPointOffset: 44
      };
    }
    return {
      cornerSize: 12,
      touchCornerSize: 28,
      padding: 10,
      rotatingPointOffset: 36
    };
  }

  return {
    LOGICAL_CANVAS_SIZE: LOGICAL_CANVAS_SIZE,
    MOCKUP_BASE_SIZE: MOCKUP_BASE_SIZE,
    MOCKUP_SCALE: MOCKUP_SCALE,
    MOCKUPS_CONFIG: MOCKUPS_CONFIG,
    CONTROLES_SOLO_ROTACION: CONTROLES_SOLO_ROTACION,
    isDobleCaraTarifa: isDobleCaraTarifa,
    parsearMedidaCm: parsearMedidaCm,
    calcularEscalaBloqueadaPorTarifa: calcularEscalaBloqueadaPorTarifa,
    crearOpcionesBloqueoEscala: crearOpcionesBloqueoEscala,
    limitarPosicionEnZona: limitarPosicionEnZona,
    normalizarAngulo: normalizarAngulo,
    calcularDpiFisico: calcularDpiFisico,
    clasificarCalidadDpi: clasificarCalidadDpi,
    calcularDesplazamientoTeclado: calcularDesplazamientoTeclado,
    obtenerConfigControlesCanvas: obtenerConfigControlesCanvas
  };
});
