(() => {
  let pedidosFiltroEstado = 'todos';
  let pedidosBusqueda = '';

  function renderPedidos() {
    const tbody = document.getElementById('pedidosTbody');
    if (!tbody) return;

    const q = pedidosBusqueda.trim().toLowerCase();
    const filtrados = pedidosData.filter(p => {
      const nombreCliente = nombreCompleto(p.cliente).toLowerCase();
      const matchEstado = pedidosFiltroEstado === 'todos' || p.estado === pedidosFiltroEstado;
      const matchQ = !q || String(p.id).includes(q) || productoLabel(p).toLowerCase().includes(q) || nombreCliente.includes(q);
      return matchEstado && matchQ;
    });

    tbody.innerHTML = '';
    if (filtrados.length === 0) {
      tbody.innerHTML = '<tr class="empty-row"><td colspan="7">No se encontraron pedidos con ese criterio.</td></tr>';
    } else {
      filtrados.forEach(p => {
        const tr = document.createElement('tr');
        tr.className = 'clickable';
        tr.innerHTML = `
          <td class="id-cell">#${p.id}</td>
          <td>${nombreCompleto(p.cliente)}</td>
          <td>${productoLabel(p)}</td>
          <td class="mono">${p.cantidad}</td>
          <td>${fmtFecha(p.fechaEntrega)}</td>
          <td class="mono">${fmtMoney(p.monto)}</td>
          <td><span class="status ${p.estado}">${estadoLabel[p.estado] || p.estado}</span></td>
        `;
        tr.addEventListener('click', () => openPedidoDrawer(p.id));
        tbody.appendChild(tr);
      });
    }

    const pending = document.getElementById('kpiPendiente');
    const production = document.getElementById('kpiProduccion');
    const finished = document.getElementById('kpiTerminado');
    const delivered = document.getElementById('kpiEntregado');
    const badge = document.getElementById('navBadgePedidos');

    if (pending) pending.textContent = pedidosData.filter(p => p.estado === 'pendiente').length;
    if (production) production.textContent = pedidosData.filter(p => p.estado === 'produccion').length;
    if (finished) finished.textContent = pedidosData.filter(p => p.estado === 'terminado').length;
    if (delivered) delivered.textContent = pedidosData.filter(p => p.estado === 'entregado').length;
    if (badge) badge.textContent = pedidosData.filter(p => p.estado !== 'entregado').length;
  }

  document.getElementById('pedidosSearch')?.addEventListener('input', e => {
    pedidosBusqueda = e.target.value;
    renderPedidos();
  });

  document.getElementById('pedidosFilters')?.addEventListener('click', e => {
    const pill = e.target.closest('.pill');
    if (!pill) return;

    document.querySelectorAll('#pedidosFilters .pill').forEach(p => p.classList.remove('active'));
    pill.classList.add('active');
    pedidosFiltroEstado = pill.dataset.estado;
    renderPedidos();
  });

  const pedidoDrawer = document.getElementById('pedidoDrawer');
  const pedidoDrawerOverlay = document.getElementById('pedidoDrawerOverlay');
  let pedidoDrawerActualId = null;

  function openPedidoDrawer(pedidoId) {
    const p = pedidosData.find(x => x.id === Number(pedidoId));
    if (!p) return;

    pedidoDrawerActualId = p.id;
    const precioUnitario = p.cantidad > 0 ? Math.round(p.monto / p.cantidad) : p.monto;

    const title = document.getElementById('pedidoDrawerTitulo');
    const cliente = document.getElementById('pedidoDrawerCliente');
    const monto = document.getElementById('pedidoDrawerMonto');
    const estadoBadge = document.getElementById('pedidoDrawerEstado');
    const detalle = document.getElementById('pedidoDrawerDetalle');

    if (title) title.textContent = `Pedido #${p.id}`;
    if (cliente) cliente.textContent = nombreCompleto(p.cliente);
    if (monto) monto.textContent = fmtMoney(p.monto);
    if (estadoBadge) {
      estadoBadge.className = `status ${p.estado}`;
      estadoBadge.textContent = estadoLabel[p.estado] || p.estado;
    }

    if (detalle) {
      detalle.innerHTML =
        detailRow('Producto / detalle', productoLabel(p)) +
        detailRow('Cantidad', `${p.cantidad} unid.`) +
        detailRow('Precio unitario', fmtMoney(precioUnitario)) +
        detailRow('Precio total', fmtMoney(p.monto)) +
        detailRow('Fecha de entrega', fmtFecha(p.fechaEntrega)) +
        detailRow('Cliente', nombreCompleto(p.cliente)) +
        detailRow('Teléfono', p.cliente ? (p.cliente.telefono || '—') : '—') +
        detailRow('Estado del pedido', estadoLabel[p.estado] || p.estado) +
        detailRow('Pago', p.pagado ? '<span class="pay-flag si">Pagado</span>' : '<span class="pay-flag no">Pendiente de pago</span>');
    }

    pedidoDrawer?.classList.add('open');
    pedidoDrawerOverlay?.classList.add('open');
  }

  function closePedidoDrawer() {
    pedidoDrawer?.classList.remove('open');
    pedidoDrawerOverlay?.classList.remove('open');
  }

  document.getElementById('pedidoDrawerClose')?.addEventListener('click', closePedidoDrawer);
  pedidoDrawerOverlay?.addEventListener('click', closePedidoDrawer);

  document.getElementById('pedidoDrawerEliminar')?.addEventListener('click', async () => {
    if (!pedidoDrawerActualId) return;
    const ok = window.confirm(`¿Eliminar el pedido #${pedidoDrawerActualId}? Esta acción no se puede deshacer.`);
    if (!ok) return;

    try {
      await apiDelete(`/api/pedidos/${pedidoDrawerActualId}`);
      closePedidoDrawer();
      await recargarTodo();
    } catch (err) {
      alert('No se pudo eliminar el pedido. Revisá la conexión con el servidor.');
    }
  });

  document.getElementById('vaciarPedidosBtn')?.addEventListener('click', async () => {
    if (pedidosData.length === 0) return;
    const ok = window.confirm('¿Vaciar todos los pedidos? Esta acción no se puede deshacer.');
    if (!ok) return;

    try {
      await apiDelete('/api/pedidos');
      await recargarTodo();
    } catch (err) {
      alert('No se pudieron vaciar los pedidos.');
    }
  });

  function initPedidos() {
    renderPedidos();
  }

  window.renderPedidos = renderPedidos;
  window.openPedidoDrawer = openPedidoDrawer;
  window.closePedidoDrawer = closePedidoDrawer;
  window.initPedidos = initPedidos;

  initPedidos();
})();
