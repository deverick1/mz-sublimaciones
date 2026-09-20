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

  function actualizarFotoPedidoUI(p) {
    const fotoWrap = document.getElementById('pedidoDrawerFotoWrap');
    const fotoImg = document.getElementById('pedidoDrawerFoto');
    const fotoEmpty = document.getElementById('pedidoDrawerFotoEmpty');
    const fotoEliminar = document.getElementById('pedidoFotoEliminar');

    if (p.fotoDiseno && fotoWrap && fotoImg) {
      fotoImg.src = p.fotoDiseno;
      fotoWrap.style.display = 'block';

      if (fotoEmpty) fotoEmpty.style.display = 'none';

      if (fotoEliminar) fotoEliminar.style.display = 'inline-flex';

      fotoImg.onclick = () => openLightbox(p.fotoDiseno);
    } else {
      if (fotoWrap) fotoWrap.style.display = 'none';
      if (fotoEmpty) fotoEmpty.style.display = 'block';

      if (fotoEliminar) fotoEliminar.style.display = 'none';

      if (fotoImg) {
        fotoImg.src = '';
        fotoImg.onclick = null;
      }
    }
  }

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

    actualizarFotoPedidoUI(p);

    pedidoDrawer?.classList.add('open');
    pedidoDrawerOverlay?.classList.add('open');
  }

  function closePedidoDrawer() {
    pedidoDrawer?.classList.remove('open');
    pedidoDrawerOverlay?.classList.remove('open');
  }

  document.getElementById('pedidoDrawerClose')?.addEventListener('click', closePedidoDrawer);
  pedidoDrawerOverlay?.addEventListener('click', closePedidoDrawer);

  /* Subida manual de la foto de diseño (mientras no esté conectado el envío desde Clientes) */
  document.getElementById('pedidoFotoUploadBtn')?.addEventListener('click', () => {
    document.getElementById('pedidoFotoUpload')?.click();
  });

  document.getElementById('pedidoFotoUpload')?.addEventListener('change', async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file || pedidoDrawerActualId === null) return;

    const p = pedidosData.find(x => x.id === pedidoDrawerActualId);
    if (!p) return;

    try {
      const fotoDiseno = await fileToBase64(file);

      const payload = {
        cliente: p.cliente ? { id: p.cliente.id } : null,
        producto: p.producto ? { id: p.producto.id } : null,
        detalle: p.detalle,
        cantidad: p.cantidad,
        fechaEntrega: p.fechaEntrega,
        monto: p.monto,
        estado: p.estado,
        pagado: p.pagado,
        fotoDiseno
      };

      await apiPut(`/api/pedidos/${p.id}`, payload);
      await recargarTodo();

      // Reabrir el drawer del mismo pedido ya con la foto actualizada
      openPedidoDrawer(p.id);
    } catch (err) {
      alert('No se pudo subir la imagen de diseño. Revisá que exista el endpoint PUT /api/pedidos/{id}.');
    } finally {
      e.target.value = '';
    }
  });

  /* Eliminar imagen de diseño */
  document.getElementById('pedidoFotoEliminar')?.addEventListener('click', async () => {
    if (!pedidoDrawerActualId) return;

    const p = pedidosData.find(x => x.id === pedidoDrawerActualId);
    if (!p) return;

    if (!p.fotoDiseno) {
      alert('Este pedido no tiene una imagen de diseño.');
      return;
    }

    const ok = window.confirm(`¿Eliminar la imagen de diseño del pedido #${p.id}?`);
    if (!ok) return;

    try {
      const payload = {
        cliente: p.cliente ? { id: p.cliente.id } : null,
        producto: p.producto ? { id: p.producto.id } : null,
        detalle: p.detalle,
        cantidad: p.cantidad,
        fechaEntrega: p.fechaEntrega,
        monto: p.monto,
        estado: p.estado,
        pagado: p.pagado,
        fotoDiseno: null
      };

      await apiPut(`/api/pedidos/${p.id}`, payload);
      await recargarTodo();

      const pedidoActualizado = pedidosData.find(x => x.id === p.id);

      if (pedidoActualizado) {
        actualizarFotoPedidoUI(pedidoActualizado);
      } else {
        actualizarFotoPedidoUI({
          ...p,
          fotoDiseno: null
        });
      }

    } catch (err) {
      console.error(err);
      alert('No se pudo eliminar la imagen de diseño. Revisá la conexión con el servidor.');
    }
  });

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

  /* ============ Alta manual de pedido ============ */
  
  const addPedidoOverlay = document.getElementById('addPedidoOverlay');
let pedidoEditId = null;

  function fillPedidoSelects() {
    const selCliente = document.getElementById('pedCliente');
    const selProducto = document.getElementById('pedProducto');

    if (selCliente) {
      const actual = selCliente.value;
      selCliente.innerHTML = '<option value="">Seleccionar cliente...</option>' +
        clientesData.map(c => `<option value="${c.id}">${nombreCompleto(c)}</option>`).join('');
      if (actual) selCliente.value = actual;
    }

    if (selProducto) {
      const actual = selProducto.value;
      selProducto.innerHTML = '<option value="">Sin producto de stock asociado</option>' +
        insumosData.map(i => `<option value="${i.id}">${i.nombre}</option>`).join('');
      if (actual) selProducto.value = actual;
    }
  }
    function fillPedidoForm(p) {
    document.getElementById('pedCliente').value = p.cliente ? p.cliente.id : '';
    document.getElementById('pedProducto').value = p.producto ? p.producto.id : '';
    document.getElementById('pedDetalle').value = p.detalle || '';
    document.getElementById('pedCantidad').value = p.cantidad ?? '';
    document.getElementById('pedMonto').value = p.monto ?? '';
    document.getElementById('pedFechaEntrega').value = p.fechaEntrega || '';
    document.getElementById('pedEstado').value = p.estado || 'pendiente';
    document.getElementById('pedPagado').checked = !!p.pagado;

    const wrap = document.getElementById('pedFotoDisenoPreviewWrap');
    const img = document.getElementById('pedFotoDisenoPreview');
    if (p.fotoDiseno && wrap && img) {
      img.src = p.fotoDiseno;
      wrap.style.display = 'inline-block';
    } else if (wrap) {
      wrap.style.display = 'none';
    }
  }

  function resetPedidoForm() {
    document.getElementById('addPedidoForm')?.reset();
    const wrap = document.getElementById('pedFotoDisenoPreviewWrap');
    if (wrap) wrap.style.display = 'none';
  }

  function openAddPedidoModal(idToEdit) {
  fillPedidoSelects();

  const titulo = document.getElementById('addPedidoTitle');
  const submitBtn = document.getElementById('addPedidoSubmitBtn');

  if (idToEdit) {
    const p = pedidosData.find(x => x.id === Number(idToEdit));
    if (!p) return;
    pedidoEditId = p.id;
    resetPedidoForm();
    fillPedidoForm(p);
    if (titulo) titulo.textContent = `Editar pedido #${p.id}`;
    if (submitBtn) submitBtn.textContent = 'Guardar cambios';
  } else {
    pedidoEditId = null;
    resetPedidoForm();
    if (titulo) titulo.textContent = 'Nuevo pedido';
    if (submitBtn) submitBtn.textContent = 'Guardar pedido';
  }

  addPedidoOverlay?.classList.add('open');
}

  function closeAddPedidoModal() {
    addPedidoOverlay?.classList.remove('open');
  }

  document.getElementById('openAddPedidoBtn')?.addEventListener('click', () => openAddPedidoModal());
  document.getElementById('pedidoDrawerEditar')?.addEventListener('click', () => {
  if (!pedidoDrawerActualId) return;
  openAddPedidoModal(pedidoDrawerActualId);
});
  document.getElementById('addPedidoClose')?.addEventListener('click', closeAddPedidoModal);
  addPedidoOverlay?.addEventListener('click', e => {
    if (e.target === addPedidoOverlay) closeAddPedidoModal();
  });

  document.getElementById('addPedidoForm')?.addEventListener('submit', async e => {
    e.preventDefault();

    const clienteId = document.getElementById('pedCliente').value;
    const productoId = document.getElementById('pedProducto').value;
    const detalle = document.getElementById('pedDetalle').value.trim();
    const cantidad = Number(document.getElementById('pedCantidad').value);
    const monto = Number(document.getElementById('pedMonto').value);
    const fechaEntrega = document.getElementById('pedFechaEntrega').value;
    const estado = document.getElementById('pedEstado').value;
    const pagado = document.getElementById('pedPagado').checked;
    const fotoFile = document.getElementById('pedFotoDiseno')?.files?.[0] || null;

    if (!clienteId || !cantidad || !monto || !fechaEntrega) return;

    try {
      let fotoDiseno;
      if (fotoFile) {
        fotoDiseno = await fileToBase64(fotoFile);
      } else if (pedidoEditId) {
        const wrap = document.getElementById('pedFotoDisenoPreviewWrap');
        const img = document.getElementById('pedFotoDisenoPreview');
        fotoDiseno = (wrap && wrap.style.display !== 'none' && img?.src) ? img.src : null;
      } else {
        fotoDiseno = null;
      }

      const payload = {
        cliente: { id: Number(clienteId) },
        producto: productoId ? { id: Number(productoId) } : null,
        detalle,
        cantidad,
        fechaEntrega,
        monto,
        estado,
        pagado,
        fotoDiseno
      };

      if (pedidoEditId) {
        await apiPut(`/api/pedidos/${pedidoEditId}`, payload);
      } else {
        await apiPost('/api/pedidos', payload);
      }

      await recargarTodo();

      const toast = document.getElementById('pedidoToast');
      if (toast) {
        toast.textContent = pedidoEditId ? 'Pedido actualizado correctamente.' : 'Pedido agregado correctamente.';
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3000);
      }

      if (pedidoEditId && pedidoDrawer?.classList.contains('open')) {
        openPedidoDrawer(pedidoEditId);
      }

      resetPedidoForm();
      setTimeout(closeAddPedidoModal, 700);
    } catch (err) {
      alert(pedidoEditId ? 'No se pudo actualizar el pedido.' : 'No se pudo guardar el pedido. Revisá la conexión con el servidor.');
    }
  });

  function initPedidos() {
    renderPedidos();
  }

  window.renderPedidos = renderPedidos;
  window.openPedidoDrawer = openPedidoDrawer;
  window.closePedidoDrawer = closePedidoDrawer;
  window.initPedidos = initPedidos;
  window.openAddPedidoModal = openAddPedidoModal;
  window.closeAddPedidoModal = closeAddPedidoModal;

  initPedidos();
})();