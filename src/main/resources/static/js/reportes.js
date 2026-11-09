/* ============================================================
   MZ Sublimaciones — Reportes Financieros y Estadísticas [FIN-02]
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

  const fmt = (n) => typeof window.fmtMoney === 'function'
    ? window.fmtMoney(n)
    : '$' + Number(n || 0).toLocaleString('es-AR');

  function renderReportChart() {
    const container = document.getElementById('repChart');
    if (!container) return;

    let periodItems = [];
    if (currentPeriod === 'diario') periodItems = reportData.ventasDiarias || [];
    else if (currentPeriod === 'semanal') periodItems = reportData.ventasSemanales || [];
    else if (currentPeriod === 'mensual') periodItems = reportData.ventasMensuales || [];

    const activeItems = periodItems.filter(d => d && (d.monto > 0 || d.v > 0));

    if (!periodItems.length || (!activeItems.length && periodItems.every(d => (d.monto || d.v || 0) === 0))) {
      container.innerHTML = '<div style="display:flex;align-items:center;justify-content:center;height:100%;width:100%;color:var(--text-dim);font-size:13px;">Sin cobros registrados en este período.</div>';
      return;
    }

    const values = periodItems.map(d => Number(d.monto ?? d.v ?? 0));
    const max = Math.max(...values, 1);
    container.innerHTML = '';

    periodItems.forEach((d) => {
      const val = Number(d.monto ?? d.v ?? 0);
      const label = d.label ?? d.l ?? '';
      const col = document.createElement('div');
      col.className = 'bar-col' + (val === max && val > 0 ? ' best' : '');
      const pct = max > 0 ? (val / max) * 100 : 0;
      col.innerHTML = `
        <div class="bar" style="height:${Math.max(pct, val > 0 ? 4 : 0)}%" title="${label}: ${fmt(val)}"></div>
        <div class="d">${label}</div>
      `;
      container.appendChild(col);
    });
  }

  function renderFinanzas() {
    const ingresos = Number(reportData.totalIngresos || 0);
    const senias = Number(reportData.totalSenias || 0);
    const pendientes = Number(reportData.totalPendiente || 0);
    const facturado = Number(reportData.totalFacturado || 0);

    const repIngresos = document.getElementById('repIngresos');
    const repSenias = document.getElementById('repSenias');
    const repPendientes = document.getElementById('repPendientes');
    const repFacturado = document.getElementById('repFacturado');
    const legendCobrado = document.getElementById('legendCobrado');
    const legendPendiente = document.getElementById('legendPendiente');
    const donut = document.getElementById('donutChart');

    if (repIngresos) repIngresos.textContent = fmt(ingresos);
    if (repSenias) repSenias.textContent = fmt(senias);
    if (repPendientes) repPendientes.textContent = fmt(pendientes);
    if (repFacturado) repFacturado.textContent = fmt(facturado);

    if (legendCobrado) legendCobrado.textContent = fmt(ingresos);
    if (legendPendiente) legendPendiente.textContent = fmt(pendientes);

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
      list.innerHTML = '<div style="color:var(--text-dim);font-size:13px;padding:12px 0;">No se registran cobros todavía.</div>';
      return;
    }

    const totalIngresos = Number(reportData.totalIngresos || 1);
    list.innerHTML = '';

    metodos
      .sort((a, b) => b[1] - a[1])
      .forEach(([metodo, monto], idx) => {
        const pct = Math.min(100, Math.round((monto / totalIngresos) * 100));
        const item = document.createElement('div');
        item.className = 'rank-item';
        item.innerHTML = `
          <div class="rank-pos">${idx + 1}</div>
          <div class="rank-bar-wrap">
            <div class="rank-name">
              <span>${metodo}</span>
              <span class="n">${fmt(monto)} (${pct}%)</span>
            </div>
            <div class="rank-track">
              <div class="rank-fill" style="width:${pct}%"></div>
            </div>
          </div>
        `;
        list.appendChild(item);
      });
  }

  async function renderReportes() {
    try {
      if (typeof window.apiGet === 'function') {
        const data = await window.apiGet('/api/reportes/financiero');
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
    txt += `Total Facturado (pedidos en curso): ${fmt(reportData.totalFacturado)}\n\n`;
    txt += `Cobros por Método de Pago:\n`;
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
