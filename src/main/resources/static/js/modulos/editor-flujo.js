(function (root, factory) {
  'use strict';
  const escalas = root && root.EditorEscalas ? root.EditorEscalas : null;
  const api = factory(escalas);
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.EditorFlujo = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function (escalas) {
  'use strict';

  const DRAFT_STORAGE_KEY = 'mz_editor_draft';
  const DEFAULT_CATALOG_URL = '/catalogo-personalizado';

  const DESIGN_METADATA_KEYS = Object.freeze([
    'archivoClave',
    'archivoNombre',
    'disenoUrl',
    'contentType',
    'tamanoBytes',
    'previewStorageKey',
    'previewUrl',
    'cara',
    'archivoClaveFrente',
    'archivoNombreFrente',
    'disenoUrlFrente',
    'contentTypeFrente',
    'tamanoBytesFrente',
    'previewStorageKeyFrente',
    'previewUrlFrente',
    'archivoClaveEspalda',
    'archivoNombreEspalda',
    'disenoUrlEspalda',
    'contentTypeEspalda',
    'tamanoBytesEspalda',
    'previewStorageKeyEspalda',
    'previewUrlEspalda',
    'transformData',
    'transformDataFrente',
    'transformDataEspalda',
    'geometria',
    'geometriaFrente',
    'geometriaEspalda',
    'dpi',
    'dpiFrente',
    'dpiEspalda',
    'notas'
  ]);

  function redondear2(valor) {
    return Math.round(Number(valor) * 100) / 100;
  }

  function normalizarAnguloLocal(angulo) {
    if (escalas && typeof escalas.normalizarAngulo === 'function') {
      return escalas.normalizarAngulo(angulo);
    }
    const num = Number(angulo);
    if (!Number.isFinite(num)) return 0;
    let norm = ((Math.round(num) % 360) + 360) % 360;
    if (norm === 180 && num < 0) return -180;
    if (norm > 180) norm -= 360;
    return norm === 0 ? 0 : norm;
  }

  function calcularGeometriaNormalizada(params) {
    const p = params && typeof params === 'object' ? params : {};
    const zona = p.zonaPx && Number(p.zonaPx.width) > 0 && Number(p.zonaPx.height) > 0
      ? p.zonaPx
      : { left: 0, top: 0, width: 500, height: 500 };

    const cmAncho = Number(p.cmAncho) > 0 ? Number(p.cmAncho) : 30;
    const cmAlto = Number(p.cmAlto) > 0 ? Number(p.cmAlto) : 40;

    const rawPctX = ((Number(p.left) - Number(zona.left)) / Number(zona.width)) * 100;
    const rawPctY = ((Number(p.top) - Number(zona.top)) / Number(zona.height)) * 100;

    const posXPct = Number.isFinite(rawPctX) ? Math.min(100, Math.max(0, redondear2(rawPctX))) : 50;
    const posYPct = Number.isFinite(rawPctY) ? Math.min(100, Math.max(0, redondear2(rawPctY))) : 50;
    const anchoCm = Number.isFinite(Number(p.scaledW))
      ? Math.max(0, redondear2(cmAncho * (Number(p.scaledW) / Number(zona.width))))
      : 0;
    const altoCm = Number.isFinite(Number(p.scaledH))
      ? Math.max(0, redondear2(cmAlto * (Number(p.scaledH) / Number(zona.height))))
      : 0;

    return {
      posXPct: posXPct,
      posYPct: posYPct,
      anguloGrados: normalizarAnguloLocal(p.angle || 0),
      anchoCm: anchoCm,
      altoCm: altoCm,
      dpiCalculado: Math.max(0, Math.round(Number(p.dpi) || 0))
    };
  }

  function clonarUnidadSinPreviews(baseUnit) {
    const src = baseUnit && typeof baseUnit === 'object' ? baseUnit : {};
    const clone = {};

    DESIGN_METADATA_KEYS.forEach((key) => {
      if (Object.prototype.hasOwnProperty.call(src, key) && src[key] !== undefined) {
        const val = src[key];
        clone[key] = val && typeof val === 'object' ? Object.assign({}, val) : val;
      }
    });

    if (clone.notas === undefined) {
      clone.notas = '';
    }
    return clone;
  }

  function sincronizarUnidadesConDisenoCompartido(item) {
    if (!item || typeof item !== 'object') return [];
    const cantidad = Math.max(1, parseInt(item.cantidad, 10) || 1);
    item.cantidad = cantidad;

    const template = Array.isArray(item.unidades) && item.unidades[0]
      ? Object.assign({}, item.unidades[0])
      : { archivoClave: null, archivoNombre: null, notas: '' };

    item.unidades = Array.from({ length: cantidad }, (_, index) =>
      index === 0 ? template : clonarUnidadSinPreviews(template)
    );
    return item.unidades;
  }

  function crearBorradorEditor(config) {
    const c = config && typeof config === 'object' ? config : {};
    const cantidad = Math.max(1, parseInt(c.cantidad, 10) || 1);
    const idBase = c.productId != null ? String(c.productId) : 'item';

    const draft = {
      cartItemId: c.cartItemId || `${idBase}-${Date.now()}`,
      productId: c.productId != null ? Number(c.productId) : null,
      nombre: c.nombre || 'Prenda Personalizada',
      precioBase: c.precioBase != null ? Number(c.precioBase) : Number(c.precio || 0),
      precio: Number(c.precio || 0),
      precioListaUnitario: Number(c.precioListaUnitario != null ? c.precioListaUnitario : (c.precio || 0)),
      precioMayorista: c.precioMayorista != null ? Number(c.precioMayorista) : null,
      cantidadMinimaMayorista: c.cantidadMinimaMayorista != null && Number(c.cantidadMinimaMayorista) >= 1
        ? Number(c.cantidadMinimaMayorista)
        : null,
      icon: c.icon || (c.taza ? 'mug' : 'shirt'),
      foto: c.foto || null,
      cat: c.cat || 'insumo',
      tipo: c.tipo || 'FISICO_PERSONALIZADO',
      categoriaComercial: c.categoriaComercial || (c.taza ? 'TAZA' : 'TEXTIL'),
      tecnica: c.tecnica || 'SUBLIMACION',
      tarifaEstampadoId: c.tarifaEstampadoId != null ? Number(c.tarifaEstampadoId) : null,
      nombreEstampa: c.nombreEstampa || null,
      medidaCm: c.medidaCm || null,
      requiereDosCaras: Boolean(c.requiereDosCaras),
      insumoBaseId: c.insumoBaseId != null ? Number(c.insumoBaseId) : null,
      disponibleBajoProduccion: Boolean(c.disponibleBajoProduccion),
      remera: Boolean(c.remera),
      taza: Boolean(c.taza),
      cantidad: cantidad,
      talle: c.talle || null,
      color: c.color || null,
      notas: c.notas || '',
      origenUrl: c.origenUrl || DEFAULT_CATALOG_URL,
      unidades: Array.isArray(c.unidades) && c.unidades.length > 0
        ? c.unidades
        : [{ archivoClave: null, archivoNombre: null, notas: '' }]
    };

    sincronizarUnidadesConDisenoCompartido(draft);
    return draft;
  }

  function tieneDisenoEnCara(sideWs) {
    return Boolean(sideWs && (sideWs.file || sideWs.archivoClave));
  }

  function validarDisenoParaGuardar(params) {
    const p = params && typeof params === 'object' ? params : {};
    const ws = p.sideWorkspaces && typeof p.sideWorkspaces === 'object' ? p.sideWorkspaces : {};
    const hasFrente = tieneDisenoEnCara(ws.FRENTE);
    const hasEspalda = tieneDisenoEnCara(ws.ESPALDA);

    if (p.esRemera && p.requiereDosCaras) {
      if (!hasFrente) {
        return {
          valido: false,
          caraFaltante: 'FRENTE',
          mensaje: 'Para Frente + espalda debés subir una imagen en la cara Frente.'
        };
      }
      if (!hasEspalda) {
        return {
          valido: false,
          caraFaltante: 'ESPALDA',
          mensaje: 'Para Frente + espalda debés subir una imagen en la cara Espalda.'
        };
      }
      return { valido: true, caraFaltante: null, mensaje: '' };
    }

    if (p.esRemera) {
      if (!hasFrente && !hasEspalda) {
        return {
          valido: false,
          caraFaltante: 'FRENTE',
          mensaje: 'Debés subir una imagen en Frente o Espalda antes de guardar.'
        };
      }
      return { valido: true, caraFaltante: null, mensaje: '' };
    }

    if (!hasFrente) {
      return {
        valido: false,
        caraFaltante: 'FRENTE',
        mensaje: 'Debés subir una imagen para el diseño antes de guardar.'
      };
    }
    return { valido: true, caraFaltante: null, mensaje: '' };
  }

  function serializarTransform(transform) {
    if (!transform) return null;
    return typeof transform === 'string' ? transform : JSON.stringify(transform);
  }

  function aplicarWorkspaceCara(unit, ws, suffix) {
    const claveProp = `archivoClave${suffix}`;
    const nombreProp = `archivoNombre${suffix}`;
    const disenoUrlProp = `disenoUrl${suffix}`;
    const tipoProp = `contentType${suffix}`;
    const bytesProp = `tamanoBytes${suffix}`;
    const previewKeyProp = `previewStorageKey${suffix}`;
    const previewUrlProp = `previewUrl${suffix}`;
    const previewProp = `preview${suffix}`;
    const transformProp = `transformData${suffix}`;
    const geomProp = `geometria${suffix}`;
    const dpiProp = `dpi${suffix}`;

    if (ws && (ws.archivoClave || ws.disenoUrl || ws.preview || ws.transform || ws.geometria)) {
      unit[claveProp] = ws.archivoClave || null;
      unit[nombreProp] = ws.archivoNombre || null;
      unit[disenoUrlProp] = ws.disenoUrl || null;
      unit[tipoProp] = ws.contentType || null;
      unit[bytesProp] = ws.tamanoBytes != null ? Number(ws.tamanoBytes) : null;
      unit[previewKeyProp] = ws.previewStorageKey || null;
      unit[previewUrlProp] = ws.previewUrl || null;
      unit[previewProp] = ws.preview || null;
      unit[transformProp] = serializarTransform(ws.transform);
      unit[geomProp] = ws.geometria ? Object.assign({}, ws.geometria) : null;
      unit[dpiProp] = ws.dpi != null ? Number(ws.dpi) : null;
    } else {
      delete unit[claveProp];
      delete unit[nombreProp];
      delete unit[disenoUrlProp];
      delete unit[tipoProp];
      delete unit[bytesProp];
      delete unit[previewKeyProp];
      delete unit[previewUrlProp];
      delete unit[previewProp];
      delete unit[transformProp];
      delete unit[geomProp];
      delete unit[dpiProp];
    }
  }

  function confirmarBorradorEnCarrito(cartItems, item, sideWorkspaces, opts) {
    const o = opts && typeof opts === 'object' ? opts : {};
    const list = Array.isArray(cartItems) ? cartItems.slice() : [];
    const updatedItem = Object.assign({}, item);
    const unit0 = Object.assign({}, (Array.isArray(updatedItem.unidades) && updatedItem.unidades[0]) || {});
    const ws = sideWorkspaces && typeof sideWorkspaces === 'object' ? sideWorkspaces : {};

    if (o.esRemera) {
      aplicarWorkspaceCara(unit0, ws.FRENTE || null, 'Frente');
      aplicarWorkspaceCara(unit0, ws.ESPALDA || null, 'Espalda');
    } else {
      const wsUnica = ws.FRENTE || null;
      aplicarWorkspaceCara(unit0, wsUnica, '');
      if (wsUnica && (wsUnica.archivoClave || wsUnica.disenoUrl || wsUnica.preview || wsUnica.transform || wsUnica.geometria)) {
        unit0.cara = 'UNICA';
      } else {
        delete unit0.cara;
      }
    }

    updatedItem.unidades = [unit0];
    sincronizarUnidadesConDisenoCompartido(updatedItem);

    const existingIdx = list.findIndex((i) => i && i.cartItemId === updatedItem.cartItemId);
    if ((o.isEditMode && existingIdx >= 0) || existingIdx >= 0) {
      list[existingIdx] = updatedItem;
    } else {
      list.push(updatedItem);
    }

    return list;
  }

  function esEstampaDobleCaraLocal(tarifa) {
    if (escalas && typeof escalas.isDobleCaraTarifa === 'function') {
      return escalas.isDobleCaraTarifa(tarifa);
    }
    if (!tarifa || !tarifa.nombreEstampa) return false;
    const norm = String(tarifa.nombreEstampa).toLowerCase();
    return norm.includes('frente') && norm.includes('espalda');
  }

  function calcularDesglosePrecioEditor(item, tarifa, precioBajadaPlanchaGlobal) {
    const it = item && typeof item === 'object' ? item : {};
    const esTaza = Boolean(
      it.categoriaComercial === 'TAZA'
      || it.taza === true
      || (!it.remera && String(it.nombre || '').toLowerCase().includes('taza'))
    );
    const esRemera = Boolean(
      !esTaza && (
        it.categoriaComercial === 'TEXTIL'
        || it.remera === true
        || String(it.nombre || '').toLowerCase().includes('remera')
      )
    );

    const precioBaseRaw = it.precioBase != null && Number.isFinite(Number(it.precioBase))
      ? Number(it.precioBase)
      : (it.precio != null && Number.isFinite(Number(it.precio)) && !tarifa ? Number(it.precio) : 0);
    const precioBase = Math.max(0, precioBaseRaw);

    const tieneTarifa = Boolean(tarifa && tarifa.precioTramo1 != null && Number.isFinite(Number(tarifa.precioTramo1)));
    const precioDiseno = tieneTarifa ? Math.max(0, Number(tarifa.precioTramo1)) : 0;

    const aplicaBajadaPlancha = Boolean(esRemera && tieneTarifa);
    const esDobleCara = Boolean(aplicaBajadaPlancha && esEstampaDobleCaraLocal(tarifa));
    const factorBajadaPlancha = aplicaBajadaPlancha ? (esDobleCara ? 1.5 : 1) : 0;
    const bajadaGlobalRaw = precioBajadaPlanchaGlobal != null ? Number(precioBajadaPlanchaGlobal) : 0;
    const bajadaGlobal = Number.isFinite(bajadaGlobalRaw) && bajadaGlobalRaw > 0 ? bajadaGlobalRaw : 0;
    const precioBajadaPlancha = aplicaBajadaPlancha ? redondear2(bajadaGlobal * factorBajadaPlancha) : 0;
    const precioTotal = redondear2(precioBase + precioDiseno + precioBajadaPlancha);

    const etiquetaBase = esTaza
      ? 'Precio de la taza'
      : (esRemera ? 'Precio de la prenda' : 'Precio del producto');

    const nombreTarifa = tarifa && tarifa.nombreEstampa ? String(tarifa.nombreEstampa).trim() : '';
    const etiquetaDiseno = nombreTarifa
      ? `Diseño (${nombreTarifa})`
      : 'Diseño según tarifa';
    const etiquetaBajadaPlancha = esDobleCara
      ? 'Bajada de plancha (1,5×)'
      : 'Bajada de plancha';

    return {
      precioBase: precioBase,
      precioDiseno: precioDiseno,
      precioBajadaPlancha: precioBajadaPlancha,
      factorBajadaPlancha: factorBajadaPlancha,
      aplicaBajadaPlancha: aplicaBajadaPlancha,
      precioTotal: precioTotal,
      tieneDesglose: Boolean(tieneTarifa && precioBase > 0),
      etiquetaBase: etiquetaBase,
      etiquetaDiseno: etiquetaDiseno,
      etiquetaBajadaPlancha: etiquetaBajadaPlancha,
      nombreTarifa: nombreTarifa || null
    };
  }

  return {
    DRAFT_STORAGE_KEY: DRAFT_STORAGE_KEY,
    DEFAULT_CATALOG_URL: DEFAULT_CATALOG_URL,
    calcularGeometriaNormalizada: calcularGeometriaNormalizada,
    clonarUnidadSinPreviews: clonarUnidadSinPreviews,
    sincronizarUnidadesConDisenoCompartido: sincronizarUnidadesConDisenoCompartido,
    crearBorradorEditor: crearBorradorEditor,
    validarDisenoParaGuardar: validarDisenoParaGuardar,
    confirmarBorradorEnCarrito: confirmarBorradorEnCarrito,
    calcularDesglosePrecioEditor: calcularDesglosePrecioEditor
  };
});
