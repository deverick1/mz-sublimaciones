(() => {
  function fillPagoClientes() {
    const sel = document.getElementById('pagoCliente');
    if (!sel) return;

    const seleccionado = sel.value;
    sel.innerHTML = '<option value="">Seleccionar cliente...</option>' +
      clientesData.map(c => `<option value="${c.id}">${nombreCompleto(c)}</option>`).join('');

    if (seleccionado) sel.value = seleccionado;
  }

  function fillPagoPedidos(clienteId) {
    const sel = document.getElementById('pagoPedido');
    if (!sel) return;

    if (!clienteId) {
      sel.innerHTML = '<option value="">Elegí primero un cliente</option>';
      return;
    }

    const pendientes = pedidosData.filter(p => p.cliente && p.cliente.id === Number(clienteId) && !p.pagado);
    if (pendientes.length === 0) {
      sel.innerHTML = '<option value="">Sin pedidos pendientes de pago</option>';
      return;
    }

    sel.innerHTML = pendientes.map(p => `<option value="${p.id}">#${p.id} — ${productoLabel(p)} (${fmtMoney(p.monto)})</option>`).join('');
    const montoEl = document.getElementById('pagoMonto');
    if (montoEl) montoEl.value = pendientes[0].monto;
  }

  function renderRecentPayments() {
    const wrap = document.getElementById('recentPayList');
    if (!wrap) return;

    wrap.innerHTML = '';
    if (pagosData.length === 0) {
      wrap.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Todavía no hay pagos registrados.</div>';
      return;
    }

    pagosData.slice(0, 10).forEach(p => {
      const row = document.createElement('div');
      row.className = 'recent-pay-item';
      row.innerHTML = `
        <div>
          <div class="rp-cliente">${nombreCompleto(p.cliente)}</div>
          <div class="rp-meta">${p.pedido ? '#' + p.pedido.id + ' · ' : ''}${p.metodo} · ${fmtFecha(p.fecha)}</div>
          ${p.comprobante ? `<button type="button" class="btn-ver-comprobante" data-ver-comprobante="${p.id}">Ver comprobante</button>` : ''}
        </div>
        <div style="display:flex;align-items:center;gap:10px;">
          <div class="rp-monto">${fmtMoney(p.monto)}</div>
          <button class="icon-btn" title="Eliminar pago" data-pago-id="${p.id}">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/></svg>
          </button>
        </div>
      `;
      wrap.appendChild(row);
    });
  }

  document.getElementById('pagoCliente')?.addEventListener('change', e => fillPagoPedidos(e.target.value));
  document.getElementById('pagoPedido')?.addEventListener('change', e => {
    const p = pedidosData.find(x => x.id === Number(e.target.value));
    if (p) document.getElementById('pagoMonto').value = p.monto;
  });

  document.getElementById('recentPayList')?.addEventListener('click', async e => {
    const verBtn = e.target.closest('[data-ver-comprobante]');
    if (verBtn) {
      const id = Number(verBtn.dataset.verComprobante);
      const p = pagosData.find(x => x.id === id);
      if (p && p.comprobante) openLightbox(p.comprobante);
      return;
    }

    const btn = e.target.closest('[data-pago-id]');
    if (!btn) return;

    const id = Number(btn.dataset.pagoId);
    const p = pagosData.find(x => x.id === id);
    if (!p) return;

    const ok = window.confirm(`¿Eliminar el pago de ${nombreCompleto(p.cliente)} por ${fmtMoney(p.monto)}?`);
    if (!ok) return;

    try {
      await apiDelete(`/api/pagos/${id}`);
      await recargarTodo();
    } catch (err) {
      alert('No se pudo eliminar el pago.');
    }
  });

  document.getElementById('vaciarPagosBtn')?.addEventListener('click', async () => {
    if (pagosData.length === 0) return;
    const ok = window.confirm('¿Vaciar el historial de pagos recientes? Esta acción no se puede deshacer.');
    if (!ok) return;

    try {
      await apiDelete('/api/pagos');
      await cargarPagos();
      renderRecentPayments();
    } catch (err) {
      alert('No se pudo vaciar el historial de pagos.');
    }
  });

  document.getElementById('pagoForm')?.addEventListener('submit', async e => {
    e.preventDefault();
    const clienteId = document.getElementById('pagoCliente').value;
    const pedidoId = document.getElementById('pagoPedido').value;
    const monto = Number(document.getElementById('pagoMonto').value);
    const metodo = document.getElementById('pagoMetodo').value;
    const fecha = document.getElementById('pagoFecha').value;
    const comprobanteFile = document.getElementById('pagoComprobante')?.files?.[0] || null;

    if (!clienteId || !pedidoId || !monto || !fecha) return;

    try {
      const comprobante = await fileToBase64(comprobanteFile);

      await apiPost('/api/pagos', {
        cliente: { id: Number(clienteId) },
        pedido: { id: Number(pedidoId) },
        monto,
        metodo,
        fecha,
        comprobante
      });

      await recargarTodo();

      const cliente = clienteById(Number(clienteId));
      const toast = document.getElementById('pagoToast');
      if (toast) {
        toast.textContent = `Pago de ${fmtMoney(monto)} registrado para ${nombreCompleto(cliente)}.`;
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3500);
      }

      e.target.reset();
      const fechaEl = document.getElementById('pagoFecha');
      if (fechaEl) fechaEl.value = new Date().toISOString().slice(0, 10);
      document.getElementById('pagoComprobantePreviewWrap').style.display = 'none';
      fillPagoClientes();
    } catch (err) {
      alert('No se pudo registrar el pago. Revisá la conexión con el servidor.');
    }
  });

  window.fillPagoClientes = fillPagoClientes;
  window.fillPagoPedidos = fillPagoPedidos;
  window.renderRecentPayments = renderRecentPayments;

  renderRecentPayments();
  fillPagoClientes();
})();