document.addEventListener('DOMContentLoaded', () => {
  'use strict';

  const escalas = window.EditorEscalas;
  const flujo = window.EditorFlujo;
  if (!escalas) return;

  const LOGICAL_CANVAS_SIZE = escalas.LOGICAL_CANVAS_SIZE;
  const MOCKUP_SCALE = escalas.MOCKUP_SCALE;
  const MOCKUPS_CONFIG = escalas.MOCKUPS_CONFIG;
  const DRAFT_KEY = flujo ? flujo.DRAFT_STORAGE_KEY : 'mz_editor_draft';

  let canvas = null;
  let zonaVisual = null;
  let currentImage = null;
  let currentConfig = null;
  let currentArchivoClave = null;
  let currentArchivoNombre = null;
  let currentDisenoUrl = null;
  let currentContentType = null;
  let currentTamanoBytes = null;
  let currentDataUrl = null;
  let currentFile = null;
  let editorLoadSeq = 0;
  let availableTarifas = [];
  let currentTarifa = null;
  let currentPrecioBajadaPlancha = 0;
  let currentEditorItem = null;
  let isEsTazaActual = false;
  let avisoLimiteTazaMostrado = false;
  let a11yTimerId = null;

  const canvasStage = document.getElementById('editorCanvasStage');
  const a11yStatusEl = document.getElementById('editorA11yStatus');
  const btnCerrar = document.getElementById('btnCerrarEditor');
  const btnGuardarCarrito = document.getElementById('btnGuardarEIrAlCarrito');
  const btnGuardarSeguir = document.getElementById('btnGuardarYSeguir');
  const editorStatusMsg = document.getElementById('editorStatusMsg');
  const btnCentrar = document.getElementById('btnCentrar');
  const btnRotarIzq = document.getElementById('btnRotarIzq');
  const btnRotarDer = document.getElementById('btnRotarDer');
  const btnResetRotacion = document.getElementById('btnResetRotacion');
  const inputAngulo = document.getElementById('inputAnguloRotacion');
  const outputAnguloValor = document.getElementById('editorAnguloValor');
  const btnEliminar = document.getElementById('btnEliminar');
  const inputFile = document.getElementById('editorFileInput');
  const qualityBadge = document.getElementById('qualityBadge');
  const opcionesMultiples = document.getElementById('editorOpcionesMultiples');
  const tarifaGroup = document.getElementById('editorTarifaGroup');
  const tarifaLabelEl = document.getElementById('editorTarifaLabel');
  const tarifaSelect = document.getElementById('editorTarifaSelect');
  const tarifaHintEl = document.getElementById('editorTarifaHint');
  const dimensionesBadge = document.getElementById('editorDimensionesFisicasBadge');
  const productPriceEl = document.getElementById('editorProductPrice');
  const productPriceBreakdownEl = document.getElementById('editorProductPriceBreakdown');

  function formatPrecio(valor) {
    if (valor == null || Number.isNaN(Number(valor))) return '';
    return typeof window.money === 'function' ? window.money(valor) : `$${valor}`;
  }

  function calcularDesgloseActual() {
    if (flujo && typeof flujo.calcularDesglosePrecioEditor === 'function') {
      return flujo.calcularDesglosePrecioEditor(currentEditorItem, currentTarifa, currentPrecioBajadaPlancha);
    }
    const base = currentEditorItem && currentEditorItem.precioBase != null
      ? Number(currentEditorItem.precioBase)
      : (currentEditorItem && currentEditorItem.precio != null && !currentTarifa ? Number(currentEditorItem.precio) : 0);
    const diseno = currentTarifa && currentTarifa.precioTramo1 != null ? Number(currentTarifa.precioTramo1) : 0;
    const aplicaBajada = Boolean(!isEsTazaActual && currentTarifa && currentTarifa.precioTramo1 != null);
    const esDobleCara = Boolean(aplicaBajada && escalas && typeof escalas.isDobleCaraTarifa === 'function' && escalas.isDobleCaraTarifa(currentTarifa));
    const bajada = aplicaBajada && Number.isFinite(Number(currentPrecioBajadaPlancha)) && Number(currentPrecioBajadaPlancha) > 0
      ? Math.round(Number(currentPrecioBajadaPlancha) * (esDobleCara ? 1.5 : 1) * 100) / 100
      : 0;
    const total = base > 0 || diseno > 0 || bajada > 0
      ? base + diseno + bajada
      : (currentEditorItem && currentEditorItem.precio != null ? Number(currentEditorItem.precio) : 0);
    return {
      precioBase: base,
      precioDiseno: diseno,
      precioBajadaPlancha: bajada,
      aplicaBajadaPlancha: aplicaBajada,
      precioTotal: total,
      tieneDesglose: Boolean(base > 0 && currentTarifa && currentTarifa.precioTramo1 != null),
      etiquetaBase: isEsTazaActual ? 'Precio de la taza' : 'Precio de la prenda',
      etiquetaDiseno: currentTarifa && currentTarifa.nombreEstampa
        ? `Diseño (${currentTarifa.nombreEstampa})`
        : 'Diseño según tarifa',
      etiquetaBajadaPlancha: esDobleCara ? 'Bajada de plancha (1,5×)' : 'Bajada de plancha'
    };
  }

  function renderResumenPrecioEditor() {
    const desglose = calcularDesgloseActual();
    if (productPriceEl) {
      productPriceEl.textContent = desglose.precioTotal > 0 ? formatPrecio(desglose.precioTotal) : '';
    }
    if (!productPriceBreakdownEl) return;

    productPriceBreakdownEl.replaceChildren();
    if (!desglose.tieneDesglose) {
      productPriceBreakdownEl.hidden = true;
      return;
    }

    const agregarFilaDesglose = (etiqueta, monto) => {
      const row = document.createElement('div');
      row.className = 'editor-price-breakdown__row';

      const dt = document.createElement('dt');
      dt.className = 'editor-price-breakdown__label';
      dt.textContent = etiqueta;

      const dd = document.createElement('dd');
      dd.className = 'editor-price-breakdown__value';
      dd.textContent = formatPrecio(monto);

      row.append(dt, dd);
      productPriceBreakdownEl.appendChild(row);
    };

    agregarFilaDesglose(desglose.etiquetaBase, desglose.precioBase);
    agregarFilaDesglose(`+ ${desglose.etiquetaDiseno}`, desglose.precioDiseno);
    if (desglose.aplicaBajadaPlancha) {
      agregarFilaDesglose(`+ ${desglose.etiquetaBajadaPlancha || 'Bajada de plancha'}`, desglose.precioBajadaPlancha);
    }
    productPriceBreakdownEl.hidden = false;
  }

  function mostrarEstadoEditor(mensaje, tipo) {
    if (!editorStatusMsg) return;
    editorStatusMsg.textContent = mensaje || '';
    editorStatusMsg.className = 'editor-status-msg' + (tipo ? ` is-${tipo}` : '');
  }

  function esPunteroTactil() {
    const coarseMatch = typeof window.matchMedia === 'function'
      && window.matchMedia('(pointer: coarse)').matches;
    const hasTouch = 'ontouchstart' in window
      || (typeof navigator !== 'undefined' && navigator.maxTouchPoints > 0);
    return Boolean(coarseMatch || hasTouch);
  }

  function anunciarCambioAccesible(mensaje) {
    if (!a11yStatusEl || !mensaje) return;
    if (a11yTimerId) {
      window.clearTimeout(a11yTimerId);
    }
    a11yTimerId = window.setTimeout(() => {
      a11yStatusEl.textContent = mensaje;
    }, 180);
  }

  function aplicarEstiloControlesCanvas() {
    if (typeof escalas.obtenerConfigControlesCanvas !== 'function') return;
    const cfg = escalas.obtenerConfigControlesCanvas(esPunteroTactil());
    if (typeof fabric !== 'undefined' && fabric.Object && fabric.Object.prototype) {
      fabric.Object.prototype.set({
        transparentCorners: false,
        cornerColor: '#0E5A6B',
        cornerStrokeColor: '#0E5A6B',
        borderColor: '#0E5A6B',
        cornerSize: cfg.cornerSize,
        touchCornerSize: cfg.touchCornerSize,
        padding: cfg.padding,
        rotatingPointOffset: cfg.rotatingPointOffset,
        cornerStyle: 'circle'
      });
    }
    if (currentImage) {
      currentImage.set({
        cornerSize: cfg.cornerSize,
        touchCornerSize: cfg.touchCornerSize,
        padding: cfg.padding,
        rotatingPointOffset: cfg.rotatingPointOffset
      });
      currentImage.setCoords();
      if (canvas) canvas.renderAll();
    }
  }

  function obtenerZonaPxActual() {
    if (!currentConfig || !currentConfig.zona) {
      return { left: 0, top: 0, width: LOGICAL_CANVAS_SIZE, height: LOGICAL_CANVAS_SIZE };
    }
    return {
      left: currentConfig.zona.x * MOCKUP_SCALE,
      top: currentConfig.zona.y * MOCKUP_SCALE,
      width: currentConfig.zona.w * MOCKUP_SCALE,
      height: currentConfig.zona.h * MOCKUP_SCALE
    };
  }

  function sincronizarSliderRotacion(angulo) {
    const norm = escalas.normalizarAngulo(angulo);
    if (inputAngulo) {
      inputAngulo.value = String(norm);
      inputAngulo.setAttribute('aria-valuetext', `${norm}°`);
      inputAngulo.style.setProperty('--attr-min', inputAngulo.min || '-180');
      inputAngulo.style.setProperty('--attr-max', inputAngulo.max || '180');
      inputAngulo.style.setProperty('--control-value', String(norm));
    }
    if (outputAnguloValor) {
      outputAnguloValor.textContent = `${norm}°`;
    }
    return norm;
  }

  function acotarObjetoEnZona(target) {
    if (!target || !currentConfig) return;
    const zonaPx = obtenerZonaPxActual();
    const pos = escalas.limitarPosicionEnZona(
      target.left,
      target.top,
      target.getScaledWidth(),
      target.getScaledHeight(),
      target.angle || 0,
      zonaPx
    );
    const excedeZona = Math.abs(Number(target.left) - pos.left) > 1
      || Math.abs(Number(target.top) - pos.top) > 1;
    if (isEsTazaActual && excedeZona && !avisoLimiteTazaMostrado) {
      avisoLimiteTazaMostrado = true;
      const mensaje = 'El diseño excede el área Envolvente (20 × 9,5 cm); se ajustó al límite imprimible de la taza.';
      mostrarEstadoEditor(mensaje, 'info');
      if (typeof anunciarCambioAccesible === 'function') {
        anunciarCambioAccesible(mensaje);
      }
    }
    target.set({ left: pos.left, top: pos.top });
    target.setCoords();
  }

  function obtenerResumenPosicionActual() {
    if (!currentImage || !currentConfig) return '';
    const zonaPx = obtenerZonaPxActual();
    const xPct = zonaPx.width > 0 ? Math.round(((currentImage.left - zonaPx.left) / zonaPx.width) * 100) : 50;
    const yPct = zonaPx.height > 0 ? Math.round(((currentImage.top - zonaPx.top) / zonaPx.height) * 100) : 50;
    return `Estampa ubicada en ${Math.max(0, Math.min(100, xPct))}% horizontal y ${Math.max(0, Math.min(100, yPct))}% vertical.`;
  }

  function centrarImagenEnZona() {
    if (!currentImage || !currentConfig || !canvas) return;
    const zonaPx = obtenerZonaPxActual();
    currentImage.set({
      left: zonaPx.left + (zonaPx.width / 2),
      top: zonaPx.top + (zonaPx.height / 2)
    });
    currentImage.setCoords();
    canvas.renderAll();
    window.hasUnsavedChanges = true;
    anunciarCambioAccesible('Estampa centrada en el área imprimible.');
  }

  function ajustarCanvasResponsive() {
    if (!canvas) return;
    const container = document.querySelector('.editor-canvas-container') || document.querySelector('.canvas-wrapper');
    const helpEl = document.getElementById('editorCanvasHelp');
    const helpReserve = helpEl ? helpEl.offsetHeight + 16 : 0;
    const rawWidth = container && container.clientWidth ? container.clientWidth - 32 : (window.innerWidth || LOGICAL_CANVAS_SIZE);
    const rawHeight = container && container.clientHeight ? container.clientHeight - 32 - helpReserve : rawWidth;
    const available = Math.min(rawWidth, rawHeight > 0 ? rawHeight : rawWidth);
    const targetSize = Math.max(240, Math.min(LOGICAL_CANVAS_SIZE, available));

    if (typeof canvas.setDimensions === 'function') {
      canvas.setDimensions(
        { width: `${targetSize}px`, height: `${targetSize}px` },
        { cssOnly: true }
      );
    }
  }

  function initCanvas() {
    if (!canvas && document.getElementById('editorCanvas')) {
      canvas = new fabric.Canvas('editorCanvas', {
        width: LOGICAL_CANVAS_SIZE,
        height: LOGICAL_CANVAS_SIZE,
        preserveObjectStacking: true
      });

      aplicarEstiloControlesCanvas();
      if (typeof window.matchMedia === 'function') {
        const coarseMq = window.matchMedia('(pointer: coarse)');
        if (typeof coarseMq.addEventListener === 'function') {
          coarseMq.addEventListener('change', aplicarEstiloControlesCanvas);
        }
      }

      canvas.on('object:moving', (e) => {
        if (e && e.target) {
          acotarObjetoEnZona(e.target);
        }
        window.hasUnsavedChanges = true;
      });

      canvas.on('object:rotating', (e) => {
        if (e && e.target) {
          sincronizarSliderRotacion(e.target.angle || 0);
          acotarObjetoEnZona(e.target);
        }
        window.hasUnsavedChanges = true;
      });

      canvas.on('object:scaling', (e) => {
        if (e && e.target === currentImage) {
          aplicarEscalaBloqueadaActual(false);
        }
      });

      canvas.on('object:modified', (e) => {
        if (e && e.target) {
          acotarObjetoEnZona(e.target);
          sincronizarSliderRotacion(e.target.angle || 0);
        }
        window.hasUnsavedChanges = true;
        checkQuality();
      });

      ajustarCanvasResponsive();
      window.addEventListener('resize', ajustarCanvasResponsive);
    } else if (canvas) {
      ajustarCanvasResponsive();
    }
  }

  function crearClipPathZona() {
    const zonaPx = obtenerZonaPxActual();
    return new fabric.Rect({
      left: zonaPx.left,
      top: zonaPx.top,
      width: zonaPx.width,
      height: zonaPx.height,
      originX: 'left',
      originY: 'top',
      absolutePositioned: true
    });
  }

  function parseTransform(rawTransform) {
    if (!rawTransform) return null;
    if (typeof rawTransform === 'object') return rawTransform;
    if (typeof rawTransform === 'string') {
      try {
        return JSON.parse(rawTransform);
      } catch (e) {
        return null;
      }
    }
    return null;
  }

  function actualizarBadgeDimensiones() {
    if (!currentConfig) return;
    if (dimensionesBadge) {
      if (!isEsTazaActual && currentTarifa) {
        const dims = escalas.parsearMedidaCm(
          currentTarifa.medidaCm,
          currentConfig.cmAncho,
          currentConfig.cmAlto
        );
        dimensionesBadge.textContent = `${dims.anchoCm} × ${dims.altoCm} cm`;
      } else {
        dimensionesBadge.textContent = `${currentConfig.cmAncho} × ${currentConfig.cmAlto} cm`;
      }
    }

    if (tarifaHintEl && isEsTazaActual) {
      tarifaHintEl.textContent = 'Zona Envolvente: 20 × 9,5 cm. El diseño se mantiene dentro del área imprimible de la taza.';
    } else if (tarifaHintEl && currentTarifa) {
      if (escalas.isDobleCaraTarifa(currentTarifa)) {
        tarifaHintEl.textContent = 'Estampa Frente + Espalda: subí una imagen en ambas pestañas (hasta 21 × 29.7 cm por cara).';
      } else if (currentTarifa.entranPorMetro) {
        tarifaHintEl.textContent = `DTF ${currentTarifa.medidaCm} cm · ${currentTarifa.entranPorMetro} por metro. Tamaño bloqueado sobre la prenda.`;
      } else {
        tarifaHintEl.textContent = `Tamaño real bloqueado (${currentTarifa.medidaCm} cm). Podés mover y rotar libremente.`;
      }
    }

    renderResumenPrecioEditor();
  }

  function aplicarEscalaBloqueadaActual(reclamping = true) {
    actualizarBadgeDimensiones();
    if (!currentImage || !canvas || !currentConfig) return;

    const tarifaActiva = isEsTazaActual ? null : currentTarifa;
    const res = escalas.calcularEscalaBloqueadaPorTarifa(
      currentImage.originalW,
      currentImage.originalH,
      tarifaActiva,
      currentConfig,
      MOCKUP_SCALE
    );

    currentImage.set(escalas.crearOpcionesBloqueoEscala(res.scaleLocked));
    if (typeof currentImage.setControlsVisibility === 'function') {
      currentImage.setControlsVisibility(escalas.CONTROLES_SOLO_ROTACION);
    }

    if (reclamping) {
      acotarObjetoEnZona(currentImage);
    } else {
      currentImage.setCoords();
    }

    canvas.renderAll();
    checkQuality();
  }

  function calcularDpiActual() {
    if (!currentImage || !currentConfig) return 0;
    const zonaWOnCanvas = currentConfig.zona.w * MOCKUP_SCALE;
    return escalas.calcularDpiFisico(
      currentImage.originalW,
      currentImage.getScaledWidth(),
      zonaWOnCanvas,
      currentConfig.cmAncho
    );
  }

  function colocarImagenEnCanvas(img, savedTransform) {
    if (!img || !canvas || !currentConfig) return;

    if (currentImage) {
      canvas.remove(currentImage);
    }

    currentImage = img;
    currentImage.originalW = img.width;
    currentImage.originalH = img.height;

    const zonaPx = obtenerZonaPxActual();
    const parsed = parseTransform(savedTransform);
    const defaultLeft = zonaPx.left + (zonaPx.width / 2);
    const defaultTop = zonaPx.top + (zonaPx.height / 2);
    const anguloInicial = escalas.normalizarAngulo(parsed && typeof parsed.angle === 'number' ? parsed.angle : 0);

    const tarifaActiva = isEsTazaActual ? null : currentTarifa;
    const esc = escalas.calcularEscalaBloqueadaPorTarifa(
      img.width,
      img.height,
      tarifaActiva,
      currentConfig,
      MOCKUP_SCALE
    );

    const baseOpts = escalas.crearOpcionesBloqueoEscala(esc.scaleLocked);
    const touchCfg = typeof escalas.obtenerConfigControlesCanvas === 'function'
      ? escalas.obtenerConfigControlesCanvas(esPunteroTactil())
      : {};
    img.set({
      ...baseOpts,
      ...touchCfg,
      left: parsed && typeof parsed.left === 'number' ? parsed.left : defaultLeft,
      top: parsed && typeof parsed.top === 'number' ? parsed.top : defaultTop,
      angle: anguloInicial,
      clipPath: crearClipPathZona()
    });

    if (typeof img.setControlsVisibility === 'function') {
      img.setControlsVisibility(escalas.CONTROLES_SOLO_ROTACION);
    }

    acotarObjetoEnZona(img);
    sincronizarSliderRotacion(anguloInicial);

    canvas.add(img);
    canvas.setActiveObject(img);
    canvas.renderAll();

    checkQuality();
  }

  function checkQuality() {
    if (!currentImage || !qualityBadge || !currentConfig) return;
    const dpi = calcularDpiActual();
    const clasificacion = escalas.clasificarCalidadDpi(dpi);
    qualityBadge.className = `quality-badge ${clasificacion.clase}`;
    qualityBadge.textContent = clasificacion.texto;
  }

  function rotarImagenA(nuevoAngulo) {
    const norm = sincronizarSliderRotacion(nuevoAngulo);
    if (!currentImage || !canvas) return norm;
    currentImage.set({ angle: norm });
    acotarObjetoEnZona(currentImage);
    canvas.renderAll();
    window.hasUnsavedChanges = true;
    return norm;
  }

  async function cargarPrecioBajadaPlancha() {
    if (isEsTazaActual) {
      currentPrecioBajadaPlancha = 0;
      return;
    }
    try {
      const response = await fetch('/api/publico/tarifas/bajada-plancha');
      if (!response.ok) {
        currentPrecioBajadaPlancha = 0;
        return;
      }
      const data = await response.json();
      const raw = data && data.precioBajadaPlancha != null ? Number(data.precioBajadaPlancha) : 0;
      currentPrecioBajadaPlancha = Number.isFinite(raw) && raw >= 0 ? raw : 0;
    } catch (err) {
      currentPrecioBajadaPlancha = 0;
    }
  }

  async function cargarTarifasEstampado(tecnica, selectedTarifaId) {
    if (tarifaGroup) tarifaGroup.hidden = false;
    if (tarifaSelect) tarifaSelect.hidden = isEsTazaActual;
    if (tarifaLabelEl) {
      if (isEsTazaActual) {
        tarifaLabelEl.textContent = 'Área de impresión';
        tarifaLabelEl.removeAttribute('for');
      } else {
        tarifaLabelEl.textContent = '1. Tamaño de estampa';
        tarifaLabelEl.setAttribute('for', 'editorTarifaSelect');
      }
    }

    const params = new URLSearchParams();
    if (tecnica === 'SUBLIMACION' || tecnica === 'DTF') {
      params.set('tecnica', tecnica);
    }
    params.set('categoriaProducto', isEsTazaActual ? 'TAZA' : 'TEXTIL');
    const url = `/api/publico/tarifas?${params.toString()}`;

    try {
      const response = await fetch(url);
      const data = response.ok ? await response.json() : [];
      availableTarifas = Array.isArray(data) ? data : [];
    } catch (err) {
      availableTarifas = [];
    }

    if (!tarifaSelect) return;

    tarifaSelect.replaceChildren();
    if (availableTarifas.length === 0) {
      const emptyOpt = document.createElement('option');
      emptyOpt.value = '';
      emptyOpt.textContent = 'Sin tarifas configuradas';
      tarifaSelect.appendChild(emptyOpt);
      currentTarifa = null;
      actualizarBadgeDimensiones();
      return;
    }

    availableTarifas.forEach((t) => {
      const opt = document.createElement('option');
      opt.value = String(t.id);
      opt.textContent = `${t.nombreEstampa} (${t.medidaCm}) — ${formatPrecio(t.precioTramo1)}`;
      tarifaSelect.appendChild(opt);
    });

    const matched = availableTarifas.find((t) => Number(t.id) === Number(selectedTarifaId));
    currentTarifa = matched || availableTarifas[0];
    tarifaSelect.value = String(currentTarifa.id);
    actualizarBadgeDimensiones();
  }

  function resolverUrlImagenEditable(opts) {
    if (opts.dataUrl) return opts.dataUrl;
    if (opts.disenoUrl) return opts.disenoUrl;
    if (opts.archivoClave && !String(opts.archivoClave).startsWith('private/')) {
      return `/api/publico/disenos/${encodeURIComponent(opts.archivoClave)}`;
    }
    return null;
  }

  window.abrirEditorDiseno = function (opciones) {
    const opts = typeof opciones === 'object' && opciones !== null ? opciones : { productoNombre: String(opciones || '') };
    const tipoProducto = opts.productoNombre || '';
    const cara = opts.cara || 'FRENTE';
    avisoLimiteTazaMostrado = false;

    const esRemera = Boolean(opts.remera || tipoProducto.toLowerCase().includes('remera'));
    isEsTazaActual = !esRemera;
    let tipo = 'TAZA';
    if (esRemera) {
      tipo = cara === 'ESPALDA' ? 'REMERA_ESPALDA' : 'REMERA_FRENTE';
    }
    currentConfig = MOCKUPS_CONFIG[tipo] || MOCKUPS_CONFIG.TAZA;
    currentArchivoClave = opts.archivoClave || null;
    currentArchivoNombre = opts.archivoNombre || null;
    currentDisenoUrl = opts.disenoUrl || null;
    currentContentType = opts.contentType || null;
    currentTamanoBytes = opts.tamanoBytes != null ? opts.tamanoBytes : null;
    currentDataUrl = opts.dataUrl || null;
    currentFile = opts.file || null;
    const loadSeq = ++editorLoadSeq;

    if (opcionesMultiples) {
      opcionesMultiples.style.display = 'none';
    }

    initCanvas();

    canvas.clear();
    zonaVisual = null;
    currentImage = null;
    sincronizarSliderRotacion(0);
    if (qualityBadge) {
      qualityBadge.textContent = 'Sube una imagen para analizar su calidad de impresión';
      qualityBadge.className = 'quality-badge';
    }
    if (inputFile) {
      inputFile.value = '';
    }

    actualizarBadgeDimensiones();

    const mockupUrl = currentConfig.imagen;
    fabric.Image.fromURL(mockupUrl, function (img) {
      if (loadSeq !== editorLoadSeq || !img) return;

      const naturalW = img.width || MOCKUP_BASE_SIZE;
      const naturalH = img.height || MOCKUP_BASE_SIZE;
      const bgScale = Math.min(LOGICAL_CANVAS_SIZE / naturalW, LOGICAL_CANVAS_SIZE / naturalH);

      img.set({
        scaleX: bgScale,
        scaleY: bgScale,
        left: (LOGICAL_CANVAS_SIZE - naturalW * bgScale) / 2,
        top: (LOGICAL_CANVAS_SIZE - naturalH * bgScale) / 2,
        originX: 'left',
        originY: 'top',
        selectable: false,
        evented: false
      });
      canvas.setBackgroundImage(img, canvas.renderAll.bind(canvas));

      const zonaPx = obtenerZonaPxActual();
      zonaVisual = new fabric.Rect({
        left: zonaPx.left,
        top: zonaPx.top,
        width: zonaPx.width,
        height: zonaPx.height,
        fill: 'transparent',
        stroke: 'rgba(14, 90, 107, 0.6)',
        strokeWidth: 2,
        strokeDashArray: [5, 5],
        selectable: false,
        evented: false
      });
      canvas.add(zonaVisual);

      const disenoGuardadoUrl = resolverUrlImagenEditable(opts);
      if (disenoGuardadoUrl) {
        fabric.Image.fromURL(disenoGuardadoUrl, function (disenoImg) {
          if (loadSeq !== editorLoadSeq) return;
          if (!disenoImg || !disenoImg.width || !disenoImg.height) {
            if (currentArchivoClave) {
              mostrarEstadoEditor(
                `No pudimos previsualizar "${currentArchivoNombre || 'tu diseño'}", pero sigue guardado. Podés subir una nueva imagen para reemplazarlo.`,
                'info'
              );
            }
            return;
          }
          colocarImagenEnCanvas(disenoImg, opts.transform);
        });
      } else if (currentArchivoClave && String(currentArchivoClave).startsWith('private/')) {
        mostrarEstadoEditor(
          `Esta cara ya tiene el archivo "${currentArchivoNombre || 'diseño'}" guardado de forma privada. Podés subir una nueva imagen para reemplazarlo.`,
          'info'
        );
      }
    });
  };

  if (btnCentrar) {
    btnCentrar.addEventListener('click', centrarImagenEnZona);
  }

  if (canvasStage) {
    canvasStage.addEventListener('keydown', (e) => {
      const target = e.target;
      const tag = target && target.tagName ? target.tagName.toUpperCase() : '';
      if (tag === 'INPUT' || tag === 'SELECT' || tag === 'TEXTAREA' || (target && target.isContentEditable)) {
        return;
      }
      if (!currentImage || !canvas) return;

      const delta = typeof escalas.calcularDesplazamientoTeclado === 'function'
        ? escalas.calcularDesplazamientoTeclado(e.key, e.shiftKey)
        : null;

      if (delta) {
        e.preventDefault();
        currentImage.set({
          left: (currentImage.left || 0) + delta.dx,
          top: (currentImage.top || 0) + delta.dy
        });
        acotarObjetoEnZona(currentImage);
        canvas.renderAll();
        window.hasUnsavedChanges = true;
        anunciarCambioAccesible(obtenerResumenPosicionActual());
        return;
      }

      if (e.key === 'Home') {
        e.preventDefault();
        centrarImagenEnZona();
        return;
      }

      if (e.key === '[' || e.key === ']') {
        e.preventDefault();
        const paso = (e.shiftKey ? 15 : 5) * (e.key === '[' ? -1 : 1);
        const norm = rotarImagenA((currentImage.angle || 0) + paso);
        anunciarCambioAccesible(`Rotación ajustada a ${norm} grados.`);
        return;
      }

      if (e.key === '0') {
        e.preventDefault();
        rotarImagenA(0);
        anunciarCambioAccesible('Rotación restablecida a 0 grados.');
      }
    });
  }

  if (btnRotarIzq) {
    btnRotarIzq.addEventListener('click', () => {
      const base = currentImage ? (currentImage.angle || 0) : Number(inputAngulo ? inputAngulo.value : 0);
      rotarImagenA(base - 90);
    });
  }

  if (btnRotarDer) {
    btnRotarDer.addEventListener('click', () => {
      const base = currentImage ? (currentImage.angle || 0) : Number(inputAngulo ? inputAngulo.value : 0);
      rotarImagenA(base + 90);
    });
  }

  if (btnResetRotacion) {
    btnResetRotacion.addEventListener('click', () => {
      rotarImagenA(0);
    });
  }

  if (inputAngulo) {
    sincronizarSliderRotacion(inputAngulo.value || 0);
    inputAngulo.addEventListener('input', () => {
      rotarImagenA(inputAngulo.value);
    });
  }

  function exportarPreviewSinGuia() {
    if (!canvas) return null;
    canvas.discardActiveObject();
    if (zonaVisual) {
      zonaVisual.set({ visible: false });
    }
    canvas.renderAll();

    const previewDataUrl = canvas.toDataURL({
      format: 'jpeg',
      quality: 0.7,
      multiplier: 0.4
    });

    if (zonaVisual) {
      zonaVisual.set({ visible: true });
    }
    canvas.renderAll();
    return previewDataUrl;
  }

  function exportarMockupParaServidor() {
    if (!canvas) return null;
    canvas.discardActiveObject();
    const prevBg = canvas.backgroundColor;
    if (zonaVisual) {
      zonaVisual.set({ visible: false });
    }
    canvas.backgroundColor = '#ffffff';
    canvas.renderAll();

    let mockupDataUrl = null;
    try {
      mockupDataUrl = canvas.toDataURL({
        format: 'jpeg',
        quality: 0.9,
        multiplier: 1.6
      });
    } catch (ignored) {
      mockupDataUrl = null;
    } finally {
      canvas.backgroundColor = prevBg;
      if (zonaVisual) {
        zonaVisual.set({ visible: true });
      }
      canvas.renderAll();
    }
    return mockupDataUrl;
  }

  function dataUrlToBlob(dataUrl) {
    if (typeof dataUrl !== 'string' || !dataUrl.includes(',')) return null;
    const parts = dataUrl.split(',');
    const meta = parts[0] || '';
    const base64 = parts[1] || '';
    const mimeMatch = meta.match(/data:([^;]+);base64/i);
    const mimeType = mimeMatch ? mimeMatch[1] : 'image/jpeg';
    const binary = window.atob(base64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    const extension = mimeType === 'image/png' ? '.png' : '.jpg';
    return {
      blob: new Blob([bytes], { type: mimeType }),
      extension
    };
  }

  async function subirArchivoSimpleBackend(file, cara, nombreOpcional) {
    const fd = new FormData();
    if (nombreOpcional) {
      fd.append('file', file, nombreOpcional);
    } else {
      fd.append('file', file);
    }
    const res = await fetch(`/api/publico/disenos/upload?cara=${encodeURIComponent(cara)}`, {
      method: 'POST',
      body: fd
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.error || 'Error al subir diseño');
    }
    return data;
  }

  async function subirArchivosDobleBackend(fileFrente, fileEspalda) {
    const fd = new FormData();
    fd.append('frente', fileFrente);
    fd.append('espalda', fileEspalda);
    const res = await fetch('/api/publico/disenos/upload-doble-cara', {
      method: 'POST',
      body: fd
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.error || 'No se pudieron subir ambos diseños.');
    }
    return data;
  }

  async function initEditorPage() {
    if (!document.getElementById('editorCanvas')) return;

    const urlParams = new URLSearchParams(window.location.search);
    const modeParam = urlParams.get('mode');
    const cartItemId = urlParams.get('item');
    let caraActual = urlParams.get('cara') || 'FRENTE';

    let cartItems = [];
    try {
      const savedCart = localStorage.getItem('mz_cart');
      cartItems = savedCart ? JSON.parse(savedCart) : [];
      if (!Array.isArray(cartItems)) cartItems = [];
    } catch (e) {
      cartItems = [];
    }

    let draftItem = null;
    try {
      const rawDraft = sessionStorage.getItem(DRAFT_KEY);
      if (rawDraft) draftItem = JSON.parse(rawDraft);
    } catch (e) {
      draftItem = null;
    }

    let isEditMode = false;
    let item = null;

    if (cartItemId) {
      const found = cartItems.find((i) => i && i.cartItemId === cartItemId);
      if (found) {
        item = found;
        isEditMode = true;
      }
    } else if (modeParam === 'draft' && draftItem) {
      item = draftItem;
      isEditMode = false;
    } else if (draftItem) {
      item = draftItem;
      isEditMode = false;
    }

    if (!item) {
      item = {
        cartItemId: 'mock-' + Date.now(),
        nombre: 'Remera (Modo Prueba)',
        tecnica: 'SUBLIMACION',
        cantidad: 1,
        origenUrl: '/catalogo-personalizado',
        unidades: [{}]
      };
      mostrarEstadoEditor('Abrí un producto desde el catálogo para personalizarlo con su precio real.', 'info');
    }

    currentEditorItem = item;
    window.hasUnsavedChanges = false;

    const esRemera = Boolean(item.remera || (item.nombre || '').toLowerCase().includes('remera'));
    const esTaza = Boolean(!esRemera && (
      item.categoriaComercial === 'TAZA' || item.taza || (item.nombre || '').toLowerCase().includes('taza')
    ));
    isEsTazaActual = esTaza;

    const u0 = (item.unidades && item.unidades[0]) || {};
    const sideWorkspaces = {
      FRENTE: {
        file: null,
        dataUrl: null,
        archivoClave: esRemera ? (u0.archivoClaveFrente || null) : (u0.archivoClave || null),
        archivoNombre: esRemera ? (u0.archivoNombreFrente || null) : (u0.archivoNombre || null),
        disenoUrl: esRemera ? (u0.disenoUrlFrente || null) : (u0.disenoUrl || null),
        contentType: esRemera ? (u0.contentTypeFrente || null) : (u0.contentType || null),
        tamanoBytes: esRemera ? (u0.tamanoBytesFrente ?? null) : (u0.tamanoBytes ?? null),
        previewStorageKey: esRemera ? (u0.previewStorageKeyFrente || null) : (u0.previewStorageKey || null),
        previewUrl: esRemera ? (u0.previewUrlFrente || null) : (u0.previewUrl || null),
        previewUploadDataUrl: null,
        previewDirty: false,
        preview: esRemera ? (u0.previewFrente || null) : (u0.preview || null),
        transform: parseTransform(esRemera ? u0.transformDataFrente : u0.transformData),
        geometria: esRemera ? (u0.geometriaFrente || null) : (u0.geometria || null),
        dpi: esRemera ? (u0.dpiFrente ?? null) : (u0.dpi ?? null)
      },
      ESPALDA: esRemera ? {
        file: null,
        dataUrl: null,
        archivoClave: u0.archivoClaveEspalda || null,
        archivoNombre: u0.archivoNombreEspalda || null,
        disenoUrl: u0.disenoUrlEspalda || null,
        contentType: u0.contentTypeEspalda || null,
        tamanoBytes: u0.tamanoBytesEspalda ?? null,
        previewStorageKey: u0.previewStorageKeyEspalda || null,
        previewUrl: u0.previewUrlEspalda || null,
        previewUploadDataUrl: null,
        previewDirty: false,
        preview: u0.previewEspalda || null,
        transform: parseTransform(u0.transformDataEspalda),
        geometria: u0.geometriaEspalda || null,
        dpi: u0.dpiEspalda ?? null
      } : null
    };

    const productTitleEl = document.getElementById('editorProductTitle');
    const variantsBadgeEl = document.getElementById('editorProductVariantsBadge');

    if (productTitleEl) productTitleEl.textContent = item.nombre || 'Producto Personalizado';
    renderResumenPrecioEditor();

    if (variantsBadgeEl) {
      variantsBadgeEl.replaceChildren();
      if (item.color) {
        const colorBadge = document.createElement('span');
        colorBadge.className = 'editor-variant-badge';
        colorBadge.textContent = `Color: ${item.color}`;
        variantsBadgeEl.appendChild(colorBadge);
      }
      if (item.talle) {
        const talleBadge = document.createElement('span');
        talleBadge.className = 'editor-variant-badge';
        talleBadge.textContent = `${esRemera ? 'Talle: ' : 'Tamaño: '}${item.talle}`;
        variantsBadgeEl.appendChild(talleBadge);
      }
      if (item.tecnica && item.tecnica !== 'NONE') {
        const tecBadge = document.createElement('span');
        tecBadge.className = 'editor-variant-badge';
        tecBadge.textContent = `Técnica: ${item.tecnica}`;
        variantsBadgeEl.appendChild(tecBadge);
      }
      if (Number(item.cantidad) > 1) {
        const qtyBadge = document.createElement('span');
        qtyBadge.className = 'editor-variant-badge';
        qtyBadge.textContent = `Cantidad: ${item.cantidad} u.`;
        variantsBadgeEl.appendChild(qtyBadge);
      }
    }

    const tabsContainer = document.getElementById('editorTabs');
    if (tabsContainer) tabsContainer.style.display = esRemera ? 'flex' : 'none';

    function actualizarEstadoTabs() {
      if (!tabsContainer) return;
      tabsContainer.querySelectorAll('.tab-btn').forEach((btn) => {
        const caraBtn = btn.dataset.cara;
        const isActive = caraBtn === caraActual;
        const ws = sideWorkspaces[caraBtn];
        const hasDesign = Boolean(ws && (ws.file || ws.dataUrl || ws.archivoClave));
        btn.classList.toggle('active', isActive);
        btn.classList.toggle('has-design', hasDesign);
        btn.setAttribute('aria-selected', String(isActive));
      });
    }

    function aplicarTarifaSeleccionadaAItem(tarifa) {
      if (!tarifa) {
        renderResumenPrecioEditor();
        return;
      }
      item.tarifaEstampadoId = Number(tarifa.id);
      item.nombreEstampa = tarifa.nombreEstampa;
      item.medidaCm = tarifa.medidaCm;
      item.requiereDosCaras = escalas.isDobleCaraTarifa(tarifa);
      const desglose = flujo && typeof flujo.calcularDesglosePrecioEditor === 'function'
        ? flujo.calcularDesglosePrecioEditor(item, tarifa, currentPrecioBajadaPlancha)
        : calcularDesgloseActual();
      if (tarifa.precioTramo1 != null) {
        item.precioBajadaPlancha = desglose.precioBajadaPlancha || 0;
        item.precio = desglose.precioTotal;
        item.precioListaUnitario = desglose.precioTotal;
      }
      renderResumenPrecioEditor();
    }

    function capturarCaraActualEnWorkspace() {
      const ws = sideWorkspaces[caraActual];
      if (!ws) return;

      ws.file = currentFile;
      ws.dataUrl = currentDataUrl;
      ws.archivoClave = currentArchivoClave;
      ws.archivoNombre = currentArchivoNombre;
      ws.disenoUrl = currentDisenoUrl;
      ws.contentType = currentContentType;
      ws.tamanoBytes = currentTamanoBytes;

      if (currentImage && currentConfig) {
        const zonaPx = obtenerZonaPxActual();
        const dpi = calcularDpiActual();
        ws.preview = exportarPreviewSinGuia();
        const mockupDataUrl = exportarMockupParaServidor();
        if (mockupDataUrl) {
          ws.previewUploadDataUrl = mockupDataUrl;
          ws.previewDirty = true;
        }
        ws.dpi = dpi;
        ws.transform = {
          left: currentImage.left,
          top: currentImage.top,
          scaleX: currentImage.scaleX,
          scaleY: currentImage.scaleY,
          angle: currentImage.angle || 0,
          tarifaEstampadoId: currentTarifa ? Number(currentTarifa.id) : null,
          medidaCm: currentTarifa ? currentTarifa.medidaCm : null
        };
        if (flujo && typeof flujo.calcularGeometriaNormalizada === 'function') {
          ws.geometria = flujo.calcularGeometriaNormalizada({
            left: currentImage.left,
            top: currentImage.top,
            scaledW: currentImage.getScaledWidth(),
            scaledH: currentImage.getScaledHeight(),
            angle: currentImage.angle || 0,
            zonaPx: zonaPx,
            cmAncho: currentConfig.cmAncho,
            cmAlto: currentConfig.cmAlto,
            dpi: dpi
          });
        }
      }
      actualizarEstadoTabs();
    }

    function cargarCaraEnEditor(cara, preserveStatus) {
      caraActual = cara;
      if (!preserveStatus) {
        mostrarEstadoEditor('', '');
      }
      actualizarEstadoTabs();

      const ws = sideWorkspaces[caraActual] || {};
      window.abrirEditorDiseno({
        productoNombre: item.nombre,
        remera: esRemera,
        taza: esTaza,
        cara: caraActual,
        color: item.color,
        fotoVariante: item.foto,
        archivoClave: ws.archivoClave || null,
        archivoNombre: ws.archivoNombre || null,
        disenoUrl: ws.disenoUrl || null,
        contentType: ws.contentType || null,
        tamanoBytes: ws.tamanoBytes ?? null,
        dataUrl: ws.dataUrl || null,
        file: ws.file || null,
        transform: ws.transform || null,
        preview: ws.preview || null
      });
    }

    if (inputFile) {
      inputFile.addEventListener('change', (e) => {
        const file = e.target.files && e.target.files[0];
        if (!file) return;

        mostrarEstadoEditor('', '');
        const reader = new FileReader();
        reader.onload = (f) => {
          const data = f.target.result;
          currentFile = file;
          currentDataUrl = data;
          currentArchivoClave = null;
          currentDisenoUrl = null;
          currentArchivoNombre = file.name;
          currentContentType = file.type || null;
          currentTamanoBytes = file.size != null ? Number(file.size) : null;

          fabric.Image.fromURL(data, (img) => {
            colocarImagenEnCanvas(img, null);
            capturarCaraActualEnWorkspace();
            window.hasUnsavedChanges = true;
          });
        };
        reader.readAsDataURL(file);
      });
    }

    if (btnEliminar) {
      btnEliminar.addEventListener('click', () => {
        if (currentImage && canvas) {
          canvas.remove(currentImage);
        }
        currentImage = null;
        currentFile = null;
        currentDataUrl = null;
        currentArchivoClave = null;
        currentArchivoNombre = null;
        currentDisenoUrl = null;
        currentContentType = null;
        currentTamanoBytes = null;

        if (sideWorkspaces[caraActual]) {
          sideWorkspaces[caraActual] = {
            file: null,
            dataUrl: null,
            archivoClave: null,
            archivoNombre: null,
            disenoUrl: null,
            contentType: null,
            tamanoBytes: null,
            previewStorageKey: null,
            previewUrl: null,
            previewUploadDataUrl: null,
            previewDirty: false,
            preview: null,
            transform: null,
            geometria: null,
            dpi: null
          };
        }

        if (inputFile) inputFile.value = '';
        if (qualityBadge) {
          qualityBadge.textContent = 'Sube una imagen para analizar su calidad de impresión';
          qualityBadge.className = 'quality-badge';
        }
        sincronizarSliderRotacion(0);
        mostrarEstadoEditor('', '');
        actualizarEstadoTabs();
        window.hasUnsavedChanges = true;
      });
    }

    if (tarifaSelect) {
      tarifaSelect.addEventListener('change', () => {
        const selectedId = Number(tarifaSelect.value);
        currentTarifa = availableTarifas.find((t) => Number(t.id) === selectedId) || null;
        aplicarTarifaSeleccionadaAItem(currentTarifa);
        aplicarEscalaBloqueadaActual(true);
        capturarCaraActualEnWorkspace();
        window.hasUnsavedChanges = true;
      });
    }

    if (esRemera && tabsContainer) {
      tabsContainer.style.display = 'flex';
      const tabBtns = Array.from(tabsContainer.querySelectorAll('.tab-btn'));

      const seleccionarPestanaCara = (nuevaCara) => {
        if (!nuevaCara || nuevaCara === caraActual) return;
        capturarCaraActualEnWorkspace();
        const baseQuery = isEditMode && cartItemId
          ? `item=${encodeURIComponent(cartItemId)}`
          : 'mode=draft';
        const nuevaUrl = `/editor?${baseQuery}&cara=${encodeURIComponent(nuevaCara)}`;
        if (window.history && typeof window.history.replaceState === 'function') {
          window.history.replaceState({ cara: nuevaCara }, '', nuevaUrl);
        }
        cargarCaraEnEditor(nuevaCara);
      };

      tabBtns.forEach((btn, idx) => {
        btn.addEventListener('click', (e) => {
          e.preventDefault();
          seleccionarPestanaCara(btn.dataset.cara);
        });

        btn.addEventListener('keydown', (e) => {
          if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
          e.preventDefault();
          const dir = e.key === 'ArrowRight' ? 1 : -1;
          const nextBtn = tabBtns[(idx + dir + tabBtns.length) % tabBtns.length];
          if (nextBtn) {
            nextBtn.focus();
            seleccionarPestanaCara(nextBtn.dataset.cara);
          }
        });
      });
    }

    await Promise.all([
      cargarTarifasEstampado(item.tecnica || 'SUBLIMACION', item.tarifaEstampadoId),
      cargarPrecioBajadaPlancha()
    ]);
    aplicarTarifaSeleccionadaAItem(currentTarifa);
    cargarCaraEnEditor(caraActual);

    function setBotonesGuardadoDeshabilitados(disabled, textoProgreso) {
      if (btnGuardarCarrito) {
        btnGuardarCarrito.disabled = disabled;
        btnGuardarCarrito.textContent = disabled && textoProgreso === 'carrito' ? 'Guardando...' : 'Guardar e Ir al Carrito';
      }
      if (btnGuardarSeguir) {
        btnGuardarSeguir.disabled = disabled;
        btnGuardarSeguir.textContent = disabled && textoProgreso === 'catalogo' ? 'Guardando...' : 'Guardar y Seguir Comprando';
      }
    }

    function aplicarUploadRespuestaAWorkspace(ws, uploadData, originalFile) {
      if (!ws || !uploadData) return;
      ws.archivoClave = uploadData.storageKey || uploadData.clave;
      ws.archivoNombre = uploadData.nombreOriginal || uploadData.nombre || (originalFile ? originalFile.name : 'diseno');
      ws.disenoUrl = uploadData.disenoUrl || null;
      ws.contentType = uploadData.contentType || (originalFile ? originalFile.type : null) || null;
      ws.tamanoBytes = uploadData.tamanoBytes != null
        ? Number(uploadData.tamanoBytes)
        : (originalFile && originalFile.size != null ? Number(originalFile.size) : null);
      ws.file = null;
      if (ws === sideWorkspaces[caraActual]) {
        currentArchivoClave = ws.archivoClave;
        currentArchivoNombre = ws.archivoNombre;
        currentDisenoUrl = ws.disenoUrl;
        currentContentType = ws.contentType;
        currentTamanoBytes = ws.tamanoBytes;
        currentFile = null;
      }
    }

    async function subirPreviewMockupSiPendiente(ws, cara) {
      if (!ws || !ws.archivoClave || !ws.previewUploadDataUrl) return;
      if (!ws.previewDirty && ws.previewStorageKey) return;
      const converted = dataUrlToBlob(ws.previewUploadDataUrl);
      if (!converted) return;
      const fileName = `mockup-${String(cara || 'unica').toLowerCase()}${converted.extension}`;
      const uploadData = await subirArchivoSimpleBackend(converted.blob, cara, fileName);
      ws.previewStorageKey = uploadData.storageKey || uploadData.clave || null;
      ws.previewUrl = uploadData.previewUrl || null;
      ws.previewDirty = false;
    }

    async function subirArchivosPendientes() {
      const wsF = sideWorkspaces.FRENTE;
      const wsE = sideWorkspaces.ESPALDA;
      const tieneFileF = Boolean(wsF && wsF.file);
      const tieneFileE = Boolean(esRemera && wsE && wsE.file);

      if (tieneFileF && tieneFileE) {
        const fileF = wsF.file;
        const fileE = wsE.file;
        const subidos = await subirArchivosDobleBackend(fileF, fileE);
        aplicarUploadRespuestaAWorkspace(wsF, subidos.frente, fileF);
        aplicarUploadRespuestaAWorkspace(wsE, subidos.espalda, fileE);
      } else {
        if (tieneFileF) {
          const fileF = wsF.file;
          const uploadData = await subirArchivoSimpleBackend(fileF, esRemera ? 'FRENTE' : 'UNICA');
          aplicarUploadRespuestaAWorkspace(wsF, uploadData, fileF);
        }

        if (tieneFileE) {
          const fileE = wsE.file;
          const uploadData = await subirArchivoSimpleBackend(fileE, 'ESPALDA');
          aplicarUploadRespuestaAWorkspace(wsE, uploadData, fileE);
        }
      }

      await subirPreviewMockupSiPendiente(wsF, esRemera ? 'FRENTE' : 'UNICA');
      if (esRemera) {
        await subirPreviewMockupSiPendiente(wsE, 'ESPALDA');
      }
    }

    async function guardarDisenoYRedirigir(destino) {
      capturarCaraActualEnWorkspace();

      const requiereDosCaras = currentTarifa
        ? escalas.isDobleCaraTarifa(currentTarifa)
        : Boolean(item.requiereDosCaras);

      if (flujo && typeof flujo.validarDisenoParaGuardar === 'function') {
        const validacion = flujo.validarDisenoParaGuardar({
          esRemera: esRemera,
          requiereDosCaras: requiereDosCaras,
          sideWorkspaces: sideWorkspaces
        });
        if (!validacion.valido) {
          if (esRemera && validacion.caraFaltante && validacion.caraFaltante !== caraActual) {
            cargarCaraEnEditor(validacion.caraFaltante, true);
          }
          mostrarEstadoEditor(validacion.mensaje, 'error');
          return;
        }
      }

      setBotonesGuardadoDeshabilitados(true, destino);
      mostrarEstadoEditor('Subiendo diseño y preparando tu carrito...', 'info');

      try {
        await subirArchivosPendientes();
        aplicarTarifaSeleccionadaAItem(currentTarifa);

        const updatedCart = flujo && typeof flujo.confirmarBorradorEnCarrito === 'function'
          ? flujo.confirmarBorradorEnCarrito(cartItems, item, sideWorkspaces, { esRemera: esRemera, isEditMode: isEditMode })
          : [...cartItems, item];

        if (typeof window.saveCartToStorage === 'function') {
          window.saveCartToStorage(updatedCart);
        } else {
          localStorage.setItem('mz_cart', JSON.stringify(updatedCart));
        }

        if (!isEditMode) {
          sessionStorage.removeItem(DRAFT_KEY);
        }

        currentEditorItem = item;
    window.hasUnsavedChanges = false;
        mostrarEstadoEditor('¡Diseño guardado en el carrito!', 'success');

        const urlRetornoCatalogo = item.origenUrl || (flujo ? flujo.DEFAULT_CATALOG_URL : '/catalogo-personalizado');
        window.location.href = destino === 'carrito' ? '/carrito' : urlRetornoCatalogo;
      } catch (err) {
        console.error(err);
        mostrarEstadoEditor(err.message || 'Hubo un error al guardar el diseño. Intentá de nuevo.', 'error');
        setBotonesGuardadoDeshabilitados(false, '');
      }
    }

    if (btnGuardarCarrito) {
      btnGuardarCarrito.addEventListener('click', () => guardarDisenoYRedirigir('carrito'));
    }

    if (btnGuardarSeguir) {
      btnGuardarSeguir.addEventListener('click', () => guardarDisenoYRedirigir('catalogo'));
    }

    function confirmarSalidaEditor() {
      const dialog = document.getElementById('editorExitDialog');
      if (!dialog || typeof dialog.showModal !== 'function') {
        return Promise.resolve(true);
      }
      return new Promise((resolve) => {
        const handleClose = () => {
          const salir = dialog.returnValue === 'leave';
          dialog.returnValue = '';
          resolve(salir);
        };
        dialog.addEventListener('close', handleClose, { once: true });
        dialog.returnValue = '';
        if (!dialog.open) dialog.showModal();
      });
    }

    if (btnCerrar) {
      btnCerrar.addEventListener('click', async () => {
        if (window.hasUnsavedChanges) {
          const salir = await confirmarSalidaEditor();
          if (!salir) return;
        }
        if (!isEditMode) {
          sessionStorage.removeItem(DRAFT_KEY);
        }
        const destinoVolver = isEditMode
          ? '/carrito'
          : (item.origenUrl || (flujo ? flujo.DEFAULT_CATALOG_URL : '/catalogo-personalizado'));
        window.location.href = destinoVolver;
      });
    }
  }

  initEditorPage();
});
