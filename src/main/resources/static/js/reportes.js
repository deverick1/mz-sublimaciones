(() => {
  const periodData = { diario: ventasDiarias, semanal: ventasSemanales, mensual: ventasMensuales };
  let currentPeriod = 'diario';

  function renderReportChart() {
    const container = document.getElementById('repChart');
    if (!container) return;

    const data = (periodData[currentPeriod] || []).filter(d => d && d.v > 0);
    if (!data.length) {
      container.innerHTML = '<div style="display:flex;align-items:center;justify-content:center;height:100%;width:100%;color:var(--text-dim);font-size:13px;">Sin datos de ventas disponibles.</div>';
      return;
    }

    const max = Math.max(...data.map(d => d.v));
    container.innerHTML = '';
    data.forEach(d => {
      const col = document.createElement('div');
      col.className = 'bar-col' + (d.v === max ? ' best' : '');
      const pct = (d.v / max) * 100;
      col.innerHTML = `<div class="bar" style="height:${pct}%"></div><div class="d">${d.l}</div>`;
      container.appendChild(col);
    });
  }

  function renderFinanzas() {
    const ingresos = Number(finanzas.ingresos || 0);
    const costos = Number(finanzas.costos || 0);
    const ganancia = ingresos - costos;
    const donut = document.getElementById('donutChart');

    document.getElementById('repIngresos').textContent = fmtMoney(ingresos);
    document.getElementById('repCostos').textContent = fmtMoney(costos);
    document.getElementById('repGanancia').textContent = fmtMoney(ganancia);
    document.getElementById('repMargen').textContent = ingresos > 0 ? Math.round((ganancia / ingresos) * 100) + '%' : '0%';
    document.getElementById('legendGanancia').textContent = fmtMoney(ganancia);
    document.getElementById('legendCostos').textContent = fmtMoney(costos);

    if (ingresos <= 0 || !donut) {
      if (donut) donut.style.background = 'conic-gradient(#E4DDC9 0deg 360deg)';
      return;
    }

    const gananciaPct = Math.round((ganancia / ingresos) * 360);
    donut.style.background = `conic-gradient(var(--clay) 0deg ${gananciaPct}deg, #D8CDB0 ${gananciaPct}deg 360deg)`;
  }

  function renderRanking() {
    const list = document.getElementById('rankList');
    if (!list) return;

    if (!rankingProductos.length) {
      list.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Sin ranking de productos disponible.</div>';
      return;
    }

    const max = Math.max(...rankingProductos.map(r => r.cantidad));
    list.innerHTML = '';
    rankingProductos.forEach((r, idx) => {
      const pct = Math.round((r.cantidad / max) * 100);
      const item = document.createElement('div');
      item.className = 'rank-item';
      item.innerHTML = `
        <div class="rank-pos">${idx + 1}</div>
        <div class="rank-bar-wrap">
          <div class="rank-name">${r.producto} <span class="n">${r.cantidad} unid.</span></div>
          <div class="rank-track"><div class="rank-fill" style="width:${pct}%"></div></div>
        </div>
      `;
      list.appendChild(item);
    });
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

  document.getElementById('periodToggle')?.addEventListener('click', e => {
    const btn = e.target.closest('button');
    if (!btn) return;

    document.querySelectorAll('#periodToggle button').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    currentPeriod = btn.dataset.period;
    renderReportChart();
  });

  document.getElementById('exportCsvBtn')?.addEventListener('click', () => {
    const data = (periodData[currentPeriod] || []).filter(d => d && d.v > 0);
    let csv = 'Periodo,Ventas (miles $)\n';
    data.forEach(d => { csv += `${d.l},${d.v}\n`; });
    downloadBlob(`ventas_${currentPeriod}.csv`, csv, 'text/csv;charset=utf-8;');
  });

  document.getElementById('exportInformeBtn')?.addEventListener('click', () => {
    let txt = `Informe — Barro & Taza\n`;
    txt += `Generado: ${new Date().toLocaleDateString('es-AR')}\n\n`;
    txt += `Ingresos del mes: ${fmtMoney(finanzas.ingresos)}\n`;
    txt += `Costos estimados: ${fmtMoney(finanzas.costos)}\n`;
    txt += `Ganancia neta: ${fmtMoney(finanzas.ganancia)} (margen ${finanzas.margen}%)\n\n`;
    txt += `Ranking de productos más vendidos:\n`;
    rankingProductos.forEach((r, i) => { txt += `${i + 1}. ${r.producto} — ${r.cantidad} unidades\n`; });
    downloadBlob('informe_barro_y_taza.txt', txt, 'text/plain;charset=utf-8;');
  });

  window.renderReportChart = renderReportChart;
  window.renderFinanzas = renderFinanzas;
  window.renderRanking = renderRanking;

  renderReportChart();
  renderFinanzas();
  renderRanking();
})();
