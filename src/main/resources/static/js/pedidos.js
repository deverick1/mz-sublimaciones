(() => {
  let pedidosFiltroEstado = 'todos';
  let pedidosBusqueda = '';

  function renderPedidos() {
    const tbody = document.getElementById('pedidosTbody');
    if (!tbody) return;

    const q = pedidosBusqueda.trim().toLowerCase();
    const filtrados = pedidosData.filter(p => {
      const nombreCliente = nombreCompleto(p.cliente).toLowerCase();
      const matchEstado = pedidosFiltroEstado === 'todos' ? p.estado !== 'pendiente_pago' : p.estado === pedidosFiltroEstado;
      const matchQ = !q || String(p.id).includes(q) || productoLabel(p).toLowerCase().includes(q) || nombreCliente.includes(q);
      return matchEstado && matchQ;
    });

    tbody.innerHTML = '';
    if (filtrados.length === 0) {
      tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No se encontraron pedidos con ese criterio.</td></tr>';
    } else {
      filtrados.forEach(p => {
        const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
        const saldoHtml = saldo > 0
          ? `<span class="debt-tag">${fmtMoney(saldo)}</span>`
          : '<span class="pay-flag si">Saldado</span>';
        const tr = document.createElement('tr');
        tr.className = 'clickable';
        tr.innerHTML = `
          <td class="id-cell">#${p.id}</td>
          <td>${escapeHtml(nombreCompleto(p.cliente))}</td>
          <td>${escapeHtml(productoLabel(p))}</td>
          <td class="mono">${p.cantidad}</td>
          <td>${fmtFecha(p.fechaEntrega)}</td>
          <td class="mono">${fmtMoney(p.monto)}</td>
          <td class="mono">${saldoHtml}</td>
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
    if (badge) badge.textContent = pedidosData.filter(p => !['entregado', 'cancelado', 'pendiente_pago'].includes(p.estado)).length;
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
  let pedidoDisenoObjectUrls = [];

  function liberarPreviewsDiseno() {
    pedidoDisenoObjectUrls.forEach(url => URL.revokeObjectURL(url));
    pedidoDisenoObjectUrls = [];
  }

  async function cargarPreviewsDiseno() {
    const images = pedidoDrawer?.querySelectorAll('[data-diseno-url]') || [];
    await Promise.all([...images].map(async image => {
      try {
        const response = await apiRequest(image.dataset.disenoUrl, {}, 'Error al cargar el diseño');
        const previewUrl = URL.createObjectURL(await response.blob());
        if (!image.isConnected) {
          URL.revokeObjectURL(previewUrl);
          return;
        }
        pedidoDisenoObjectUrls.push(previewUrl);
        image.src = previewUrl;
        image.onclick = () => openLightbox(previewUrl);
      } catch (error) {
        if (image.isConnected) {
          image.alt = 'No se pudo cargar el archivo de diseño';
          image.closest('.pedido-unit-design')?.classList.add('is-unavailable');
        }
      }
    }));
  }

  function actualizarFotoPedidoUI(p) {
    const fotoWrap = document.getElementById('pedidoDrawerFotoWrap');
    const fotoImg = document.getElementById('pedidoDrawerFoto');
    const fotoEmpty = document.getElementById('pedidoDrawerFotoEmpty');

    if (p.fotoDiseno && fotoWrap && fotoImg) {
      fotoImg.src = p.fotoDiseno;
      fotoWrap.style.display = 'flex';

      if (fotoEmpty) fotoEmpty.style.display = 'none';

      fotoImg.onclick = () => openLightbox(p.fotoDiseno);
    } else {
      if (fotoWrap) fotoWrap.style.display = 'none';
      if (fotoEmpty) fotoEmpty.style.display = 'block';

      if (fotoImg) {
        fotoImg.src = '';
        fotoImg.onclick = null;
      }
    }
  }

  function openPedidoDrawer(pedidoId) {
    const p = pedidosData.find(x => x.id === Number(pedidoId));
    if (!p) return;

    liberarPreviewsDiseno();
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
      const items = Array.isArray(p.items) ? p.items : [];
      const itemsDetalle = items.map(item => {
        const notas = item.notas
          ? `<div class="pedido-item-nota">Nota: ${escapeHtml(item.notas)}</div>`
          : '';
        let badgeVariante = '';
        if (item.talle && item.color) {
          const talleText = (item.nombreProducto && item.nombreProducto.toLowerCase().includes('remera'))
            ? `TALLE ${escapeHtml(item.talle)}`
            : escapeHtml(item.talle);
          badgeVariante = ` <span class="badge-item-variante">${escapeHtml(item.color)} • ${talleText}</span>`;
        } else if (item.color) {
          badgeVariante = ` <span class="badge-item-variante">${escapeHtml(item.color)}</span>`;
        } else if (item.talle) {
          badgeVariante = ` <span class="badge-item-variante">${escapeHtml(item.talle)}</span>`;
        }
        const unidades = Array.isArray(item.disenos) ? item.disenos : [];
        const detallesUnidad = unidades.length > 0 ? `
          <div class="pedido-units-container">
            ${unidades.map(unidad => `
              <div class="pedido-unit-design">
                <span class="unit-label">Unidad ${unidad.numeroUnidad}${unidad.notas ? ` — ${escapeHtml(unidad.notas)}` : ''}</span>
                ${unidad.disponible
                  ? `<div class="unit-thumb-wrap"><img data-diseno-url="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}" alt="Diseño unidad ${unidad.numeroUnidad}"></div>
                     <a href="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}" download="${escapeHtml(unidad.nombreArchivo || 'diseno')}" target="_blank" class="btn-download-diseno" title="Descargar archivo original para producción">
                       <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="vertical-align:middle;margin-right:4px;"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>Descargar original
                     </a>`
                  : `<small class="unit-msg">${unidad.nombreArchivo ? 'Diseño eliminado por vencimiento' : 'Sin archivo adjunto'}</small>`}
                ${unidad.fechaExpiracion
                  ? `<small class="unit-exp">Retención hasta ${escapeHtml(new Date(unidad.fechaExpiracion).toLocaleString('es-AR'))}</small>`
                  : ''}
              </div>
            `).join('')}
          </div>
        ` : '';

        return `
          <div class="pedido-articulo-card">
            <div class="pedido-articulo-header">
              <span class="articulo-titulo"><strong>${item.cantidad}×</strong> ${escapeHtml(item.nombreProducto)}${badgeVariante}</span>
              <span class="articulo-precio">${fmtMoney(item.precioUnitario * item.cantidad)}</span>
            </div>
            ${notas}
            ${detallesUnidad}
          </div>
        `;
      }).join('');

      const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
      const totalPagado = p.totalPagado != null ? p.totalPagado : (p.pagado ? p.monto : Math.max(0, p.monto - saldo));
      let flagPago = '<span class="pay-flag no">Pendiente de pago</span>';
      if (p.pagado || saldo === 0) {
        flagPago = '<span class="pay-flag si">Pagado</span>';
      } else if (totalPagado > 0) {
        flagPago = `<span class="pay-flag senia">Señado (resta ${fmtMoney(saldo)})</span>`;
      }

      detalle.innerHTML =
        detailRow('Producto / detalle', escapeHtml(productoLabel(p))) +
        (itemsDetalle ? detailRow('Artículos del pedido', itemsDetalle, 'detail-row--block') : '') +
        detailRow('Cantidad', `${p.cantidad} unid.`) +
        detailRow('Precio unitario', fmtMoney(precioUnitario)) +
        detailRow('Monto total', fmtMoney(p.monto)) +
        detailRow('Total abonado', fmtMoney(totalPagado)) +
        detailRow('Saldo pendiente', fmtMoney(saldo)) +
        detailRow('Fecha de entrega', fmtFecha(p.fechaEntrega)) +
        (p.formaEntrega ? detailRow(
          'Forma de entrega',
          p.formaEntrega === 'envio' ? 'Envío a domicilio' : 'Retiro en Resistencia'
        ) : '') +
        (p.direccionEntrega ? detailRow('Dirección', escapeHtml(p.direccionEntrega)) : '') +
        (p.notas ? detailRow('Notas del pedido', escapeHtml(p.notas)) : '') +
        detailRow('Cliente', escapeHtml(nombreCompleto(p.cliente))) +
        detailRow('Teléfono', escapeHtml(p.cliente ? (p.cliente.telefono || '—') : '—')) +
        detailRow('Estado del pedido', estadoLabel[p.estado] || p.estado) +
        detailRow('Estado de pago', flagPago);
    }

    const confirmar = document.getElementById('pedidoConfirmar');
    const avanzar = document.getElementById('pedidoAvanzar');
    const cancelar = document.getElementById('pedidoCancelar');
    const registrarPago = document.getElementById('pedidoRegistrarPago');
    if (confirmar) {
      confirmar.style.display = p.estado === 'pendiente' ? 'inline-flex' : 'none';
    }
    if (avanzar) {
      const siguiente = {
        produccion: { label: 'Marcar como terminado', endpoint: 'terminar' },
        terminado: { label: 'Marcar como entregado', endpoint: 'entregar' }
      }[p.estado];
      avanzar.textContent = siguiente?.label || '';
      avanzar.dataset.endpoint = siguiente?.endpoint || '';
      avanzar.style.display = siguiente ? 'inline-flex' : 'none';
    }
    if (registrarPago) {
      const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
      registrarPago.style.display = (saldo > 0 && p.estado !== 'cancelado') ? 'inline-flex' : 'none';
    }
    if (cancelar) {
      cancelar.style.display = ['pendiente', 'produccion', 'pendiente_pago'].includes(p.estado) ? 'inline-flex' : 'none';
    }

    actualizarFotoPedidoUI(p);
    cargarPreviewsDiseno();

    pedidoDrawer?.classList.add('open');
    pedidoDrawerOverlay?.classList.add('open');
  }

  function closePedidoDrawer() {
    liberarPreviewsDiseno();
    pedidoDrawer?.classList.remove('open');
    pedidoDrawerOverlay?.classList.remove('open');
  }

  document.getElementById('pedidoDrawerClose')?.addEventListener('click', closePedidoDrawer);
  pedidoDrawerOverlay?.addEventListener('click', closePedidoDrawer);

  document.getElementById('pedidoRegistrarPago')?.addEventListener('click', () => {
    if (!pedidoDrawerActualId) return;
    const pedido = pedidosData.find(p => p.id === pedidoDrawerActualId);
    if (!pedido) return;
    closePedidoDrawer();
    if (typeof window.prepararPagoParaPedido === 'function') {
      window.prepararPagoParaPedido(pedido.id, pedido.cliente ? pedido.cliente.id : null);
    }
  });

  document.getElementById('pedidoConfirmar')?.addEventListener('click', async () => {
    if (!pedidoDrawerActualId) return;
    const pedidoId = pedidoDrawerActualId;
    const pedido = pedidosData.find(p => p.id === pedidoId);
    const tieneArticulosCatalogo = pedido && Array.isArray(pedido.items) && pedido.items.length > 0;
    const ok = window.confirm(
      tieneArticulosCatalogo
        ? `¿Confirmar el pedido #${pedidoId}? Se validará y descontará el stock de sus productos.`
        : `¿Iniciar la producción del pedido #${pedidoId}? Este pedido no tiene artículos vinculados al stock del catálogo.`
    );
    if (!ok) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/confirmar`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      alert(err.message || 'No se pudo confirmar el pedido.');
    }
  });

  document.getElementById('pedidoAvanzar')?.addEventListener('click', async e => {
    if (!pedidoDrawerActualId) return;
    const button = e.currentTarget;
    const endpoint = button.dataset.endpoint;
    if (!endpoint) return;

    const pedidoId = pedidoDrawerActualId;
    const esEntrega = endpoint === 'entregar';
    const confirmacion = esEntrega
      ? `¿Marcar el pedido #${pedidoId} como entregado?`
      : `¿Marcar el pedido #${pedidoId} como terminado?`;
    if (!window.confirm(confirmacion)) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/${endpoint}`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      alert(err.message || 'No se pudo avanzar el estado del pedido.');
    }
  });

  document.getElementById('pedidoCancelar')?.addEventListener('click', async () => {
    if (!pedidoDrawerActualId) return;
    const pedidoId = pedidoDrawerActualId;
    const pedido = pedidosData.find(p => p.id === pedidoId);
    if (!pedido) return;

    const mensaje = pedido.estado === 'produccion'
      ? `¿Cancelar el pedido #${pedidoId}? El stock descontado será repuesto.`
      : `¿Cancelar el pedido #${pedidoId}?`;
    if (!window.confirm(mensaje)) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/cancelar`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      alert(err.message || 'No se pudo cancelar el pedido.');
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
      alert(err.message || 'No se pudo eliminar el pedido.');
    }
  });

  /* ============ Alta manual de pedido ============ */
  const addPedidoOverlay = document.getElementById('addPedidoOverlay');

  function fillPedidoSelects() {
    const selCliente = document.getElementById('pedCliente');
    const selProducto = document.getElementById('pedProducto');

    if (selCliente) {
      const actual = selCliente.value;
      selCliente.innerHTML = '<option value="">Seleccionar cliente...</option>' +
        clientesData.map(c => `<option value="${c.id}">${escapeHtml(nombreCompleto(c))}</option>`).join('');
      if (actual) selCliente.value = actual;
    }

    if (selProducto) {
      const actual = selProducto.value;
      selProducto.innerHTML = '<option value="">Sin producto de stock asociado</option>' +
        insumosData.map(i => `<option value="${i.id}">${escapeHtml(i.nombre)}</option>`).join('');
      if (actual) selProducto.value = actual;
    }
  }

  function openAddPedidoModal() {
    fillPedidoSelects();
    addPedidoOverlay?.classList.add('open');
  }

  function closeAddPedidoModal() {
    addPedidoOverlay?.classList.remove('open');
  }

  document.getElementById('openAddPedidoBtn')?.addEventListener('click', openAddPedidoModal);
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
    const pagado = document.getElementById('pedPagado').checked;

    if (!clienteId || !cantidad || !monto || !fechaEntrega) return;

    try {
      await apiPost('/api/pedidos', {
        cliente: { id: Number(clienteId) },
        producto: productoId ? { id: Number(productoId) } : null,
        detalle,
        cantidad,
        fechaEntrega,
        monto,
        pagado
      });

      await recargarTodo();

      const toast = document.getElementById('pedidoToast');
      if (toast) {
        toast.textContent = 'Pedido agregado correctamente.';
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3000);
      }

      e.target.reset();
      setTimeout(closeAddPedidoModal, 700);
    } catch (err) {
      alert('No se pudo guardar el pedido. Revisá la conexión con el servidor.');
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