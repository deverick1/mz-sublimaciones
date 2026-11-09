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

    tbody.innerHTML = '';
    filtrados.forEach(c => {
      const { pedidos, saldo, ultimo } = clienteStats(c.id);
      const tr = document.createElement('tr');
      tr.className = 'clickable client-row';
      tr.innerHTML = `
        <td class="client-name-cell"><span class="avatar">${escapeHtml(initials(nombreCompleto(c)))}</span>${escapeHtml(nombreCompleto(c))}</td>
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
      hist.innerHTML = '';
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

          const item = document.createElement('div');
          item.className = 'hist-item';
          item.style.cursor = 'pointer';
          item.innerHTML = `
            <div class="hist-top">
              <span class="id-cell">#${p.id}</span>
              <span class="status ${p.estado}">${estadoLabel[p.estado] || p.estado}</span>
            </div>
            <div class="hist-prod">${escapeHtml(productoLabel(p))}</div>
            <div class="hist-meta">
              <span>${fmtFecha(p.fechaEntrega)} · ${p.cantidad} unid. · ${fmtMoney(p.monto)}</span>
              ${flagPago}
            </div>
          `;
          item.addEventListener('click', () => openPedidoDrawer(p.id));
          hist.appendChild(item);
        });
      }
    }

    drawer?.classList.add('open');
    drawerOverlay?.classList.add('open');
  }

  function closeDrawer() {
    drawer?.classList.remove('open');
    drawerOverlay?.classList.remove('open');
  }

  document.getElementById('clientesSearch')?.addEventListener('input', renderClientes);
  document.getElementById('drawerClose')?.addEventListener('click', closeDrawer);
  drawerOverlay?.addEventListener('click', closeDrawer);

  document.getElementById('drawerEliminar')?.addEventListener('click', async () => {
    if (drawerActualClienteId === null) return;
    const c = clienteById(drawerActualClienteId);
    const { pedidos } = clienteStats(drawerActualClienteId);
    const aviso = pedidos.length > 0
      ? `¿Eliminar a ${nombreCompleto(c)}? Tiene ${pedidos.length} pedido(s) registrado(s) que quedarán sin cliente asociado. Esta acción no se puede deshacer.`
      : `¿Eliminar a ${nombreCompleto(c)}? Esta acción no se puede deshacer.`;

    const ok = window.confirm(aviso);
    if (!ok) return;

    try {
      await apiDelete(`/api/clientes/${drawerActualClienteId}`);
      closeDrawer();
      await recargarTodo();
    } catch (err) {
      alert('No se pudo eliminar el cliente.');
    }
  });

  /* ============ Alta manual de cliente ============ */
  const addClienteOverlay = document.getElementById('addClienteOverlay');
  function openAddClienteModal() { addClienteOverlay?.classList.add('open'); }
  function closeAddClienteModal() { addClienteOverlay?.classList.remove('open'); }

  document.getElementById('openAddClienteBtn')?.addEventListener('click', openAddClienteModal);
  document.getElementById('addClienteClose')?.addEventListener('click', closeAddClienteModal);
  addClienteOverlay?.addEventListener('click', e => { if (e.target === addClienteOverlay) closeAddClienteModal(); });

  document.getElementById('addClienteForm')?.addEventListener('submit', async e => {
    e.preventDefault();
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
      alert('No se pudo guardar el cliente. Revisá la conexión con el servidor.');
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