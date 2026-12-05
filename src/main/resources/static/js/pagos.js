(() => {
  function fillPagoClientes(clienteSeleccionadoId) {
    const sel = document.getElementById('pagoCliente');
    if (!sel) return;

    const seleccionado = clienteSeleccionadoId !== undefined ? clienteSeleccionadoId : sel.value;
    sel.innerHTML = '<option value="">Seleccionar cliente...</option>' +
      clientesData.map(c => `<option value="${c.id}">${escapeHtml(nombreCompleto(c))}</option>`).join('');

    if (seleccionado) sel.value = String(seleccionado);
  }

  function actualizarResumenPedido(pedido) {
    const resumenBox = document.getElementById('pagoPedidoResumen');
    if (!resumenBox) return;

    if (!pedido) {
      resumenBox.hidden = true;
      return;
    }

    const montoTotal = Number(pedido.monto || 0);
    const saldo = pedido.saldoRestante != null ? Number(pedido.saldoRestante) : (pedido.pagado ? 0 : montoTotal);
    const abonado = pedido.totalPagado != null ? Number(pedido.totalPagado) : Math.max(0, montoTotal - saldo);
    const esPrimerPago = (abonado === 0 || saldo === montoTotal);
    const seniaMinima = Math.round(montoTotal * 0.5 * 100) / 100;

    const totalEl = document.getElementById('pagoResumenTotal');
    const abonadoEl = document.getElementById('pagoResumenAbonado');
    const saldoEl = document.getElementById('pagoResumenSaldo');
    const hintEl = document.getElementById('pagoResumenHint');
    const btnSenia = document.getElementById('pagoBtnCobrarSenia');
    const btnTotal = document.getElementById('pagoBtnCobrarTotal');
    const montoInput = document.getElementById('pagoMonto');

    if (totalEl) totalEl.textContent = fmtMoney(montoTotal);
    if (abonadoEl) abonadoEl.textContent = fmtMoney(abonado);
    if (saldoEl) saldoEl.textContent = fmtMoney(saldo);

    if (hintEl) {
      if (esPrimerPago) {
        hintEl.innerHTML = `⚠️ <strong>Primer pago:</strong> Seña mínima del 50% requerida: <strong>${fmtMoney(seniaMinima)}</strong>.`;
      } else {
        hintEl.innerHTML = `✅ Pedido ya señado. Podés registrar pagos parciales hasta cancelar el saldo restante de <strong>${fmtMoney(saldo)}</strong>.`;
      }
    }

    if (btnSenia) {
      btnSenia.textContent = esPrimerPago
        ? `Cobrar seña mínima 50% (${fmtMoney(seniaMinima)})`
        : `Cobrar seña sugerida (${fmtMoney(Math.min(seniaMinima, saldo))})`;
      btnSenia.onclick = () => {
        if (montoInput) {
          montoInput.value = esPrimerPago ? seniaMinima : Math.min(seniaMinima, saldo);
        }
      };
    }

    if (btnTotal) {
      btnTotal.textContent = `Cobrar saldo restante (${fmtMoney(saldo)})`;
      btnTotal.onclick = () => {
        if (montoInput) {
          montoInput.value = saldo;
        }
      };
    }

    if (montoInput) {
      montoInput.max = saldo;
      montoInput.value = saldo;
    }

    resumenBox.hidden = false;
  }

  function fillPagoPedidos(clienteId, pedidoSeleccionadoId) {
    const sel = document.getElementById('pagoPedido');
    if (!sel) return;

    if (!clienteId) {
      sel.innerHTML = '<option value="">Elegí primero un cliente</option>';
      actualizarResumenPedido(null);
      return;
    }

    const pendientes = pedidosData.filter(p => {
      if (!p.cliente || p.cliente.id !== Number(clienteId)) return false;
      if (p.estado === 'cancelado') return false;
      const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
      return saldo > 0;
    });

    if (pendientes.length === 0) {
      sel.innerHTML = '<option value="">Sin pedidos con saldo pendiente</option>';
      actualizarResumenPedido(null);
      return;
    }

    sel.innerHTML = pendientes.map(p => {
      const saldo = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
      return `<option value="${p.id}">#${p.id} — ${escapeHtml(productoLabel(p))} (Saldo: ${fmtMoney(saldo)})</option>`;
    }).join('');

    let elegido = null;
    if (pedidoSeleccionadoId) {
      sel.value = String(pedidoSeleccionadoId);
      elegido = pendientes.find(x => x.id === Number(pedidoSeleccionadoId));
    }
    if (!elegido && pendientes.length > 0) {
      elegido = pendientes[0];
      sel.value = String(elegido.id);
    }

    actualizarResumenPedido(elegido);
  }

  function toggleMetodoPago(metodo) {
    const req = document.getElementById('pagoReferenciaReq');
    const input = document.getElementById('pagoReferencia');
    const hint = document.getElementById('pagoReferenciaHint');

    const esTransferencia = (metodo || '').toLowerCase() === 'transferencia';
    if (req) req.hidden = !esTransferencia;
    if (input) input.required = esTransferencia;
    if (hint) {
      hint.classList.toggle('is-required', esTransferencia);
      hint.textContent = esTransferencia
        ? 'Obligatorio: ingresá el N° de comprobante o referencia bancaria.'
        : 'Opcional si el pago es en efectivo o tarjeta.';
    }
  }

  function renderRecentPayments() {
    const wrap = document.getElementById('recentPayList');
    if (!wrap) return;

    wrap.replaceChildren();
    if (pagosData.length === 0) {
      wrap.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Todavía no hay pagos registrados.</div>';
      return;
    }

    pagosData.slice(0, 15).forEach(p => {
      const row = document.createElement('div');
      row.className = 'recent-pay-item';
      const refHtml = p.referenciaComprobante
        ? `<span class="rp-ref" title="Referencia de comprobante">Ref: ${escapeHtml(p.referenciaComprobante)}</span>`
        : '';
      const canalHtml = p.canalRecepcion
        ? `<span class="rp-canal">${escapeHtml(p.canalRecepcion)}</span>`
        : '';
      row.innerHTML = `
        <div>
          <div class="rp-cliente">${escapeHtml(nombreCompleto(p.cliente))}</div>
          <div class="rp-meta">
            ${p.pedido ? '#' + p.pedido.id + ' · ' : ''}
            ${escapeHtml(p.metodo || 'Pago')}
            ${canalHtml ? ' · ' + canalHtml : ''}
            ${refHtml ? ' · ' + refHtml : ''}
            · ${fmtFecha(p.fecha)}
          </div>
          ${p.comprobante ? `<button type="button" class="btn-ver-comprobante" data-ver-comprobante="${p.id}">Ver comprobante</button>` : ''}
        </div>
        <div style="display:flex;align-items:center;gap:10px;">
          <div class="rp-monto">${fmtMoney(p.monto)}</div>
          <button type="button" class="icon-btn" title="Eliminar pago" aria-label="Eliminar pago de ${escapeHtml(nombreCompleto(p.cliente))}" data-pago-id="${p.id}">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/></svg>
          </button>
        </div>
      `;
      wrap.appendChild(row);
    });
  }

  function prepararPagoParaPedido(pedidoId, clienteId) {
    if (typeof window.switchView === 'function') {
      window.switchView('pagos');
    }

    const pedido = pedidosData.find(x => x.id === Number(pedidoId));
    const cId = clienteId || (pedido && pedido.cliente ? pedido.cliente.id : null);

    if (cId) {
      fillPagoClientes(cId);
      fillPagoPedidos(cId, pedidoId);
    }

    const form = document.getElementById('pagoForm');
    if (form) form.scrollIntoView({ behavior: 'smooth', block: 'start' });
    document.getElementById('pagoMonto')?.focus();
  }

  document.getElementById('pagoCliente')?.addEventListener('change', e => {
    fillPagoPedidos(e.target.value);
  });

  document.getElementById('pagoPedido')?.addEventListener('change', e => {
    const p = pedidosData.find(x => x.id === Number(e.target.value));
    actualizarResumenPedido(p);
  });

  document.getElementById('pagoMetodo')?.addEventListener('change', e => {
    toggleMetodoPago(e.target.value);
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

    const ok = await window.confirmarAccionAdmin({
      titulo: 'Eliminar pago',
      mensaje: `¿Eliminar el pago de ${nombreCompleto(p.cliente)} por ${fmtMoney(p.monto)}? Se recalculará el saldo del pedido.`,
      textoConfirmar: 'Eliminar pago',
      peligro: true
    });
    if (!ok) return;

    try {
      await apiDelete(`/api/pagos/${id}`);
      await recargarTodo();
    } catch (err) {
      window.mostrarAvisoAdmin?.('No se pudo eliminar el pago.', 'error');
    }
  });

  document.getElementById('vaciarPagosBtn')?.addEventListener('click', async () => {
    if (pagosData.length === 0) return;
    const ok = await window.confirmarAccionAdmin({
      titulo: 'Vaciar historial de pagos',
      mensaje: '¿Vaciar el historial de pagos recientes? Esta acción no se puede deshacer.',
      textoConfirmar: 'Vaciar pagos',
      peligro: true
    });
    if (!ok) return;

    try {
      await apiDelete('/api/pagos');
      await cargarPagos();
      renderRecentPayments();
    } catch (err) {
      window.mostrarAvisoAdmin?.('No se pudo vaciar el historial de pagos.', 'error');
    }
  });

  document.getElementById('pagoForm')?.addEventListener('submit', async e => {
    e.preventDefault();
    const errorEl = document.getElementById('pagoErrorMsg');
    if (errorEl) {
      errorEl.textContent = '';
      errorEl.classList.remove('show');
    }

    const clienteId = document.getElementById('pagoCliente').value;
    const pedidoId = document.getElementById('pagoPedido').value;
    const monto = Number(document.getElementById('pagoMonto').value);
    const metodo = document.getElementById('pagoMetodo').value;
    const canal = document.getElementById('pagoCanal').value;
    const referencia = (document.getElementById('pagoReferencia').value || '').trim();
    const fecha = document.getElementById('pagoFecha').value;
    const comprobanteFile = document.getElementById('pagoComprobante')?.files?.[0] || null;

    if (!clienteId || !pedidoId) {
      if (errorEl) {
        errorEl.textContent = 'Por favor, seleccioná un cliente y un pedido con saldo pendiente.';
        errorEl.classList.add('show');
      }
      return;
    }

    if (!monto || monto <= 0) {
      if (errorEl) {
        errorEl.textContent = 'El monto del pago debe ser mayor a cero.';
        errorEl.classList.add('show');
      }
      return;
    }

    if (metodo.toLowerCase() === 'transferencia' && !referencia) {
      if (errorEl) {
        errorEl.textContent = 'El número de comprobante o referencia es obligatorio para transferencias.';
        errorEl.classList.add('show');
      }
      return;
    }

    if (!fecha) {
      if (errorEl) {
        errorEl.textContent = 'La fecha del pago es obligatoria.';
        errorEl.classList.add('show');
      }
      return;
    }

    try {
      const comprobante = await fileToBase64(comprobanteFile);

      await apiPost('/api/pagos', {
        clienteId: Number(clienteId),
        pedidoId: Number(pedidoId),
        monto,
        metodo,
        canal,
        referencia,
        fecha,
        comprobante
      });

      await recargarTodo();

      const cliente = clienteById(Number(clienteId));
      const toast = document.getElementById('pagoToast');
      if (toast) {
        toast.textContent = `Pago de ${fmtMoney(monto)} registrado correctamente para ${nombreCompleto(cliente)}.`;
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3500);
      }

      e.target.reset();
      const fechaEl = document.getElementById('pagoFecha');
      if (fechaEl) {
        fechaEl.value = typeof window.obtenerFechaLocalIso === 'function'
          ? window.obtenerFechaLocalIso()
          : '';
      }
      const previewWrap = document.getElementById('pagoComprobantePreviewWrap');
      if (previewWrap) previewWrap.style.display = 'none';

      fillPagoClientes();
      actualizarResumenPedido(null);
      toggleMetodoPago('Efectivo');
    } catch (err) {
      if (errorEl) {
        errorEl.textContent = err.message || 'No se pudo registrar el pago. Verificá los datos ingresados.';
        errorEl.classList.add('show');
      } else {
        window.mostrarAvisoAdmin?.(err.message || 'No se pudo registrar el pago.', 'error');
      }
    }
  });

  window.fillPagoClientes = fillPagoClientes;
  window.fillPagoPedidos = fillPagoPedidos;
  window.renderRecentPayments = renderRecentPayments;
  window.prepararPagoParaPedido = prepararPagoParaPedido;

  renderRecentPayments();
  fillPagoClientes();
  toggleMetodoPago(document.getElementById('pagoMetodo')?.value || 'Efectivo');
})();
