/* ============================================================
   MZ Sublimaciones — Presupuestador Rápido Solo-Diseño (ADMIN)
   ============================================================ */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.CalculadoraAdmin = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const COSTO_BAJADA_DTF = 2500;
  const MAX_COSTO_METRO_DTF = 10000000;

  function round2(value) {
    return Math.round((Number(value) + Number.EPSILON) * 100) / 100;
  }

  function normalizarNumeroCm(val) {
    const cleaned = String(val || '').replace(',', '.').trim();
    return cleaned.endsWith('.0') ? cleaned.slice(0, -2) : cleaned;
  }

  function parsearDimensionMedida(medidaCm) {
    const raw = String(medidaCm || '').trim();
    if (!raw) {
      return { anchoCm: '—', largoCm: '—' };
    }
    const match = raw.match(/(\d+(?:[.,]\d+)?)\s*[x×X]\s*(\d+(?:[.,]\d+)?)/i);
    if (match) {
      return {
        anchoCm: normalizarNumeroCm(match[1]),
        largoCm: normalizarNumeroCm(match[2])
      };
    }
    const lower = raw.toLowerCase();
    if (lower.includes('1m') || lower.includes('metro')) {
      return { anchoCm: '58', largoCm: '100' };
    }
    return { anchoCm: raw, largoCm: '—' };
  }

  function validarLineaPresupuesto(linea) {
    if (!linea || typeof linea !== 'object') {
      return { valido: false, campo: 'dimensionId', mensaje: 'Datos de línea inválidos.' };
    }

    const dimId = Number(linea.dimensionId);
    if (!Number.isInteger(dimId) || dimId <= 0) {
      return { valido: false, campo: 'dimensionId', mensaje: 'Seleccioná una dimensión válida para agregar.' };
    }

    const cant = Number(linea.cantidad);
    if (!Number.isInteger(cant) || cant < 1 || cant > 10000) {
      return { valido: false, campo: 'cantidad', mensaje: 'Ingresá una cantidad entera entre 1 y 10.000.' };
    }

    return { valido: true, campo: null, mensaje: '' };
  }

  function validarPresupuestoDtf(payload) {
    if (!payload || typeof payload !== 'object') {
      return { valido: false, campo: 'costoMetroDtf', mensaje: 'Datos del presupuesto DTF inválidos.' };
    }

    const costoMetro = Number(payload.costoMetroDtf);
    if (!Number.isFinite(costoMetro) || costoMetro <= 0 || costoMetro > MAX_COSTO_METRO_DTF) {
      return {
        valido: false,
        campo: 'costoMetroDtf',
        mensaje: 'Ingresá un valor mayor a $0 y hasta $10.000.000 para el metro de DTF.'
      };
    }

    const prendas = Number(payload.cantidadPrendas);
    if (!Number.isInteger(prendas) || prendas < 1 || prendas > 10000) {
      return {
        valido: false,
        campo: 'cantidadPrendas',
        mensaje: 'Ingresá una cantidad entera de prendas entre 1 y 10.000.'
      };
    }

    const bajadas = Number(payload.cantidadBajadas);
    if (!Number.isInteger(bajadas) || bajadas < 0 || bajadas > 20) {
      return {
        valido: false,
        campo: 'cantidadBajadas',
        mensaje: 'Ingresá una cantidad entera de bajadas entre 0 y 20.'
      };
    }

    if (!Array.isArray(payload.estampas) || payload.estampas.length === 0 || payload.estampas.length > 2) {
      return {
        valido: false,
        campo: 'estampas',
        mensaje: 'Seleccioná al menos una estampa (Frente o Espalda).'
      };
    }

    const ladosVistos = new Set();
    for (let i = 0; i < payload.estampas.length; i += 1) {
      const item = payload.estampas[i];
      const lado = item && typeof item.lado === 'string' ? item.lado.trim().toUpperCase() : '';
      if (lado !== 'FRENTE' && lado !== 'ESPALDA') {
        return {
          valido: false,
          campo: 'estampas',
          mensaje: 'Cada estampa debe corresponder a Frente o Espalda.'
        };
      }
      if (ladosVistos.has(lado)) {
        return {
          valido: false,
          campo: 'estampas',
          mensaje: `No podés repetir el lado ${lado === 'FRENTE' ? 'Frente' : 'Espalda'}.`
        };
      }
      ladosVistos.add(lado);

      const tarifaId = Number(item.tarifaEstampadoId);
      if (!Number.isInteger(tarifaId) || tarifaId <= 0) {
        return {
          valido: false,
          campo: 'estampas',
          lado,
          mensaje: `Elegí un tamaño prediseñado para ${lado === 'FRENTE' ? 'Frente' : 'Espalda'}.`
        };
      }
    }

    return { valido: true, campo: null, mensaje: '' };
  }

  function calcularResumenDtfLocal(payload, tarifasDtf, precioBajadaOverride) {
    const check = validarPresupuestoDtf(payload);
    if (!check.valido || !Array.isArray(tarifasDtf)) {
      return null;
    }

    const costoBajadaUnitario = (precioBajadaOverride != null && Number.isFinite(Number(precioBajadaOverride)) && Number(precioBajadaOverride) >= 0)
      ? round2(Number(precioBajadaOverride))
      : COSTO_BAJADA_DTF;

    const porId = new Map();
    tarifasDtf.forEach((t) => {
      if (t && t.id != null) {
        porId.set(Number(t.id), t);
      }
    });

    const costoMetro = round2(Number(payload.costoMetroDtf));
    const cantidadPrendas = Number(payload.cantidadPrendas);
    const cantidadBajadas = Number(payload.cantidadBajadas);
    const incluirCompraMinima = Boolean(payload.incluirCompraMinima);

    let subtotalEstampasPorPrenda = 0;
    let subtotalEstampasTotal = 0;
    let metrosDtfTotales = 0;
    const estampas = [];

    for (let i = 0; i < payload.estampas.length; i += 1) {
      const item = payload.estampas[i];
      const lado = String(item.lado).trim().toUpperCase();
      const tarifa = porId.get(Number(item.tarifaEstampadoId));
      if (!tarifa) {
        return null;
      }

      const precioUnitario = round2(Number(tarifa.precioTramo1 || 0));
      const subtotal = round2(precioUnitario * cantidadPrendas);
      const entran = Number(tarifa.entranPorMetro) > 0 ? Number(tarifa.entranPorMetro) : 1;
      const metrosDtfParcial = round2(cantidadPrendas / entran);
      const dim = parsearDimensionMedida(tarifa.medidaCm);

      subtotalEstampasPorPrenda = round2(subtotalEstampasPorPrenda + precioUnitario);
      subtotalEstampasTotal = round2(subtotalEstampasTotal + subtotal);
      metrosDtfTotales = round2(metrosDtfTotales + metrosDtfParcial);

      estampas.push({
        lado,
        tarifaEstampadoId: Number(tarifa.id),
        nombreEstampa: tarifa.nombreEstampa || 'Estampa',
        medidaCm: tarifa.medidaCm || '',
        anchoCm: dim.anchoCm,
        largoCm: dim.largoCm,
        cantidad: cantidadPrendas,
        metrosDtfParcial,
        precioUnitario,
        subtotal
      });
    }

    const subtotalBajadasPorPrenda = round2(cantidadBajadas * costoBajadaUnitario);
    const subtotalBajadasTotal = round2(subtotalBajadasPorPrenda * cantidadPrendas);
    const montoCompraMinima = incluirCompraMinima ? costoMetro : 0;
    const totalGeneral = round2(subtotalEstampasTotal + subtotalBajadasTotal + montoCompraMinima);
    const precioPorPrenda = round2(totalGeneral / cantidadPrendas);
    const costoInsumoDtf = round2(metrosDtfTotales * costoMetro);
    const montoSena50 = round2(totalGeneral * 0.5);

    const lines = [
      '*Presupuesto DTF*',
      `Prendas: ${cantidadPrendas}`
    ];
    estampas.forEach((e) => {
      const ladoLabel = e.lado === 'FRENTE' ? 'Frente' : 'Espalda';
      lines.push(`• ${ladoLabel} (${e.nombreEstampa} · ${e.anchoCm}×${e.largoCm} cm ×${e.cantidad}): $${e.subtotal} ($${e.precioUnitario} c/u)`);
    });
    if (cantidadBajadas > 0) {
      lines.push(`• Bajadas de plancha (${cantidadBajadas} × $${costoBajadaUnitario} × ${cantidadPrendas}): $${subtotalBajadasTotal}`);
    }
    if (incluirCompraMinima) {
      lines.push(`• Compra mínima (1 m DTF): $${montoCompraMinima}`);
    }
    lines.push(`Precio por prenda: $${precioPorPrenda}`);
    lines.push(`Total estimado: $${totalGeneral} (Seña 50%: $${montoSena50})`);

    return {
      costoMetroDtf: costoMetro,
      cantidadPrendas,
      cantidadBajadas,
      costoBajadaUnitario: costoBajadaUnitario,
      incluirCompraMinima,
      montoCompraMinima,
      subtotalEstampasPorPrenda,
      subtotalEstampasTotal,
      subtotalBajadasPorPrenda,
      subtotalBajadasTotal,
      precioPorPrenda,
      totalGeneral,
      metrosDtfTotales,
      costoInsumoDtf,
      montoSena50,
      estampas,
      resumenWhatsapp: lines.join('\n')
    };
  }

  if (typeof document !== 'undefined') {
    let dimensionesActuales = [];
    let tarifasDtfActuales = [];
    let costoMetroDefault = 23000;
    let precioBajadaActual = COSTO_BAJADA_DTF;
    let presLineas = [];
    let ultimoWhatsappSub = '';
    let ultimoWhatsappDtf = '';
    let dtfBajadasTouched = false;
    let dtfMetroTouched = false;
    let dtfDebounceTimer = null;
    let dtfRequestSeq = 0;

    const dtfState = {
      estampas: []
    };

    function fmt(val) {
      if (val == null || Number.isNaN(Number(val))) return '—';
      return typeof window.fmtMoney === 'function' ? window.fmtMoney(val) : `$${Number(val).toLocaleString('es-AR')}`;
    }

    function mostrarMensajeCalc(texto, isError) {
      const errBox = document.getElementById('calcError');
      const okBox = document.getElementById('calcFeedback');
      if (errBox) {
        errBox.hidden = !isError || !texto;
        errBox.textContent = isError && texto ? texto : '';
        errBox.classList.toggle('show', Boolean(isError && texto));
      }
      if (okBox) {
        okBox.hidden = isError || !texto;
        okBox.textContent = !isError && texto ? texto : '';
        okBox.className = 'tarifas-feedback' + (!isError && texto ? ' is-success' : '');
      }
    }

    function ordenarEstampasDtf(lista) {
      const rank = { FRENTE: 1, ESPALDA: 2 };
      return lista.toSorted((a, b) => (rank[a.lado] || 9) - (rank[b.lado] || 9));
    }

    function elegirTarifaDefaultParaLado(lado, tarifas) {
      if (!Array.isArray(tarifas) || tarifas.length === 0) return null;
      const lower = (t) => String(t.nombreEstampa || '').toLowerCase();
      if (lado === 'FRENTE') {
        return tarifas.find((t) => lower(t).includes('logo')) || tarifas[0];
      }
      return tarifas.find((t) => lower(t).includes('espalda'))
        || tarifas.find((t) => lower(t).includes('pecho') || lower(t).includes('a4'))
        || tarifas[Math.min(1, tarifas.length - 1)];
    }

    function sincronizarTarifasDtfDesdeEstado(estado) {
      const desdeApi = estado && Array.isArray(estado.tarifasDtf) ? estado.tarifasDtf : [];
      const desdeGlobal = Array.isArray(window.tarifasData)
        ? window.tarifasData.filter((t) => t && t.tecnica === 'DTF' && t.activo !== false)
        : [];
      tarifasDtfActuales = desdeApi.length > 0 ? desdeApi : desdeGlobal;
    }

    function inicializarEstampasPorDefecto(forzarReset) {
      if (tarifasDtfActuales.length === 0) {
        dtfState.estampas = [];
        return;
      }

      const idsActivos = new Set(tarifasDtfActuales.map((t) => Number(t.id)));
      if (!forzarReset && dtfState.estampas.length > 0) {
        dtfState.estampas = dtfState.estampas.map((item) => {
          if (idsActivos.has(Number(item.tarifaEstampadoId))) return item;
          const fallback = elegirTarifaDefaultParaLado(item.lado, tarifasDtfActuales);
          return { lado: item.lado, tarifaEstampadoId: fallback ? Number(fallback.id) : null };
        });
        return;
      }

      const defFrente = elegirTarifaDefaultParaLado('FRENTE', tarifasDtfActuales);
      const defEspalda = elegirTarifaDefaultParaLado('ESPALDA', tarifasDtfActuales);
      dtfState.estampas = [
        { lado: 'FRENTE', tarifaEstampadoId: defFrente ? Number(defFrente.id) : null },
        { lado: 'ESPALDA', tarifaEstampadoId: defEspalda ? Number(defEspalda.id) : null }
      ];
    }

    function actualizarTextoCompraMinima() {
      const metroEl = document.getElementById('calcDtfMetro');
      const montoSpan = document.getElementById('calcDtfCompraMinimaMonto');
      if (!montoSpan) return;
      const val = Number(metroEl?.value);
      montoSpan.textContent = Number.isFinite(val) && val > 0 ? fmt(val) : fmt(costoMetroDefault);
    }

    function actualizarCantidadEnTablasDtf() {
      const rawPrendas = parseInt(document.getElementById('calcDtfPrendas')?.value || '1', 10);
      const qtyTxt = Number.isInteger(rawPrendas) && rawPrendas >= 1 ? String(rawPrendas) : '—';
      document.querySelectorAll('[data-dtf-cant]').forEach((cell) => {
        cell.textContent = qtyTxt;
      });
    }

    function renderEstampasDtf() {
      const list = document.getElementById('calcDtfEstampasList');
      const addBtn = document.getElementById('btnCalcDtfRestaurarLado');
      if (!list) return;

      dtfState.estampas = ordenarEstampasDtf(dtfState.estampas);
      list.replaceChildren();

      const rawPrendas = parseInt(document.getElementById('calcDtfPrendas')?.value || '1', 10);
      const qtyTxt = Number.isInteger(rawPrendas) && rawPrendas >= 1 ? String(rawPrendas) : '—';

      if (tarifasDtfActuales.length === 0) {
        const empty = document.createElement('div');
        empty.className = 'calc-dtf-row-help';
        empty.textContent = 'No hay tarifas DTF activas configuradas en Tarifas de estampa.';
        list.appendChild(empty);
        if (addBtn) addBtn.hidden = true;
        return;
      }

      dtfState.estampas.forEach((item) => {
        const isEspalda = item.lado === 'ESPALDA';
        const titulo = isEspalda ? 'Espalda' : 'Frente';
        const numero = isEspalda ? '2' : '1';
        const selectId = isEspalda ? 'calcDtfTarifaEspalda' : 'calcDtfTarifaFrente';
        const capId = isEspalda ? 'calcDtfCapEspalda' : 'calcDtfCapFrente';

        const card = document.createElement('div');
        card.className = 'calc-dtf-estampa-card ' + (isEspalda ? 'is-espalda' : 'is-frente');
        card.dataset.lado = item.lado;

        const head = document.createElement('div');
        head.className = 'calc-dtf-estampa-head';

        const titleWrap = document.createElement('div');
        titleWrap.className = 'calc-dtf-estampa-title';

        const badge = document.createElement('span');
        badge.className = 'calc-dtf-badge ' + (isEspalda ? 'is-espalda' : 'is-frente');
        badge.textContent = numero;

        const titleStrong = document.createElement('strong');
        titleStrong.textContent = titulo;
        titleWrap.append(badge, titleStrong);
        head.appendChild(titleWrap);

        if (dtfState.estampas.length > 1) {
          const btnRemove = document.createElement('button');
          btnRemove.type = 'button';
          btnRemove.className = 'calc-dtf-remove-btn';
          btnRemove.setAttribute('aria-label', `Quitar estampa ${titulo}`);
          btnRemove.innerHTML = '<i data-lucide="x" aria-hidden="true"></i>';
          btnRemove.addEventListener('click', () => {
            dtfState.estampas = dtfState.estampas.filter((e) => e.lado !== item.lado);
            if (!dtfBajadasTouched) {
              const bajadasEl = document.getElementById('calcDtfBajadas');
              if (bajadasEl) bajadasEl.value = String(dtfState.estampas.length);
            }
            renderEstampasDtf();
            programarRecalculoDtf(0);
          });
          head.appendChild(btnRemove);
        }

        const selectRow = document.createElement('div');
        selectRow.className = 'calc-dtf-select-row';

        const label = document.createElement('label');
        label.className = 'calc-dtf-select-label';
        label.setAttribute('for', selectId);
        label.textContent = 'Tamaño prediseñado';

        const select = document.createElement('select');
        select.id = selectId;
        select.className = 'calc-dtf-tarifa-select';
        select.required = true;
        tarifasDtfActuales.forEach((t) => {
          const opt = document.createElement('option');
          opt.value = String(t.id);
          opt.textContent = `${t.nombreEstampa} (${t.medidaCm} cm) — ${fmt(t.precioTramo1)}`;
          select.appendChild(opt);
        });
        if (item.tarifaEstampadoId != null) {
          select.value = String(item.tarifaEstampadoId);
        }
        select.addEventListener('change', () => {
          select.removeAttribute('aria-invalid');
          item.tarifaEstampadoId = Number(select.value);
          const seleccionada = tarifasDtfActuales.find((t) => Number(t.id) === item.tarifaEstampadoId);
          const dim = parsearDimensionMedida(seleccionada?.medidaCm);
          const anchoEl = card.querySelector('[data-dtf-ancho]');
          const largoEl = card.querySelector('[data-dtf-largo]');
          if (anchoEl) anchoEl.textContent = dim.anchoCm;
          if (largoEl) largoEl.textContent = dim.largoCm;
          programarRecalculoDtf(0);
        });
        selectRow.append(label, select);

        const seleccionada = tarifasDtfActuales.find((t) => Number(t.id) === Number(item.tarifaEstampadoId))
          || tarifasDtfActuales[0];
        if (seleccionada && item.tarifaEstampadoId == null) {
          item.tarifaEstampadoId = Number(seleccionada.id);
        }
        const dim = parsearDimensionMedida(seleccionada?.medidaCm);

        const tableWrap = document.createElement('div');
        tableWrap.className = 'calc-dtf-dim-table-wrap';
        tableWrap.tabIndex = 0;
        tableWrap.setAttribute('role', 'region');
        tableWrap.setAttribute('aria-labelledby', capId);

        const table = document.createElement('table');
        table.className = 'calc-dtf-dim-table';

        const caption = document.createElement('caption');
        caption.id = capId;
        caption.className = 'visually-hidden';
        caption.textContent = `Dimensiones y cantidad de estampa ${titulo}`;

        const thead = document.createElement('thead');
        const headRow = document.createElement('tr');
        ['ANCHO CM', 'LARGO CM', 'CANTIDAD'].forEach((colTxt) => {
          const th = document.createElement('th');
          th.scope = 'col';
          th.textContent = colTxt;
          headRow.appendChild(th);
        });
        thead.appendChild(headRow);

        const tbody = document.createElement('tbody');
        const dataRow = document.createElement('tr');
        const tdAncho = document.createElement('td');
        tdAncho.className = 'mono';
        tdAncho.setAttribute('data-dtf-ancho', '');
        tdAncho.textContent = dim.anchoCm;

        const tdLargo = document.createElement('td');
        tdLargo.className = 'mono';
        tdLargo.setAttribute('data-dtf-largo', '');
        tdLargo.textContent = dim.largoCm;

        const tdCant = document.createElement('td');
        tdCant.className = 'mono';
        tdCant.setAttribute('data-dtf-cant', '');
        tdCant.textContent = qtyTxt;

        dataRow.append(tdAncho, tdLargo, tdCant);
        tbody.appendChild(dataRow);
        table.append(caption, thead, tbody);
        tableWrap.appendChild(table);

        const foot = document.createElement('div');
        foot.className = 'calc-dtf-una-por-prenda';
        const icon = document.createElement('i');
        icon.setAttribute('data-lucide', 'check');
        icon.setAttribute('aria-hidden', 'true');
        const footTxt = document.createElement('span');
        footTxt.textContent = 'Una por prenda';
        foot.append(icon, footTxt);

        card.append(head, selectRow, tableWrap, foot);
        list.appendChild(card);
      });

      if (addBtn) {
        const hasFrente = dtfState.estampas.some((e) => e.lado === 'FRENTE');
        const hasEspalda = dtfState.estampas.some((e) => e.lado === 'ESPALDA');
        if (hasFrente && hasEspalda) {
          addBtn.hidden = true;
        } else {
          const missing = hasFrente ? 'ESPALDA' : 'FRENTE';
          addBtn.hidden = false;
          addBtn.dataset.missingLado = missing;
          addBtn.textContent = `+ AGREGAR ESTAMPA (${missing === 'FRENTE' ? 'Frente' : 'Espalda'})`;
        }
      }

      if (typeof window.mzRenderIcons === 'function') {
        window.mzRenderIcons();
      }
    }

    function leerPayloadDtfFormulario() {
      const metroEl = document.getElementById('calcDtfMetro');
      const prendasEl = document.getElementById('calcDtfPrendas');
      const bajadasEl = document.getElementById('calcDtfBajadas');
      const minEl = document.getElementById('calcDtfCompraMinima');

      const rawMetro = metroEl?.value ?? '';
      const rawPrendas = prendasEl?.value ?? '';
      const rawBajadas = bajadasEl?.value ?? '';

      return {
        costoMetroDtf: rawMetro === '' ? NaN : Number(rawMetro),
        cantidadPrendas: rawPrendas === '' ? NaN : Number(rawPrendas),
        cantidadBajadas: rawBajadas === '' ? NaN : Number(rawBajadas),
        incluirCompraMinima: Boolean(minEl?.checked),
        estampas: dtfState.estampas.map((e) => ({
          lado: e.lado,
          tarifaEstampadoId: Number(e.tarifaEstampadoId)
        }))
      };
    }

    function pintarResumenDtf(res) {
      if (!res) return;

      const setTxt = (id, txt) => {
        const el = document.getElementById(id);
        if (el) el.textContent = txt;
      };

      const prendas = Number(res.cantidadPrendas || 1);
      setTxt('calcDtfPrecioPrenda', fmt(res.precioPorPrenda));
      setTxt('calcDtfSubtituloPrendas', `por prenda · ${prendas} ${prendas === 1 ? 'prenda' : 'prendas'}`);
      setTxt('calcDtfTotal', fmt(res.totalGeneral));
      setTxt('calcDtfConsumo', `${res.metrosDtfTotales} m DTF`);
      setTxt('calcDtfCostoInsumo', fmt(res.costoInsumoDtf));
      setTxt('calcDtfSena', fmt(res.montoSena50));

      const breakdown = document.getElementById('calcDtfBreakdownList');
      if (breakdown) {
        breakdown.replaceChildren();
        const appendRow = (title, meta, valTxt) => {
          const row = document.createElement('div');
          row.className = 'calc-dtf-breakdown-row';

          const left = document.createElement('div');
          const strong = document.createElement('span');
          strong.className = 'calc-dtf-breakdown-name';
          strong.textContent = title;
          left.appendChild(strong);

          if (meta) {
            const metaSpan = document.createElement('span');
            metaSpan.className = 'calc-dtf-breakdown-meta';
            metaSpan.textContent = meta;
            left.appendChild(metaSpan);
          }

          const right = document.createElement('span');
          right.className = 'calc-dtf-breakdown-val mono';
          right.textContent = valTxt;

          row.append(left, right);
          breakdown.appendChild(row);
        };

        (res.estampas || []).forEach((e) => {
          const ladoLabel = e.lado === 'FRENTE' ? 'Frente' : 'Espalda';
          appendRow(ladoLabel, `${e.anchoCm}×${e.largoCm} cm ×${e.cantidad}`, `${fmt(e.precioUnitario)} c/u`);
        });

        if (Number(res.cantidadBajadas) > 0) {
          const bajCount = Number(res.cantidadBajadas);
          appendRow(
            `Bajadas de plancha (${bajCount})`,
            `${fmt(res.costoBajadaUnitario)} c/u × ${prendas}`,
            fmt(res.subtotalBajadasTotal)
          );
        }

        if (res.incluirCompraMinima) {
          appendRow('Compra mínima', '1 metro DTF', fmt(res.montoCompraMinima));
        }
      }

      ultimoWhatsappDtf = res.resumenWhatsapp || '';
      const copyBtn = document.getElementById('btnCopiarDtf');
      if (copyBtn) copyBtn.disabled = !ultimoWhatsappDtf;
    }

    function obtenerTargetCampoDtf(check) {
      if (!check) return null;
      if (check.campo === 'costoMetroDtf') return document.getElementById('calcDtfMetro');
      if (check.campo === 'cantidadPrendas') return document.getElementById('calcDtfPrendas');
      if (check.campo === 'cantidadBajadas') return document.getElementById('calcDtfBajadas');
      if (check.campo === 'estampas') {
        const id = check.lado === 'ESPALDA' ? 'calcDtfTarifaEspalda' : 'calcDtfTarifaFrente';
        return document.getElementById(id);
      }
      return null;
    }

    async function ejecutarPresupuestoDtfBackend(payload, seq) {
      if (typeof window.apiPost !== 'function') return;
      try {
        const res = await window.apiPost('/api/admin/calculadora/presupuestar-dtf', payload);
        if (seq !== dtfRequestSeq) return;
        pintarResumenDtf(res);
      } catch (err) {
        if (seq !== dtfRequestSeq) return;
        mostrarMensajeCalc(err.message || 'No se pudo calcular el presupuesto DTF.', true);
      }
    }

    function programarRecalculoDtf(delayMs, reportErrors) {
      if (dtfDebounceTimer) {
        window.clearTimeout(dtfDebounceTimer);
        dtfDebounceTimer = null;
      }

      actualizarTextoCompraMinima();
      actualizarCantidadEnTablasDtf();

      if (tarifasDtfActuales.length === 0) return;

      const payload = leerPayloadDtfFormulario();
      const check = validarPresupuestoDtf(payload);
      if (!check.valido) {
        if (reportErrors) {
          const target = obtenerTargetCampoDtf(check);
          if (target) target.setAttribute('aria-invalid', 'true');
          mostrarMensajeCalc(check.mensaje, true);
        }
        return;
      }

      mostrarMensajeCalc('', false);
      const localRes = calcularResumenDtfLocal(payload, tarifasDtfActuales, precioBajadaActual);
      if (localRes) {
        pintarResumenDtf(localRes);
      }

      dtfRequestSeq += 1;
      const mySeq = dtfRequestSeq;
      if (!delayMs) {
        ejecutarPresupuestoDtfBackend(payload, mySeq);
      } else {
        dtfDebounceTimer = window.setTimeout(() => {
          ejecutarPresupuestoDtfBackend(payload, mySeq);
        }, delayMs);
      }
    }

    /* ---------- PANEL SUBLIMACIÓN (INTACTO) ---------- */
    function poblarSelectDimensionPresupuesto() {
      const dimSelect = document.getElementById('calcPresDimension');
      if (!dimSelect) return;

      const opts = dimensionesActuales.filter((d) => d && d.tecnica === 'SUBLIMACION');
      dimSelect.replaceChildren();
      opts.forEach((d) => {
        const opt = document.createElement('option');
        opt.value = String(d.id);
        opt.textContent = `${d.nombre} (${d.medidaCm}) — ${fmt(d.precioTramo1)}`;
        dimSelect.appendChild(opt);
      });
    }

    function limpiarResultadoPresupuesto() {
      ultimoWhatsappSub = '';
      const setTxt = (id, txt) => {
        const el = document.getElementById(id);
        if (el) el.textContent = txt;
      };
      setTxt('calcResConsumo', '0');
      setTxt('calcResCosto', '$0');
      setTxt('calcResPrecio', '$0');
      setTxt('calcResGanancia', '$0');
      setTxt('calcResSena', '$0');
      setTxt('calcResTramoInfo', 'Agregá dimensiones para cotizar');
      const copyBtn = document.getElementById('btnCopiarPresupuesto');
      if (copyBtn) copyBtn.disabled = true;
    }

    async function recalcularPresupuestoBackend() {
      const tbody = document.getElementById('calcPresLineasBody');
      if (tbody) tbody.replaceChildren();

      if (presLineas.length === 0) {
        limpiarResultadoPresupuesto();
        return;
      }

      mostrarMensajeCalc('', false);
      const addBtn = document.getElementById('btnCalcAgregarLinea');
      if (addBtn) addBtn.disabled = true;

      try {
        const res = await window.apiPost('/api/admin/calculadora/presupuestar', {
          tecnica: 'SUBLIMACION',
          items: presLineas.map((l) => ({ dimensionId: l.dimensionId, cantidad: l.cantidad }))
        });

        if (tbody && Array.isArray(res.lineas)) {
          res.lineas.forEach((linea, index) => {
            const tr = document.createElement('tr');
            const th = document.createElement('th');
            th.scope = 'row';
            th.textContent = `${linea.nombre} (${linea.medidaCm})`;

            const tdCant = document.createElement('td');
            tdCant.textContent = `${linea.cantidad} u.`;

            const tdSub = document.createElement('td');
            tdSub.textContent = fmt(linea.precioSubtotal);

            const tdDel = document.createElement('td');
            const btnDel = document.createElement('button');
            btnDel.type = 'button';
            btnDel.className = 'icon-btn';
            btnDel.setAttribute('aria-label', `Quitar ${linea.nombre}`);
            btnDel.innerHTML = '<i data-lucide="x" aria-hidden="true"></i>';
            btnDel.addEventListener('click', () => {
              presLineas.splice(index, 1);
              recalcularPresupuestoBackend();
            });
            tdDel.appendChild(btnDel);

            tr.append(th, tdCant, tdSub, tdDel);
            tbody.appendChild(tr);
          });
          if (typeof window.mzRenderIcons === 'function') {
            window.mzRenderIcons();
          }
        }

        document.getElementById('calcResConsumo').textContent = `${res.hojasA4Totales} A4 · ${res.bajadasPlanchaTotales} baj.`;
        document.getElementById('calcResCosto').textContent = fmt(res.costoTotal);
        document.getElementById('calcResPrecio').textContent = fmt(res.precioTotal);
        document.getElementById('calcResGanancia').textContent = fmt(res.gananciaNeta);
        document.getElementById('calcResSena').textContent = fmt(res.montoSena50);
        document.getElementById('calcResTramoInfo').textContent = `${res.cantidadTotalEstampas} estampa(s) · ${res.tramoAplicado}`;

        ultimoWhatsappSub = res.resumenWhatsapp || '';
        const copyBtn = document.getElementById('btnCopiarPresupuesto');
        if (copyBtn) copyBtn.disabled = !ultimoWhatsappSub;
      } catch (err) {
        mostrarMensajeCalc(err.message || 'No se pudo calcular el presupuesto.', true);
      } finally {
        if (addBtn) addBtn.disabled = false;
      }
    }

    function actualizarPanelPorTecnica() {
      const tecSelect = document.getElementById('calcPresTecnica');
      const dtfPanel = document.getElementById('calcDtfPanel');
      const subPanel = document.getElementById('calcSublimacionPanel');
      const tec = tecSelect?.value || 'DTF';
      const isDtf = tec === 'DTF';

      if (dtfPanel) dtfPanel.hidden = !isDtf;
      if (subPanel) subPanel.hidden = isDtf;
    }

    async function cargarCalculadoraAdmin() {
      const usuario = typeof window.getSesionActual === 'function' ? window.getSesionActual() : null;
      if (!usuario || usuario.rol !== 'ADMIN' || typeof window.apiGet !== 'function') {
        return null;
      }

      try {
        const [estado, bajadaCfg] = await Promise.all([
          window.apiGet('/api/admin/calculadora/configuracion'),
          window.apiGet('/api/admin/tarifas/bajada-plancha').catch(() => null)
        ]);
        dimensionesActuales = Array.isArray(estado.dimensiones) ? estado.dimensiones : [];
        sincronizarTarifasDtfDesdeEstado(estado);

        if (bajadaCfg && bajadaCfg.precioBajadaPlancha != null && Number.isFinite(Number(bajadaCfg.precioBajadaPlancha))) {
          precioBajadaActual = Number(bajadaCfg.precioBajadaPlancha);
          window.precioBajadaPlanchaGlobal = precioBajadaActual;
        } else if (window.precioBajadaPlanchaGlobal != null && Number.isFinite(Number(window.precioBajadaPlanchaGlobal))) {
          precioBajadaActual = Number(window.precioBajadaPlanchaGlobal);
        }
        const bajadasHelpEl = document.getElementById('calcDtfBajadasHelp');
        if (bajadasHelpEl) {
          bajadasHelpEl.textContent = `Cada bajada de plancha cuesta ${fmt(precioBajadaActual)} por prenda.`;
        }

        if (estado.config && estado.config.costoMetroDtf != null) {
          costoMetroDefault = Number(estado.config.costoMetroDtf);
          const metroEl = document.getElementById('calcDtfMetro');
          if (metroEl && !dtfMetroTouched) {
            metroEl.value = String(costoMetroDefault);
          }
        }

        inicializarEstampasPorDefecto(false);
        renderEstampasDtf();
        poblarSelectDimensionPresupuesto();
        programarRecalculoDtf(0, false);
        return estado;
      } catch (err) {
        mostrarMensajeCalc(err.message || 'No se pudo cargar el presupuestador.', true);
        return null;
      }
    }

    function setupSwitchAccesible(switchEl) {
      if (!switchEl) return;
      if (!('switch' in HTMLInputElement.prototype)) {
        switchEl.setAttribute('role', 'switch');
        switchEl.setAttribute('aria-checked', String(Boolean(switchEl.checked)));
        switchEl.classList.add('is-fallback-switch');
        switchEl.addEventListener('change', () => {
          switchEl.setAttribute('aria-checked', String(Boolean(switchEl.checked)));
        });
      }
    }

    document.addEventListener('DOMContentLoaded', () => {
      const tecSelect = document.getElementById('calcPresTecnica');
      const metroEl = document.getElementById('calcDtfMetro');
      const prendasEl = document.getElementById('calcDtfPrendas');
      const bajadasEl = document.getElementById('calcDtfBajadas');
      const minEl = document.getElementById('calcDtfCompraMinima');
      const btnRestaurarLado = document.getElementById('btnCalcDtfRestaurarLado');

      const dimSelect = document.getElementById('calcPresDimension');
      const cantInput = document.getElementById('calcPresCantidad');

      setupSwitchAccesible(minEl);
      actualizarPanelPorTecnica();

      [metroEl, prendasEl, bajadasEl].forEach((input) => {
        if (!input) return;
        input.addEventListener('input', () => {
          if (input === metroEl) dtfMetroTouched = true;
          if (input === bajadasEl) dtfBajadasTouched = true;
          input.removeAttribute('aria-invalid');
          mostrarMensajeCalc('', false);
          programarRecalculoDtf(180, false);
        });
        input.addEventListener('blur', () => {
          programarRecalculoDtf(0, true);
        });
      });

      minEl?.addEventListener('change', () => {
        programarRecalculoDtf(0, true);
      });

      btnRestaurarLado?.addEventListener('click', () => {
        const missing = btnRestaurarLado.dataset.missingLado || 'ESPALDA';
        if (!dtfState.estampas.some((e) => e.lado === missing)) {
          const defTarifa = elegirTarifaDefaultParaLado(missing, tarifasDtfActuales);
          dtfState.estampas.push({
            lado: missing,
            tarifaEstampadoId: defTarifa ? Number(defTarifa.id) : null
          });
          if (!dtfBajadasTouched && bajadasEl) {
            bajadasEl.value = String(dtfState.estampas.length);
          }
          renderEstampasDtf();
          programarRecalculoDtf(0, true);
        }
      });

      document.getElementById('btnLimpiarDtf')?.addEventListener('click', () => {
        dtfMetroTouched = false;
        dtfBajadasTouched = false;
        if (metroEl) {
          metroEl.value = String(costoMetroDefault);
          metroEl.removeAttribute('aria-invalid');
        }
        if (prendasEl) {
          prendasEl.value = '1';
          prendasEl.removeAttribute('aria-invalid');
        }
        if (bajadasEl) {
          bajadasEl.value = '2';
          bajadasEl.removeAttribute('aria-invalid');
        }
        if (minEl) {
          minEl.checked = false;
          if (minEl.hasAttribute('role')) {
            minEl.setAttribute('aria-checked', 'false');
          }
        }
        mostrarMensajeCalc('', false);
        inicializarEstampasPorDefecto(true);
        renderEstampasDtf();
        programarRecalculoDtf(0, false);
      });

      document.getElementById('btnCopiarDtf')?.addEventListener('click', async () => {
        if (!ultimoWhatsappDtf) return;
        const btn = document.getElementById('btnCopiarDtf');
        try {
          if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
            await navigator.clipboard.writeText(ultimoWhatsappDtf);
          }
          if (btn) {
            btn.textContent = '¡Presupuesto copiado!';
            window.setTimeout(() => { btn.textContent = 'Copiar presupuesto WhatsApp'; }, 2000);
          }
        } catch (ignored) {
          mostrarMensajeCalc('Copiá manualmente:\n' + ultimoWhatsappDtf, false);
        }
      });

      /* ---------- Eventos Sublimación (INTACTOS) ---------- */
      cantInput?.addEventListener('input', (e) => {
        e.target.removeAttribute('aria-invalid');
        mostrarMensajeCalc('', false);
      });
      dimSelect?.addEventListener('change', (e) => {
        e.target.removeAttribute('aria-invalid');
        mostrarMensajeCalc('', false);
      });

      tecSelect?.addEventListener('change', () => {
        mostrarMensajeCalc('', false);
        actualizarPanelPorTecnica();
        if (tecSelect.value === 'DTF') {
          programarRecalculoDtf(0, false);
        } else {
          poblarSelectDimensionPresupuesto();
          recalcularPresupuestoBackend();
        }
      });

      document.getElementById('btnCalcAgregarLinea')?.addEventListener('click', () => {
        mostrarMensajeCalc('', false);
        const dimId = Number(dimSelect?.value || 0);
        const rawCant = cantInput?.value ?? '';
        const cantidad = rawCant === '' ? NaN : Number(rawCant);

        const check = validarLineaPresupuesto({ dimensionId: dimId, cantidad });
        if (!check.valido) {
          const targetEl = check.campo === 'dimensionId' ? dimSelect : cantInput;
          if (targetEl) {
            targetEl.setAttribute('aria-invalid', 'true');
            targetEl.focus();
          }
          mostrarMensajeCalc(check.mensaje, true);
          return;
        }

        dimSelect?.removeAttribute('aria-invalid');
        cantInput?.removeAttribute('aria-invalid');

        const existing = presLineas.find((l) => l.dimensionId === dimId);
        if (existing) {
          existing.cantidad = Math.min(10000, existing.cantidad + cantidad);
        } else {
          presLineas.push({ dimensionId: dimId, cantidad });
        }
        recalcularPresupuestoBackend();
      });

      document.getElementById('btnLimpiarPresupuesto')?.addEventListener('click', () => {
        presLineas = [];
        mostrarMensajeCalc('', false);
        cantInput?.removeAttribute('aria-invalid');
        dimSelect?.removeAttribute('aria-invalid');
        recalcularPresupuestoBackend();
      });

      document.getElementById('btnCopiarPresupuesto')?.addEventListener('click', async () => {
        if (!ultimoWhatsappSub) return;
        const btn = document.getElementById('btnCopiarPresupuesto');
        try {
          if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
            await navigator.clipboard.writeText(ultimoWhatsappSub);
          }
          if (btn) {
            btn.textContent = '¡Presupuesto copiado!';
            window.setTimeout(() => { btn.textContent = 'Copiar presupuesto WhatsApp'; }, 2000);
          }
        } catch (ignored) {
          mostrarMensajeCalc('Copiá manualmente:\n' + ultimoWhatsappSub, false);
        }
      });

      limpiarResultadoPresupuesto();
    });

    window.cargarCalculadoraAdmin = cargarCalculadoraAdmin;
    window.renderCalculadoraAdmin = () => {
      if (dimensionesActuales.length === 0 || tarifasDtfActuales.length === 0) {
        cargarCalculadoraAdmin();
      } else {
        actualizarPanelPorTecnica();
        poblarSelectDimensionPresupuesto();
        renderEstampasDtf();
        programarRecalculoDtf(0, false);
      }
    };
  }

  return {
    COSTO_BAJADA_DTF: COSTO_BAJADA_DTF,
    parsearDimensionMedida: parsearDimensionMedida,
    validarLineaPresupuesto: validarLineaPresupuesto,
    validarPresupuestoDtf: validarPresupuestoDtf,
    calcularResumenDtfLocal: calcularResumenDtfLocal
  };
});
