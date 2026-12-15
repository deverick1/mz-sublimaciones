(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.PedidosHelpers = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const ESTADOS_PENDIENTE_ADMIN = ['pendiente', 'pendiente_pago', 'pendiente_sena', 'confirmado', 'senado'];

  function normalizarEstadoAdmin(estado) {
    const raw = String(estado || 'pendiente').trim().toLowerCase();
    if (raw === 'en_produccion') return 'produccion';
    if (raw === 'pendiente_sena' || raw === 'pendiente_pago') return 'pendiente';
    if (raw === 'senado' || raw === 'pagado_disponible') return 'confirmado';
    return raw;
  }

  function coincideFiltroEstadoPedido(estadoRaw, filtro) {
    const raw = String(estadoRaw || 'pendiente').trim().toLowerCase();
    if (filtro === 'todos') return true;
    if (filtro === 'pendiente') return ESTADOS_PENDIENTE_ADMIN.includes(raw);
    if (filtro === 'produccion') return ['produccion', 'en_produccion'].includes(raw);
    return raw === filtro;
  }

  function formatearNumeroAr(valor) {
    const num = Number(valor || 0);
    if (!Number.isFinite(num)) return '0';
    const redondeado = Math.round(num * 100) / 100;
    const [entero, decimal] = String(redondeado).split('.');
    const enteroConMiles = entero.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return decimal ? `${enteroConMiles},${decimal}` : enteroConMiles;
  }

  function formatearSaldoPendienteTabla(saldo, monto) {
    const s = Number(saldo || 0);
    if (!Number.isFinite(s) || s <= 0) return '';
    const total = Number(monto || 0);
    const pct = total > 0
      ? Math.min(100, Math.max(1, Math.round((s / total) * 100)))
      : 100;
    return `${pct}%/${formatearNumeroAr(s)}`;
  }

  const exportedApi = {
    ESTADOS_PENDIENTE_ADMIN,
    normalizarEstadoAdmin,
    coincideFiltroEstadoPedido,
    formatearSaldoPendienteTabla
  };

  if (typeof document === 'undefined') {
    return exportedApi;
  }

  let pedidosFiltroEstado = 'todos';
  let pedidosBusqueda = '';

  function renderPedidos() {
    const tbody = document.getElementById('pedidosTbody');
    if (!tbody) return;

    const q = pedidosBusqueda.trim().toLowerCase();
    const filtrados = pedidosData.filter(p => {
      const nombreCliente = nombreCompleto(p.cliente).toLowerCase();
      const matchEstado = coincideFiltroEstadoPedido(p.estado, pedidosFiltroEstado);
      const matchQ = !q || String(p.id).includes(q) || productoLabel(p).toLowerCase().includes(q) || nombreCliente.includes(q);
      return matchEstado && matchQ;
    });

    tbody.replaceChildren();
    if (filtrados.length === 0) {
      tbody.innerHTML = '<tr class="empty-row"><td colspan="8">No se encontraron pedidos con ese criterio.</td></tr>';
    } else {
      filtrados.forEach(p => {
        const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
        const saldoTexto = formatearSaldoPendienteTabla(saldo, p.monto);
        const saldoHtml = saldoTexto
          ? `<span class="debt-tag">${saldoTexto}</span>`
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

    if (pending) pending.textContent = pedidosData.filter(p => coincideFiltroEstadoPedido(p.estado, 'pendiente')).length;
    if (production) production.textContent = pedidosData.filter(p => coincideFiltroEstadoPedido(p.estado, 'produccion')).length;
    if (finished) finished.textContent = pedidosData.filter(p => p.estado === 'terminado').length;
    if (delivered) delivered.textContent = pedidosData.filter(p => p.estado === 'entregado').length;
    if (badge) badge.textContent = pedidosData.filter(p => !['entregado', 'cancelado'].includes(String(p.estado || '').toLowerCase())).length;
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

  function construirNombreArchivoMockup(nombreOriginal, cara) {
    const raw = (nombreOriginal || 'diseno').replace(/\\/g, '/').split('/').pop() || 'diseno';
    const dot = raw.lastIndexOf('.');
    const base = (dot > 0 ? raw.slice(0, dot) : raw).trim() || 'diseno';
    const caraSlug = String(cara || 'unica').toLowerCase().replace(/[^a-z0-9_-]/g, '');
    return `mockup-${caraSlug || 'unica'}-${base}.jpg`;
  }

  function crearThumbCard(disenoUrl, altText, captionText) {
    const card = document.createElement('div');
    card.className = 'unit-thumb-card';
    const wrap = document.createElement('div');
    wrap.className = 'unit-thumb-wrap';
    const img = document.createElement('img');
    img.dataset.disenoUrl = disenoUrl;
    img.alt = altText;
    wrap.appendChild(img);
    card.appendChild(wrap);

    const caption = document.createElement('span');
    caption.className = 'unit-thumb-caption';
    caption.textContent = captionText;
    card.appendChild(caption);
    return card;
  }

  function construirUrlDescarga(baseUrl, nombreArchivo) {
    const url = new URL(baseUrl, window.location.origin);
    url.searchParams.set('download', 'true');
    if (nombreArchivo && url.pathname === '/api/pedidos/disenos/privado') {
      url.searchParams.set('filename', nombreArchivo);
    }
    return url.pathname + url.search;
  }

  function extraerNombreDesdeContentDisposition(headerValue, fallback) {
    if (headerValue) {
      const utf8Match = headerValue.match(/filename\*=UTF-8''([^;]+)/i);
      if (utf8Match && utf8Match[1]) {
        try {
          return decodeURIComponent(utf8Match[1].trim());
        } catch (ignored) {
          return utf8Match[1].trim();
        }
      }
      const basicMatch = headerValue.match(/filename="([^"]+)"|filename=([^;]+)/i);
      const matched = (basicMatch?.[1] || basicMatch?.[2] || '').trim();
      if (matched) return matched;
    }
    return fallback || 'diseno';
  }

  async function descargarArchivoDiseno(baseUrl, nombreArchivo, triggerEl) {
    if (!baseUrl || triggerEl?.dataset.downloading === '1') return;

    if (triggerEl) {
      triggerEl.dataset.downloading = '1';
      triggerEl.disabled = true;
      triggerEl.setAttribute('aria-busy', 'true');
    }

    try {
      const urlDescarga = construirUrlDescarga(baseUrl, nombreArchivo);
      const response = await apiRequest(urlDescarga, {}, 'Error al descargar el diseño');
      const blob = await response.blob();
      const resolvedName = extraerNombreDesdeContentDisposition(
        response.headers.get('content-disposition'),
        nombreArchivo
      );
      const objectUrl = URL.createObjectURL(blob);
      const tempLink = document.createElement('a');
      tempLink.href = objectUrl;
      tempLink.download = resolvedName;
      tempLink.style.display = 'none';
      document.body.appendChild(tempLink);
      tempLink.click();
      tempLink.remove();
      setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
    } catch (err) {
      window.mostrarAvisoAdmin?.(err?.message || 'No se pudo descargar el archivo de diseño.', 'error');
    } finally {
      if (triggerEl) {
        delete triggerEl.dataset.downloading;
        triggerEl.disabled = false;
        triggerEl.removeAttribute('aria-busy');
      }
    }
  }

  async function cargarPreviewsDiseno() {
    const images = pedidoDrawer?.querySelectorAll('[data-diseno-url]:not([data-preview-loaded="1"])') || [];
    await Promise.all([...images].map(async image => {
      image.dataset.previewLoaded = '1';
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
        delete image.dataset.previewLoaded;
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

          const tieneDescargaPrivada = typeof arch.descargaUrl === 'string'
            && arch.descargaUrl.startsWith('/api/pedidos/disenos/privado');
          const tienePreviewPrivada = typeof arch.previewDescargaUrl === 'string'
            && arch.previewDescargaUrl.startsWith('/api/pedidos/disenos/privado');
          const esImagen = !arch.contentType || arch.contentType.toLowerCase().startsWith('image/');
          if (tienePreviewPrivada || (tieneDescargaPrivada && esImagen)) {
            const thumbsPair = document.createElement('div');
            thumbsPair.className = 'unit-thumbs-pair';
            if (tienePreviewPrivada) {
              thumbsPair.appendChild(
                crearThumbCard(arch.previewDescargaUrl, `Mockup ${arch.cara || 'UNICA'}`, 'Mockup')
              );
            }
            if (tieneDescargaPrivada && esImagen) {
              thumbsPair.appendChild(
                crearThumbCard(arch.descargaUrl, `Diseño ${arch.cara || 'UNICA'}`, 'Original')
              );
            }
            row.appendChild(thumbsPair);
          }

          const meta = document.createElement('div');
          meta.className = 'unit-design-meta';

          const archTitle = document.createElement('div');
          archTitle.className = 'unit-label';
          archTitle.textContent = `${arch.cara || 'UNICA'} — ${arch.nombreOriginal || 'Archivo'}`;
          meta.appendChild(archTitle);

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
          meta.appendChild(specs);

          if (tieneDescargaPrivada || tienePreviewPrivada) {
            const actions = document.createElement('div');
            actions.className = 'unit-download-actions';

            if (tieneDescargaPrivada) {
              const downloadBtn = document.createElement('button');
              downloadBtn.type = 'button';
              downloadBtn.className = 'btn-download-diseno';
              downloadBtn.dataset.downloadUrl = arch.descargaUrl;
              downloadBtn.dataset.downloadFilename = arch.nombreOriginal || 'diseno';
              downloadBtn.textContent = 'Descargar original';
              actions.appendChild(downloadBtn);
            }

            if (tienePreviewPrivada) {
              const previewBtn = document.createElement('button');
              previewBtn.type = 'button';
              previewBtn.className = 'btn-download-diseno btn-download-diseno--secondary';
              previewBtn.dataset.downloadUrl = arch.previewDescargaUrl;
              previewBtn.dataset.downloadFilename = construirNombreArchivoMockup(arch.nombreOriginal, arch.cara);
              previewBtn.textContent = 'Descargar mockup';
              actions.appendChild(previewBtn);
            }

            meta.appendChild(actions);
          }

          row.appendChild(meta);
          card.appendChild(row);
        });

        wrapper.appendChild(card);
      });

      detalleEl.appendChild(wrapper);
      cargarPreviewsDiseno();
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
                  ? `<div class="unit-thumbs-pair">
                       ${unidad.previewDisponible
                         ? `<div class="unit-thumb-card">
                              <div class="unit-thumb-wrap"><img data-diseno-url="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}/preview" alt="Mockup unidad ${unidad.numeroUnidad}"></div>
                              <span class="unit-thumb-caption">Mockup</span>
                            </div>`
                         : ''}
                       <div class="unit-thumb-card">
                         <div class="unit-thumb-wrap"><img data-diseno-url="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}" alt="Diseño unidad ${unidad.numeroUnidad}"></div>
                         <span class="unit-thumb-caption">Original</span>
                       </div>
                     </div>
                     <div class="unit-download-actions">
                       <button type="button" class="btn-download-diseno" data-download-url="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}" data-download-filename="${escapeHtml(unidad.nombreArchivo || 'diseno')}" title="Descargar archivo original para producción">
                         <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>Descargar original
                       </button>
                       ${unidad.previewDisponible
                         ? `<button type="button" class="btn-download-diseno btn-download-diseno--secondary" data-download-url="/api/pedidos/${p.id}/items/${item.id}/disenos/${unidad.id}/preview" data-download-filename="${escapeHtml(construirNombreArchivoMockup(unidad.nombreArchivo, 'diseno'))}" title="Descargar previsualización del mockup">
                              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>Descargar mockup
                            </button>`
                         : ''}
                     </div>`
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
        detailRow('Saldo pendiente', saldo > 0 ? formatearSaldoPendienteTabla(saldo, p.monto) : 'Saldado') +
        `<div class="detail-row detail-row--date">
           <label class="dl" for="pedidoFechaEntregaInput">Fecha de entrega</label>
           <div class="dv">
             <form class="drawer-date-control" id="pedidoFechaEntregaForm">
               <input type="date" id="pedidoFechaEntregaInput" class="drawer-date-control__input" value="${escapeHtml(p.fechaEntrega || '')}">
               <button type="submit" class="btn btn-sm primary" id="pedidoFechaEntregaGuardarBtn">Guardar</button>
             </form>
           </div>
         </div>` +
        (p.formaEntrega ? detailRow(
          'Forma de entrega',
          p.formaEntrega === 'envio'
            ? 'Envío a domicilio'
            : (p.formaEntrega === 'digital' ? 'Entrega digital (Mis Descargas)' : 'Retiro en Resistencia')
        ) : '') +
        (p.direccionEntrega ? detailRow('Dirección', escapeHtml(p.direccionEntrega)) : '') +
        (p.notas ? detailRow('Notas del pedido', escapeHtml(p.notas)) : '') +
        detailRow('Cliente', escapeHtml(nombreCompleto(p.cliente))) +
        detailRow('Teléfono', escapeHtml(p.cliente ? (p.cliente.telefono || '—') : '—')) +
        detailRow('Estado del pedido', estadoLabel[p.estado] || p.estado) +
        detailRow('Estado de pago', flagPago);
    }

    const estadoSelect = document.getElementById('pedidoEstadoSelect');
    if (estadoSelect) {
      estadoSelect.value = normalizarEstadoAdmin(p.estado);
    }

    const confirmar = document.getElementById('pedidoConfirmar');
    const avanzar = document.getElementById('pedidoAvanzar');
    const cancelar = document.getElementById('pedidoCancelar');
    const registrarPago = document.getElementById('pedidoRegistrarPago');
    if (confirmar) {
      const puedeIniciar = ['pendiente', 'confirmado', 'senado'].includes(p.estado);
      confirmar.textContent = p.estado === 'confirmado' ? 'Iniciar producción' : 'Confirmar pedido';
      confirmar.style.display = puedeIniciar ? 'inline-flex' : 'none';
    }
    if (avanzar) {
      const estadoNorm = p.estado === 'en_produccion' ? 'produccion' : p.estado;
      const siguiente = {
        produccion: { label: 'Marcar como terminado', endpoint: 'terminar' },
        terminado: { label: 'Marcar como entregado', endpoint: 'entregar' }
      }[estadoNorm];
      avanzar.textContent = siguiente?.label || '';
      avanzar.dataset.endpoint = siguiente?.endpoint || '';
      avanzar.style.display = siguiente ? 'inline-flex' : 'none';
    }
    if (registrarPago) {
      const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
      registrarPago.style.display = (saldo > 0 && p.estado !== 'cancelado') ? 'inline-flex' : 'none';
    }
    if (cancelar) {
      cancelar.style.display = ['pendiente', 'produccion', 'en_produccion', 'confirmado', 'senado', 'pendiente_sena', 'pendiente_pago'].includes(p.estado) ? 'inline-flex' : 'none';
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

  pedidoDrawer?.addEventListener('click', e => {
    const btn = e.target.closest('.btn-download-diseno[data-download-url]');
    if (!btn) return;
    e.preventDefault();
    descargarArchivoDiseno(btn.dataset.downloadUrl, btn.dataset.downloadFilename || 'diseno', btn);
  });

  pedidoDrawer?.addEventListener('submit', async e => {
    const form = e.target.closest('#pedidoFechaEntregaForm');
    if (!form || !pedidoDrawerActualId) return;
    e.preventDefault();

    const pedidoId = pedidoDrawerActualId;
    const inputEl = document.getElementById('pedidoFechaEntregaInput');
    const saveBtn = document.getElementById('pedidoFechaEntregaGuardarBtn');
    const valor = inputEl ? inputEl.value.trim() : '';

    if (saveBtn) saveBtn.disabled = true;
    try {
      await apiPut(`/api/pedidos/${pedidoId}/fecha-entrega`, { fechaEntrega: valor || null });
      await recargarTodo();
      openPedidoDrawer(pedidoId);
      window.mostrarAvisoAdmin?.(
        valor
          ? `Fecha de entrega del pedido #${pedidoId} guardada (${fmtFecha(valor)}).`
          : `Fecha de entrega del pedido #${pedidoId} fijada como "A coordinar".`,
        'success'
      );
    } catch (err) {
      window.mostrarAvisoAdmin?.(err?.message || 'No se pudo guardar la fecha de entrega.', 'error');
    } finally {
      if (saveBtn && saveBtn.isConnected) saveBtn.disabled = false;
    }
  });

  document.getElementById('pedidoEstadoGuardarBtn')?.addEventListener('click', async e => {
    if (!pedidoDrawerActualId) return;
    const pedidoId = pedidoDrawerActualId;
    const selectEl = document.getElementById('pedidoEstadoSelect');
    const nuevoEstado = selectEl ? selectEl.value : '';
    if (!nuevoEstado) return;

    const btn = e.currentTarget;
    btn.disabled = true;
    try {
      await apiPut(`/api/pedidos/${pedidoId}/estado`, { estado: nuevoEstado });
      await recargarTodo();
      openPedidoDrawer(pedidoId);
      window.mostrarAvisoAdmin?.(
        `Estado del pedido #${pedidoId} actualizado a ${estadoLabel[nuevoEstado] || nuevoEstado}.`,
        'success'
      );
    } catch (err) {
      window.mostrarAvisoAdmin?.(err?.message || 'No se pudo actualizar el estado del pedido.', 'error');
    } finally {
      btn.disabled = false;
    }
  });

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
    const yaConfirmado = pedido && pedido.estado === 'confirmado';
    const tieneArticulosCatalogo = !yaConfirmado && pedido && Array.isArray(pedido.items) && pedido.items.length > 0;
    const ok = await window.confirmarAccionAdmin({
      titulo: tieneArticulosCatalogo ? `Confirmar pedido #${pedidoId}` : `Iniciar producción #${pedidoId}`,
      mensaje: tieneArticulosCatalogo
        ? `¿Confirmar el pedido #${pedidoId}? Se validará y descontará el stock de sus productos.`
        : `¿Iniciar la producción del pedido #${pedidoId}?`,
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

  return exportedApi;
});