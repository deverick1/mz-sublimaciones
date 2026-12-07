(() => {
  function clienteStats(clienteId) {
    const pedidos = pedidosData
      .filter(p => p.cliente && p.cliente.id === clienteId)
      .sort((a, b) => (b.fechaEntrega || '').localeCompare(a.fechaEntrega || ''));
    const saldo = pedidos
      .filter(p => p.estado !== 'cancelado')
      .reduce((s, p) => s + (p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto)), 0);
    return { pedidos, saldo, ultimo: pedidos[0] };
  }

  function renderClientes() {
    const tbody = document.getElementById('clientesTbody');
    if (!tbody) return;

    const q = (document.getElementById('clientesSearch')?.value || '').trim().toLowerCase();
    const filtrados = clientesData.filter(c => {
      const nombre = nombreCompleto(c).toLowerCase();
      const email = (c.email || '').toLowerCase();
      const telefono = c.telefono || '';
      return !q || nombre.includes(q) || email.includes(q) || telefono.includes(q);
    });

    tbody.replaceChildren();
    filtrados.forEach(c => {
      const { pedidos, saldo, ultimo } = clienteStats(c.id);
      const tr = document.createElement('tr');
      tr.className = 'clickable client-row';
      const fullName = nombreCompleto(c);
      tr.innerHTML = `
        <td class="client-name-cell"><button type="button" class="table-row-trigger table-row-trigger--client" aria-label="Ver ficha de ${escapeHtml(fullName)}"><span class="avatar" aria-hidden="true">${escapeHtml(initials(fullName))}</span><span>${escapeHtml(fullName)}</span></button></td>
        <td>${escapeHtml(c.telefono || '—')}</td>
        <td class="mono">${pedidos.length}</td>
        <td>${ultimo ? fmtFecha(ultimo.fechaEntrega) : '—'}</td>
        <td>${saldo > 0 ? `<span class="debt-tag">${fmtMoney(saldo)}</span>` : '<span style="color:var(--success);font-weight:700;">Al día</span>'}</td>
      `;
      tr.addEventListener('click', () => openDrawer(c.id));
      tbody.appendChild(tr);
    });
  }

  const drawer = document.getElementById('clientDrawer');
  const drawerOverlay = document.getElementById('drawerOverlay');
  let drawerActualClienteId = null;

  function openDrawer(clienteId) {
    const c = clienteById(clienteId);
    if (!c) return;

    drawerActualClienteId = c.id;
    const { pedidos } = clienteStats(clienteId);

    const avatar = document.getElementById('drawerAvatar');
    const nombre = document.getElementById('drawerNombre');
    const since = document.getElementById('drawerSince');
    const contact = document.getElementById('drawerContact');
    const hist = document.getElementById('drawerHistorial');

    if (avatar) avatar.textContent = initials(nombreCompleto(c));
    if (nombre) nombre.textContent = nombreCompleto(c);
    if (since) since.textContent = c.fechaAlta ? ('Cliente desde ' + fmtFecha(c.fechaAlta)) : 'Fecha de alta no registrada';
    if (contact) {
      contact.innerHTML = `
        <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.3 1.8.6 2.7a2 2 0 0 1-.4 2.1L8 9.9a16 16 0 0 0 6 6l1.4-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.5 2.7.6a2 2 0 0 1 1.8 2Z"/></svg>${escapeHtml(c.telefono || '—')}</div>
        <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="20" height="16" rx="2"/><path d="m2 7 10 6 10-6"/></svg>${escapeHtml(c.email || 'Sin email registrado')}</div>
        <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z"/><circle cx="12" cy="10" r="3"/></svg>${escapeHtml(c.direccion || 'Sin dirección registrada')}</div>
      `;
    }

    if (hist) {
      hist.replaceChildren();
      if (pedidos.length === 0) {
        hist.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Todavía no tiene pedidos registrados.</div>';
      } else {
        pedidos.forEach(p => {
          const saldoP = p.saldoRestante != null ? p.saldoRestante : (p.pagado ? 0 : p.monto);
          let flagPago = '<span class="pay-flag no">Pendiente de pago</span>';
          if (p.pagado || saldoP === 0) {
            flagPago = '<span class="pay-flag si">Pagado</span>';
          } else if (saldoP < p.monto) {
            flagPago = `<span class="pay-flag senia">Señado (resta ${fmtMoney(saldoP)})</span>`;
          }

          const item = document.createElement('button');
          item.type = 'button';
          item.className = 'hist-item';
          item.innerHTML = `
            <span class="hist-top">
              <span class="id-cell">#${p.id}</span>
              <span class="status ${p.estado}">${estadoLabel[p.estado] || p.estado}</span>
            </span>
            <span class="hist-prod">${escapeHtml(productoLabel(p))}</span>
            <span class="hist-meta">
              <span>${fmtFecha(p.fechaEntrega)} · ${p.cantidad} unid. · ${fmtMoney(p.monto)}</span>
              ${flagPago}
            </span>
          `;
          item.addEventListener('click', () => openPedidoDrawer(p.id));
          hist.appendChild(item);
        });
      }
    }

    if (typeof window.openAdminDrawer === 'function') {
      window.openAdminDrawer(drawer, drawerOverlay);
    } else {
      drawer?.classList.add('open');
      drawerOverlay?.classList.add('open');
    }

    const blanquearBtn = document.getElementById('drawerBlanquearClave');
    const blanquearAviso = document.getElementById('drawerBlanquearAviso');
    if (blanquearAviso) {
      blanquearAviso.textContent = '';
      blanquearAviso.className = 'is-hidden';
    }
    if (blanquearBtn) {
      const sesion = typeof getSesionActual === 'function' ? getSesionActual() : null;
      const esAdmin = Boolean(sesion && sesion.rol === 'ADMIN');
      const tieneEmail = Boolean(c.email && String(c.email).trim());
      blanquearBtn.hidden = !(esAdmin && tieneEmail);
      blanquearBtn.disabled = false;
    }
  }

  function closeDrawer() {
    if (typeof window.closeAdminDrawer === 'function') {
      window.closeAdminDrawer(drawer, drawerOverlay);
    } else {
      drawer?.classList.remove('open');
      drawerOverlay?.classList.remove('open');
    }
  }

  document.getElementById('clientesSearch')?.addEventListener('input', renderClientes);
  document.getElementById('drawerClose')?.addEventListener('click', closeDrawer);
  drawerOverlay?.addEventListener('click', closeDrawer);

  document.getElementById('drawerBlanquearClave')?.addEventListener('click', async () => {
    if (drawerActualClienteId === null) return;
    const c = clienteById(drawerActualClienteId);
    if (!c) return;

    const btn = document.getElementById('drawerBlanquearClave');
    const avisoEl = document.getElementById('drawerBlanquearAviso');
    const ok = await window.confirmarAccionAdmin({
      titulo: 'Blanquear clave',
      mensaje: `¿Blanquear la clave de ${nombreCompleto(c)} (${c.email})? La clave temporal será su correo y vencerá en 24 horas.`,
      textoConfirmar: 'Blanquear clave',
      peligro: false
    });
    if (!ok) return;

    if (btn) btn.disabled = true;
    try {
      const res = await apiPost(`/api/admin/clientes/${encodeURIComponent(drawerActualClienteId)}/blanquear-clave`, {});
      const mensaje = (res && res.mensaje) || 'Clave blanqueada. El cliente deberá cambiarla al ingresar.';
      if (avisoEl) {
        avisoEl.textContent = mensaje;
        avisoEl.className = 'drawer-reset-notice is-success';
      }
      window.mostrarAvisoAdmin?.(mensaje, 'success');
    } catch (err) {
      const errorMsg = (err && err.message) || 'No se pudo blanquear la clave del cliente.';
      if (avisoEl) {
        avisoEl.textContent = errorMsg;
        avisoEl.className = 'drawer-reset-notice is-error';
      }
      window.mostrarAvisoAdmin?.(errorMsg, 'error');
    } finally {
      if (btn) btn.disabled = false;
    }
  });

  document.getElementById('drawerEliminar')?.addEventListener('click', async () => {
    if (drawerActualClienteId === null) return;
    const c = clienteById(drawerActualClienteId);
    const { pedidos } = clienteStats(drawerActualClienteId);
    const aviso = pedidos.length > 0
      ? `¿Eliminar a ${nombreCompleto(c)}? Tiene ${pedidos.length} pedido(s) registrado(s) que quedarán sin cliente asociado. Esta acción no se puede deshacer.`
      : `¿Eliminar a ${nombreCompleto(c)}? Esta acción no se puede deshacer.`;

    const ok = await window.confirmarAccionAdmin({
      titulo: 'Eliminar cliente',
      mensaje: aviso,
      textoConfirmar: 'Eliminar cliente',
      peligro: true
    });
    if (!ok) return;

    try {
      await apiDelete(`/api/clientes/${drawerActualClienteId}`);
      closeDrawer();
      await recargarTodo();
    } catch (err) {
      window.mostrarAvisoAdmin?.('No se pudo eliminar el cliente.', 'error');
    }
  });

  /* ============ Alta manual de cliente ============ */
  const addClienteOverlay = document.getElementById('addClienteOverlay');
  function mostrarErrorClienteForm(mensaje) {
    const errEl = document.getElementById('clienteFormError');
    if (errEl) {
      errEl.textContent = mensaje || '';
      errEl.hidden = !mensaje;
    } else if (mensaje) {
      window.mostrarAvisoAdmin?.(mensaje, 'error');
    }
  }

  function openAddClienteModal() {
    mostrarErrorClienteForm('');
    if (typeof window.openAdminDialog === 'function') {
      window.openAdminDialog(addClienteOverlay);
    } else {
      addClienteOverlay?.showModal?.();
    }
  }
  function closeAddClienteModal() {
    mostrarErrorClienteForm('');
    if (typeof window.closeAdminDialog === 'function') {
      window.closeAdminDialog(addClienteOverlay);
    } else {
      addClienteOverlay?.close?.();
    }
  }

  document.getElementById('openAddClienteBtn')?.addEventListener('click', openAddClienteModal);
  document.getElementById('addClienteClose')?.addEventListener('click', closeAddClienteModal);

  document.getElementById('addClienteForm')?.addEventListener('submit', async e => {
    e.preventDefault();
    mostrarErrorClienteForm('');
    const nombre = document.getElementById('cliNombre').value.trim();
    const apellido = document.getElementById('cliApellido').value.trim();
    const telefono = document.getElementById('cliTelefono').value.trim();
    const email = document.getElementById('cliEmail').value.trim();
    const direccion = document.getElementById('cliDireccion').value.trim();

    if (!nombre || !apellido) return;

    try {
      await apiPost('/api/clientes', { nombre, apellido, telefono, email, direccion });
      await recargarTodo();

      const toast = document.getElementById('clienteToast');
      if (toast) {
        toast.textContent = `${nombre} ${apellido} se agregó correctamente.`;
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3000);
      }

      e.target.reset();
      setTimeout(closeAddClienteModal, 700);
    } catch (err) {
      mostrarErrorClienteForm(err?.message || 'No se pudo guardar el cliente. Revisá la conexión con el servidor.');
    }
  });

  window.renderClientes = renderClientes;
  window.openDrawer = openDrawer;
  window.closeDrawer = closeDrawer;
  window.clienteStats = clienteStats;
  window.openAddClienteModal = openAddClienteModal;
  window.closeAddClienteModal = closeAddClienteModal;

  renderClientes();
})();