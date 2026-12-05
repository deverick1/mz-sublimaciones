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

    tbody.replaceChildren();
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
          <td class="id-cell"><button type="button" class="table-row-trigger" aria-label="Ver detalle del pedido #${p.id}">#${p.id}</button></td>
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

    document.querySelectorAll('#pedidosFilters .pill').forEach(p => {
      const active = p === pill;
      p.classList.toggle('active', active);
      p.setAttribute('aria-pressed', String(active));
    });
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

  function crearSpecBadge(texto) {
    const badge = document.createElement('span');
    badge.className = 'badge-item-variante';
    badge.style.marginRight = '6px';
    badge.style.marginBottom = '4px';
    badge.style.display = 'inline-block';
    badge.textContent = texto;
    return badge;
  }

  async function cargarEspecificacionesTaller(pedidoId) {
    const detalleEl = document.getElementById('pedidoDrawerDetalle');
    if (!detalleEl || !pedidoId || typeof apiRequest !== 'function') return;

    try {
      const response = await apiRequest(`/api/pedidos/taller/${encodeURIComponent(pedidoId)}`, {}, 'Sin detalle de taller');
      if (!response || !response.ok) return;
      const detalleTaller = await response.json();
      if (!detalleTaller || !Array.isArray(detalleTaller.items) || pedidoDrawerActualId !== Number(pedidoId)) return;

      const itemsConArchivos = detalleTaller.items.filter((it) => Array.isArray(it.archivos) && it.archivos.length > 0);
      if (itemsConArchivos.length === 0) return;

      const previo = document.getElementById('pedidoTallerGeometriaBox');
      if (previo) previo.remove();

      const wrapper = document.createElement('div');
      wrapper.id = 'pedidoTallerGeometriaBox';
      wrapper.className = 'detail-row detail-row--block';

      const label = document.createElement('span');
      label.className = 'detail-label';
      label.textContent = 'Guía de Taller (Estampa y Ubicación)';
      wrapper.appendChild(label);

      itemsConArchivos.forEach((it) => {
        const card = document.createElement('div');
        card.className = 'pedido-articulo-card';
        card.style.marginTop = '8px';

        const header = document.createElement('div');
        header.className = 'pedido-articulo-header';
        const titulo = document.createElement('strong');
        titulo.textContent = `${it.cantidad || 1}× ${it.nombreProducto || 'Prenda'}`;
        header.appendChild(titulo);
        card.appendChild(header);

        it.archivos.forEach((arch) => {
          const row = document.createElement('div');
          row.className = 'pedido-unit-design';
          row.style.marginTop = '6px';

          const archTitle = document.createElement('div');
          archTitle.className = 'unit-label';
          archTitle.textContent = `${arch.cara || 'UNICA'} — ${arch.nombreOriginal || 'Archivo'}`;
          row.appendChild(archTitle);

          const specs = document.createElement('div');
          specs.style.marginTop = '4px';

          if (arch.posXPct != null && arch.posYPct != null) {
            specs.appendChild(crearSpecBadge(`Posición: X ${arch.posXPct}% · Y ${arch.posYPct}%`));
          }
          if (arch.anguloGrados != null) {
            specs.appendChild(crearSpecBadge(`Rotación: ${arch.anguloGrados}°`));
          }
          if (arch.anchoCm != null && arch.altoCm != null) {
            specs.appendChild(crearSpecBadge(`Medida: ${arch.anchoCm} × ${arch.altoCm} cm`));
          }
          if (arch.dpiCalculado != null) {
            specs.appendChild(crearSpecBadge(`Calidad: ${arch.dpiCalculado} DPI`));
          }
          if (specs.childNodes.length === 0) {
            const note = document.createElement('small');
            note.className = 'unit-msg';
            note.textContent = 'Subida directa sin coordenadas del editor.';
            specs.appendChild(note);
          }
          row.appendChild(specs);

          if (typeof arch.descargaUrl === 'string' && arch.descargaUrl.startsWith('/api/pedidos/disenos/privado')) {
            const link = document.createElement('a');
            link.href = arch.descargaUrl;
            link.target = '_blank';
            link.rel = 'noopener noreferrer';
            link.className = 'btn-download-diseno';
            link.style.display = 'inline-block';
            link.style.marginTop = '4px';
            link.textContent = 'Descargar original para producción';
            row.appendChild(link);
          }

          card.appendChild(row);
        });

        wrapper.appendChild(card);
      });

      detalleEl.appendChild(wrapper);
    } catch (ignored) {
      // Pedidos legados sin detalle v3 omiten guía geométrica
    }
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
    cargarEspecificacionesTaller(p.id);

    if (typeof window.openAdminDrawer === 'function') {
      window.openAdminDrawer(pedidoDrawer, pedidoDrawerOverlay, liberarPreviewsDiseno);
    } else {
      pedidoDrawer?.classList.add('open');
      pedidoDrawerOverlay?.classList.add('open');
    }
  }

  function closePedidoDrawer() {
    if (typeof window.closeAdminDrawer === 'function') {
      window.closeAdminDrawer(pedidoDrawer, pedidoDrawerOverlay);
    } else {
      liberarPreviewsDiseno();
      pedidoDrawer?.classList.remove('open');
      pedidoDrawerOverlay?.classList.remove('open');
    }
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
    const ok = await window.confirmarAccionAdmin({
      titulo: tieneArticulosCatalogo ? `Confirmar pedido #${pedidoId}` : `Iniciar producción #${pedidoId}`,
      mensaje: tieneArticulosCatalogo
        ? `¿Confirmar el pedido #${pedidoId}? Se validará y descontará el stock de sus productos.`
        : `¿Iniciar la producción del pedido #${pedidoId}? Este pedido no tiene artículos vinculados al stock del catálogo.`,
      textoConfirmar: tieneArticulosCatalogo ? 'Confirmar pedido' : 'Iniciar producción',
      peligro: false
    });
    if (!ok) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/confirmar`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      window.mostrarAvisoAdmin?.(err.message || 'No se pudo confirmar el pedido.', 'error');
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
    const ok = await window.confirmarAccionAdmin({
      titulo: esEntrega ? 'Marcar como entregado' : 'Marcar como terminado',
      mensaje: confirmacion,
      textoConfirmar: esEntrega ? 'Marcar entregado' : 'Marcar terminado',
      peligro: false
    });
    if (!ok) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/${endpoint}`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      window.mostrarAvisoAdmin?.(err.message || 'No se pudo avanzar el estado del pedido.', 'error');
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
    const ok = await window.confirmarAccionAdmin({
      titulo: `Cancelar pedido #${pedidoId}`,
      mensaje,
      textoConfirmar: 'Cancelar pedido',
      peligro: true
    });
    if (!ok) return;

    try {
      await apiPost(`/api/pedidos/${pedidoId}/cancelar`, {});
      await recargarTodo();
      openPedidoDrawer(pedidoId);
    } catch (err) {
      window.mostrarAvisoAdmin?.(err.message || 'No se pudo cancelar el pedido.', 'error');
    }
  });

  document.getElementById('pedidoDrawerEliminar')?.addEventListener('click', async () => {
    if (!pedidoDrawerActualId) return;
    const ok = await window.confirmarAccionAdmin({
      titulo: `Eliminar pedido #${pedidoDrawerActualId}`,
      mensaje: `¿Eliminar el pedido #${pedidoDrawerActualId}? Esta acción no se puede deshacer.`,
      textoConfirmar: 'Eliminar pedido',
      peligro: true
    });
    if (!ok) return;

    try {
      await apiDelete(`/api/pedidos/${pedidoDrawerActualId}`);
      closePedidoDrawer();
      await recargarTodo();
    } catch (err) {
      window.mostrarAvisoAdmin?.(err.message || 'No se pudo eliminar el pedido.', 'error');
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

  function mostrarErrorPedidoForm(mensaje) {
    const errEl = document.getElementById('pedidoFormError');
    if (errEl) {
      errEl.textContent = mensaje || '';
      errEl.hidden = !mensaje;
    } else if (mensaje) {
      window.mostrarAvisoAdmin?.(mensaje, 'error');
    }
  }

  function openAddPedidoModal() {
    fillPedidoSelects();
    mostrarErrorPedidoForm('');
    if (typeof window.openAdminDialog === 'function') {
      window.openAdminDialog(addPedidoOverlay);
    } else {
      addPedidoOverlay?.showModal?.();
    }
  }

  function closeAddPedidoModal() {
    mostrarErrorPedidoForm('');
    if (typeof window.closeAdminDialog === 'function') {
      window.closeAdminDialog(addPedidoOverlay);
    } else {
      addPedidoOverlay?.close?.();
    }
  }

  document.getElementById('openAddPedidoBtn')?.addEventListener('click', openAddPedidoModal);
  document.getElementById('addPedidoClose')?.addEventListener('click', closeAddPedidoModal);

  document.getElementById('addPedidoForm')?.addEventListener('submit', async e => {
    e.preventDefault();
    mostrarErrorPedidoForm('');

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
      mostrarErrorPedidoForm(err?.message || 'No se pudo guardar el pedido. Revisá la conexión con el servidor.');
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