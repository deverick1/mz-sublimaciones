/* ============================================================
   MZ Sublimaciones — Reportes Financieros, Rentabilidad M08 & Alertas [FIN-02 / M08 / M09]
   ============================================================ */

(() => {
  'use strict';

  let currentPeriod = 'diario';
  let reportData = {
    totalIngresos: 0,
    totalSenias: 0,
    totalPendiente: 0,
    totalFacturado: 0,
    cobrosPorMetodo: {},
    ventasDiarias: [],
    ventasSemanales: [],
    ventasMensuales: []
  };

  let dashboardV3Data = null;
  let notificacionesData = [];

  const fmt = (n) => typeof window.fmtMoney === 'function'
    ? window.fmtMoney(n)
    : '$' + Number(n || 0).toLocaleString('es-AR', { minimumFractionDigits: 0, maximumFractionDigits: 2 });

  function setText(id, value) {
    const el = document.getElementById(id);
    if (el) el.textContent = value;
  }

  function clearContainer(el) {
    while (el.firstChild) {
      el.removeChild(el.firstChild);
    }
  }

  function createRankItem(index, leftText, rightText, widthPct) {
    const item = document.createElement('div');
    item.className = 'rank-item';

    const pos = document.createElement('div');
    pos.className = 'rank-pos';
    pos.textContent = String(index + 1);

    const wrap = document.createElement('div');
    wrap.className = 'rank-bar-wrap';

    const row = document.createElement('div');
    row.className = 'rank-name';

    const left = document.createElement('span');
    left.textContent = leftText;

    const right = document.createElement('span');
    right.className = 'n';
    right.textContent = rightText;

    row.appendChild(left);
    row.appendChild(right);

    const track = document.createElement('div');
    track.className = 'rank-track';
    const fill = document.createElement('div');
    fill.className = 'rank-fill';
    fill.style.width = `${widthPct}%`;
    track.appendChild(fill);

    wrap.appendChild(row);
    wrap.appendChild(track);
    item.appendChild(pos);
    item.appendChild(wrap);
    return item;
  }

  function appendEmptyMessage(container, mensaje) {
    clearContainer(container);
    const empty = document.createElement('div');
    empty.className = 'rep-empty-state';
    empty.textContent = mensaje;
    container.appendChild(empty);
  }

  function renderReportChart() {
    const container = document.getElementById('repChart');
    if (!container) return;

    let periodItems = [];
    if (currentPeriod === 'diario') periodItems = reportData.ventasDiarias || [];
    else if (currentPeriod === 'semanal') periodItems = reportData.ventasSemanales || [];
    else if (currentPeriod === 'mensual') periodItems = reportData.ventasMensuales || [];

    const activeItems = periodItems.filter(d => d && (d.monto > 0 || d.v > 0));

    if (!periodItems.length || (!activeItems.length && periodItems.every(d => (d.monto || d.v || 0) === 0))) {
      appendEmptyMessage(container, 'Sin cobros registrados en este período.');
      return;
    }

    const values = periodItems.map(d => Number(d.monto ?? d.v ?? 0));
    const max = Math.max(...values, 1);
    clearContainer(container);

    periodItems.forEach((d) => {
      const val = Number(d.monto ?? d.v ?? 0);
      const label = String(d.label ?? d.l ?? '');
      const col = document.createElement('div');
      col.className = 'bar-col' + (val === max && val > 0 ? ' best' : '');
      const pct = max > 0 ? (val / max) * 100 : 0;

      const bar = document.createElement('div');
      bar.className = 'bar';
      bar.style.height = `${Math.max(pct, val > 0 ? 4 : 0)}%`;
      bar.title = `${label}: ${fmt(val)}`;

      const labelEl = document.createElement('div');
      labelEl.className = 'd';
      labelEl.textContent = label;

      col.appendChild(bar);
      col.appendChild(labelEl);
      container.appendChild(col);
    });
  }

  function renderFinanzas() {
    const ingresos = Number(reportData.totalIngresos || 0);
    const senias = Number(reportData.totalSenias || 0);
    const pendientes = Number(reportData.totalPendiente || 0);
    const facturado = Number(reportData.totalFacturado || 0);

    setText('repIngresos', fmt(ingresos));
    setText('repSenias', fmt(senias));
    setText('repPendientes', fmt(pendientes));
    setText('repFacturado', fmt(facturado));
    setText('legendCobrado', fmt(ingresos));
    setText('legendPendiente', fmt(pendientes));

    const donut = document.getElementById('donutChart');
    if (!donut) return;

    const total = ingresos + pendientes;
    if (total <= 0) {
      donut.style.background = 'conic-gradient(#E4DDC9 0deg 360deg)';
      return;
    }

    const cobradoDeg = Math.round((ingresos / total) * 360);
    donut.style.background = `conic-gradient(var(--clay, #C66949) 0deg ${cobradoDeg}deg, #F4B44A ${cobradoDeg}deg 360deg)`;
  }

  function renderMetodosPago() {
    const list = document.getElementById('metodosList');
    if (!list) return;

    const metodos = Object.entries(reportData.cobrosPorMetodo || {});
    if (!metodos.length) {
      appendEmptyMessage(list, 'No se registran cobros todavía.');
      return;
    }

    const totalIngresos = Number(reportData.totalIngresos || 1);
    clearContainer(list);

    metodos
      .sort((a, b) => Number(b[1]) - Number(a[1]))
      .forEach(([metodo, monto], idx) => {
        const numeric = Number(monto || 0);
        const pct = Math.min(100, Math.round((numeric / Math.max(totalIngresos, 1)) * 100));
        list.appendChild(createRankItem(idx, String(metodo), `${fmt(numeric)} (${pct}%)`, pct));
      });
  }

  function renderDesgloseRentabilidad(containerId, rows, labelExtractor, countLabelBuilder, emptyText) {
    const container = document.getElementById(containerId);
    if (!container) return;

    if (!Array.isArray(rows) || rows.length === 0) {
      appendEmptyMessage(container, emptyText);
      return;
    }

    const maxFacturado = Math.max(...rows.map(r => Number(r.facturado || 0)), 1);
    clearContainer(container);

    rows.forEach((rowData, idx) => {
      const facturado = Number(rowData.facturado || 0);
      const ganancia = Number(rowData.gananciaNeta || 0);
      const pct = Math.min(100, Math.round((facturado / maxFacturado) * 100));
      container.appendChild(createRankItem(
        idx,
        `${labelExtractor(rowData)} (${countLabelBuilder(rowData)})`,
        `Ganancia ${fmt(ganancia)} / Fact. ${fmt(facturado)}`,
        pct
      ));
    });
  }

  function renderCentroAlertas() {
    const container = document.getElementById('repAlertasStock');
    if (!container) return;

    const alertas = dashboardV3Data?.alertasStock;
    if (!alertas) {
      appendEmptyMessage(container, 'Sin datos de alertas cargados.');
      return;
    }

    const negativos = Array.isArray(alertas.insumosStockNegativo) ? alertas.insumosStockNegativo : [];
    const bajoMinimo = Array.isArray(alertas.insumosBajoMinimo) ? alertas.insumosBajoMinimo : [];
    const pedidos = Array.isArray(alertas.pedidosAProducir) ? alertas.pedidosAProducir : [];

    if (!negativos.length && !bajoMinimo.length && !pedidos.length) {
      appendEmptyMessage(container, 'Sin alertas operativas: stock e insumos al día.');
      return;
    }

    clearContainer(container);

    const addAlertRow = (badgeText, badgeClass, titleText, detailText) => {
      const row = document.createElement('div');
      row.className = 'rep-alert-row';

      const badge = document.createElement('span');
      badge.className = `rep-pill ${badgeClass}`;
      badge.textContent = badgeText;

      const body = document.createElement('div');
      body.className = 'rep-alert-body';

      const strong = document.createElement('strong');
      strong.textContent = titleText;

      const sub = document.createElement('span');
      sub.className = 'rep-alert-meta';
      sub.textContent = detailText;

      body.appendChild(strong);
      body.appendChild(sub);
      row.appendChild(badge);
      row.appendChild(body);
      container.appendChild(row);
    };

    negativos.forEach(i => {
      addAlertRow('Stock negativo', 'rep-pill--danger', i.nombre || 'Insumo', `Actual: ${i.stockActual} (requiere reposición inmediata)`);
    });
    bajoMinimo.forEach(i => {
      addAlertRow('Bajo mínimo', 'rep-pill--warn', i.nombre || 'Insumo', `Actual: ${i.stockActual} / Mínimo: ${i.stockMinimo}`);
    });
    pedidos.forEach(p => {
      addAlertRow('A Producir', 'rep-pill--info', p.codigo || `Pedido #${p.pedidoId}`, `${p.clienteNombre || 'Cliente'} — Estado: ${p.estadoV3 || 'ACTIVO'}`);
    });
  }

  function renderNotificaciones() {
    const container = document.getElementById('repNotificacionesList');
    if (!container) return;

    if (!Array.isArray(notificacionesData) || notificacionesData.length === 0) {
      appendEmptyMessage(container, 'No se registran notificaciones email.');
      return;
    }

    clearContainer(container);

    notificacionesData.slice(0, 8).forEach(notif => {
      const row = document.createElement('div');
      row.className = 'rep-alert-row';

      const badge = document.createElement('span');
      const estado = String(notif.estado || 'PENDIENTE');
      const badgeCls = estado === 'ENVIADO'
        ? 'rep-pill--ok'
        : (estado === 'ERROR' ? 'rep-pill--danger' : 'rep-pill--warn');
      badge.className = `rep-pill ${badgeCls}`;
      badge.textContent = estado;

      const body = document.createElement('div');
      body.className = 'rep-alert-body';

      const strong = document.createElement('strong');
      strong.textContent = `${notif.codigoPedido || `Pedido #${notif.pedidoId}`} — ${notif.tipo || 'EMAIL'}`;

      const sub = document.createElement('span');
      sub.className = 'rep-alert-meta';
      sub.textContent = notif.ultimoError
        ? `${notif.destinatario} · Intentos: ${notif.intentos} · ${notif.ultimoError}`
        : `${notif.destinatario} · Intentos: ${notif.intentos}`;

      body.appendChild(strong);
      body.appendChild(sub);
      row.appendChild(badge);
      row.appendChild(body);

      if (estado !== 'ENVIADO' && notif.id != null) {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'pago-quick-btn rep-retry-btn';
        btn.textContent = 'Reintentar';
        btn.addEventListener('click', () => reintentarNotificacion(notif.id, btn));
        row.appendChild(btn);
      }

      container.appendChild(row);
    });
  }

  async function reintentarNotificacion(id, btn) {
    if (typeof window.apiPost !== 'function') return;
    btn.disabled = true;
    try {
      await window.apiPost(`/api/admin/notificaciones-email/${id}/reintentar`, {});
      await cargarDashboardYNotificaciones();
    } catch (err) {
      mostrarErrorFiltro(err.message || 'No se pudo reintentar la notificación.');
    } finally {
      btn.disabled = false;
    }
  }

  function renderDashboardV3() {
    const resumen = dashboardV3Data?.resumenFinanciero;
    setText('repGananciaNeta', fmt(resumen?.gananciaNetaReal ?? 0));
    setText('repCostoInsumos', fmt(resumen?.totalCostoInsumos ?? 0));
    setText('repMargen', `${Number(resumen?.margenPorcentual ?? 0).toFixed(2)}%`);
    setText('repPedidosActivos', String(resumen?.cantidadPedidosActivos ?? 0));

    renderDesgloseRentabilidad(
      'repTecnicasList',
      dashboardV3Data?.desglosePorTecnica,
      d => String(d.clave || 'NONE'),
      d => `${d.cantidadUnidades ?? 0} u.`,
      'Sin ventas por técnica en el período.'
    );

    renderDesgloseRentabilidad(
      'repCanalesList',
      dashboardV3Data?.desglosePorCanal,
      c => String(c.canal || 'SIN_CANAL'),
      c => `${c.cantidadPedidos ?? 0} ped.`,
      'Sin ventas por canal en el período.'
    );

    renderCentroAlertas();
    renderNotificaciones();
  }

  function mostrarErrorFiltro(mensaje) {
    const errEl = document.getElementById('repFilterError');
    if (!errEl) return;
    if (mensaje) {
      errEl.textContent = mensaje;
      errEl.classList.add('show');
    } else {
      errEl.textContent = '';
      errEl.classList.remove('show');
    }
  }

  function buildRangeQuery() {
    const desdeEl = document.getElementById('repDesde');
    const hastaEl = document.getElementById('repHasta');
    const desde = desdeEl ? desdeEl.value.trim() : '';
    const hasta = hastaEl ? hastaEl.value.trim() : '';

    if (desde && hasta && desde > hasta) {
      mostrarErrorFiltro("La fecha 'desde' no puede ser posterior a 'hasta'.");
      return null;
    }
    mostrarErrorFiltro('');
    const params = new URLSearchParams();
    if (desde) params.set('desde', desde);
    if (hasta) params.set('hasta', hasta);
    const qs = params.toString();
    return qs ? `?${qs}` : '';
  }

  async function cargarDashboardYNotificaciones() {
    if (typeof window.apiGet !== 'function') return;
    const query = buildRangeQuery();
    if (query === null) return;

    const [dashRes, notifRes] = await Promise.allSettled([
      window.apiGet(`/api/reportes/dashboard${query}`),
      window.apiGet('/api/admin/notificaciones-email')
    ]);

    if (dashRes.status === 'fulfilled' && dashRes.value) {
      dashboardV3Data = dashRes.value;
    }
    if (notifRes.status === 'fulfilled' && Array.isArray(notifRes.value)) {
      notificacionesData = notifRes.value;
    }
    renderDashboardV3();
  }

  async function renderReportes() {
    try {
      if (typeof window.apiGet === 'function') {
        const [data] = await Promise.all([
          window.apiGet('/api/reportes/financiero'),
          cargarDashboardYNotificaciones()
        ]);
        if (data && typeof data.totalIngresos === 'number') {
          reportData = data;
        }
      }
    } catch (e) {
      console.warn('No se pudo cargar /api/reportes/financiero, calculando en cliente:', e);
      calcularReportesEnCliente();
    }

    renderFinanzas();
    renderReportChart();
    renderMetodosPago();
  }

  function calcularReportesEnCliente() {
    const pagos = Array.isArray(window.pagosData) ? window.pagosData : [];
    const pedidos = Array.isArray(window.pedidosData) ? window.pedidosData : [];

    const totalIngresos = pagos.reduce((acc, p) => acc + Number(p.monto || 0), 0);
    const totalSenias = pagos
      .filter((p) => p.pedido && Number(p.pedido.saldoRestante || 0) > 0)
      .reduce((acc, p) => acc + Number(p.monto || 0), 0);

    const pedidosActivos = pedidos.filter(
      (p) => p.estado !== 'cancelado' && p.estado !== 'pendiente_pago'
    );
    const totalPendiente = pedidosActivos.reduce((acc, p) => {
      const saldo = p.saldoRestante != null ? Number(p.saldoRestante) : (p.pagado ? 0 : Number(p.monto || 0));
      return acc + Math.max(0, saldo);
    }, 0);
    const totalFacturado = pedidosActivos.reduce((acc, p) => acc + Number(p.monto || 0), 0);

    const cobrosPorMetodo = {};
    pagos.forEach((p) => {
      const m = p.metodo || 'Otro';
      cobrosPorMetodo[m] = (cobrosPorMetodo[m] || 0) + Number(p.monto || 0);
    });

    reportData = {
      totalIngresos: Math.round(totalIngresos * 100) / 100,
      totalSenias: Math.round(totalSenias * 100) / 100,
      totalPendiente: Math.round(totalPendiente * 100) / 100,
      totalFacturado: Math.round(totalFacturado * 100) / 100,
      cobrosPorMetodo,
      ventasDiarias: reportData.ventasDiarias || [],
      ventasSemanales: reportData.ventasSemanales || [],
      ventasMensuales: reportData.ventasMensuales || []
    };
  }

  function downloadBlob(filename, content, type) {
    const blob = new Blob([content], { type });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  }

  document.getElementById('repFiltrarBtn')?.addEventListener('click', () => {
    cargarDashboardYNotificaciones();
  });

  document.getElementById('repLimpiarFiltroBtn')?.addEventListener('click', () => {
    const desdeEl = document.getElementById('repDesde');
    const hastaEl = document.getElementById('repHasta');
    if (desdeEl) desdeEl.value = '';
    if (hastaEl) hastaEl.value = '';
    mostrarErrorFiltro('');
    cargarDashboardYNotificaciones();
  });

  document.getElementById('periodToggle')?.addEventListener('click', (e) => {
    const btn = e.target.closest('button');
    if (!btn) return;

    document.querySelectorAll('#periodToggle button').forEach((b) => b.classList.remove('active'));
    btn.classList.add('active');
    currentPeriod = btn.dataset.period;
    renderReportChart();
  });

  document.getElementById('exportCsvBtn')?.addEventListener('click', () => {
    let periodItems = [];
    if (currentPeriod === 'diario') periodItems = reportData.ventasDiarias || [];
    else if (currentPeriod === 'semanal') periodItems = reportData.ventasSemanales || [];
    else if (currentPeriod === 'mensual') periodItems = reportData.ventasMensuales || [];

    let csv = 'Periodo,Cobrado ($)\n';
    periodItems.forEach((d) => {
      const label = d.label ?? d.l ?? '';
      const val = Number(d.monto ?? d.v ?? 0);
      csv += `"${label}",${val}\n`;
    });
    downloadBlob(`cobros_${currentPeriod}.csv`, csv, 'text/csv;charset=utf-8;');
  });

  document.getElementById('exportInformeBtn')?.addEventListener('click', () => {
    let txt = `Informe Financiero — MZ Sublimaciones\n`;
    txt += `Generado: ${new Date().toLocaleDateString('es-AR')}\n\n`;
    txt += `Total Ingresos Cobrados: ${fmt(reportData.totalIngresos)}\n`;
    txt += `Total Señas Recibidas: ${fmt(reportData.totalSenias)}\n`;
    txt += `Total Saldos Pendientes: ${fmt(reportData.totalPendiente)}\n`;
    txt += `Total Facturado (pedidos en curso): ${fmt(reportData.totalFacturado)}\n`;
    if (dashboardV3Data?.resumenFinanciero) {
      const rf = dashboardV3Data.resumenFinanciero;
      txt += `Costo Insumos (snapshots): ${fmt(rf.totalCostoInsumos)}\n`;
      txt += `Ganancia Neta Real: ${fmt(rf.gananciaNetaReal)} (${Number(rf.margenPorcentual || 0).toFixed(2)}%)\n`;
    }
    txt += `\nCobros por Método de Pago:\n`;
    const metodos = Object.entries(reportData.cobrosPorMetodo || {});
    if (metodos.length) {
      metodos.forEach(([m, v]) => {
        txt += `· ${m}: ${fmt(v)}\n`;
      });
    } else {
      txt += `· Sin cobros registrados.\n`;
    }
    downloadBlob('informe_financiero_mz.txt', txt, 'text/plain;charset=utf-8;');
  });

  window.renderReportes = renderReportes;
  window.renderReportChart = renderReportChart;
  window.renderFinanzas = renderFinanzas;
  window.renderMetodosPago = renderMetodosPago;
})();
