(() => {
  function renderStock() {
    const grid = document.getElementById('stockGrid');
    if (!grid) return;

    const q = (document.getElementById('stockSearch')?.value || '').trim().toLowerCase();
    const filtrados = insumosData.filter(i => !q || (i.nombre || '').toLowerCase().includes(q));

    const agrupados = { 'Papelería': [], 'Sublimación': [] };
    filtrados.forEach(i => {
      const categoria = categoriaProducto(i);
      if (!agrupados[categoria]) agrupados[categoria] = [];
      agrupados[categoria].push(i);
    });

    grid.innerHTML = '';

    Object.entries(agrupados).forEach(([categoria, items]) => {
      if (!items.length) return;

      const section = document.createElement('div');
      section.className = 'stock-category';

      const header = document.createElement('div');
      header.className = 'category-header';
      header.innerHTML = `<h3>${categoria}</h3><span>${items.length}</span>`;
      section.appendChild(header);

      const itemsWrap = document.createElement('div');
      itemsWrap.className = 'stock-items';

      items.forEach(i => {
        const low = i.cantidad < i.minimo;
        const pct = i.minimo > 0 ? Math.min(100, Math.round((i.cantidad / i.minimo) * 100)) : 100;
        const card = document.createElement('div');
        card.className = 'stock-card clickable' + (low ? ' low' : '');
        card.innerHTML = `
          <div class="top-row">
            <div>
              <div class="name">${i.nombre}</div>
              <div class="unit">${i.unidad}</div>
            </div>
            ${low ? '<span class="tag-low">Bajo</span>' : ''}
          </div>
          <div class="qty-row">
            <span class="qty">${i.cantidad}</span>
            <span class="min">mínimo ${i.minimo}</span>
          </div>
          <div class="meter"><div class="meter-fill" style="width:${pct}%"></div></div>
          <div class="price-row"><span>Precio</span><b>${fmtMoney(i.precio || 0)}</b></div>
        `;
        card.addEventListener('click', () => openInsumoDrawer(i.id));
        itemsWrap.appendChild(card);
      });

      section.appendChild(itemsWrap);
      grid.appendChild(section);
    });

    const addCard = document.createElement('div');
    addCard.className = 'stock-add-card';
    addCard.innerHTML = `
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
      Agregar producto
    `;
    addCard.addEventListener('click', openAddInsumoModal);
    grid.appendChild(addCard);

    const totalEl = document.getElementById('stockTotal');
    const bajoEl = document.getElementById('stockBajo');
    const okEl = document.getElementById('stockOk');
    if (totalEl) totalEl.textContent = insumosData.length;
    if (bajoEl) bajoEl.textContent = insumosData.filter(i => i.cantidad < i.minimo).length;
    if (okEl) okEl.textContent = insumosData.filter(i => i.cantidad >= i.minimo).length;
  }

  const insumoDrawer = document.getElementById('insumoDrawer');
  const insumoDrawerOverlay = document.getElementById('insumoDrawerOverlay');
  let insumoDrawerActualId = null;

  function openInsumoDrawer(id) {
    const i = insumosData.find(x => x.id === Number(id));
    if (!i) return;

    insumoDrawerActualId = i.id;
    const valorTotal = (i.precio || 0) * i.cantidad;

    const nombreEl = document.getElementById('insumoDrawerNombre');
    const unidadEl = document.getElementById('insumoDrawerUnidad');
    const valorEl = document.getElementById('insumoDrawerValorTotal');
    const detalle = document.getElementById('insumoDrawerDetalle');

    if (nombreEl) nombreEl.textContent = i.nombre;
    if (unidadEl) unidadEl.textContent = `Se mide en ${i.unidad}`;
    if (valorEl) valorEl.textContent = fmtMoney(valorTotal);
    if (detalle) {
      detalle.innerHTML =
        detailRow('Precio individual', fmtMoney(i.precio || 0)) +
        detailRow('Cantidad en stock', `${i.cantidad} ${i.unidad}`) +
        detailRow('Stock mínimo', `${i.minimo} ${i.unidad}`) +
        detailRow('Estado', i.cantidad < i.minimo ? '<span class="pay-flag no">Bajo mínimo</span>' : '<span class="pay-flag si">Nivel saludable</span>') +
        detailRow('Proveedor', i.proveedor || 'Sin especificar') +
        detailRow('Valor total en stock', fmtMoney(valorTotal));
    }

    insumoDrawer?.classList.add('open');
    insumoDrawerOverlay?.classList.add('open');
  }

  function closeInsumoDrawer() {
    insumoDrawer?.classList.remove('open');
    insumoDrawerOverlay?.classList.remove('open');
  }

  const addInsumoOverlay = document.getElementById('addInsumoOverlay');
  function openAddInsumoModal() { addInsumoOverlay?.classList.add('open'); }
  function closeAddInsumoModal() { addInsumoOverlay?.classList.remove('open'); }

  document.getElementById('stockSearch')?.addEventListener('input', renderStock);
  document.getElementById('openAddInsumoBtn')?.addEventListener('click', openAddInsumoModal);
  document.getElementById('addInsumoClose')?.addEventListener('click', closeAddInsumoModal);
  addInsumoOverlay?.addEventListener('click', e => { if (e.target === addInsumoOverlay) closeAddInsumoModal(); });
  document.getElementById('insumoDrawerClose')?.addEventListener('click', closeInsumoDrawer);
  insumoDrawerOverlay?.addEventListener('click', closeInsumoDrawer);

  document.getElementById('insumoDrawerEliminar')?.addEventListener('click', async () => {
    if (!insumoDrawerActualId) return;
    const i = insumosData.find(x => x.id === insumoDrawerActualId);
    const ok = window.confirm(`¿Eliminar "${i ? i.nombre : ''}" del stock? Esta acción no se puede deshacer.`);
    if (!ok) return;

    try {
      await apiDelete(`/api/insumos/${insumoDrawerActualId}`);
      closeInsumoDrawer();
      await cargarInsumos();
      renderStock();
    } catch (err) {
      alert('No se pudo eliminar el insumo.');
    }
  });

  document.getElementById('addInsumoForm')?.addEventListener('submit', async e => {
    e.preventDefault();
    const nombre = document.getElementById('insNombre').value.trim();
    const cantidad = Number(document.getElementById('insCantidad').value);
    const unidad = document.getElementById('insUnidad').value.trim();
    const categoria = document.getElementById('insCategoria').value.trim();
    const minimo = Number(document.getElementById('insMinimo').value);
    const precio = Number(document.getElementById('insPrecio').value);
    const proveedor = document.getElementById('insProveedor').value.trim();

    if (!nombre || !unidad || !categoria) return;

    try {
      await apiPost('/api/insumos', { nombre, cantidad, minimo, unidad, categoria, precio, proveedor });
      await cargarInsumos();
      renderStock();

      const toast = document.getElementById('insumoToast');
      if (toast) {
        toast.textContent = `${nombre}: se agregaron ${cantidad} ${unidad} a ${categoria}.`;
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3000);
      }

      e.target.reset();
      setTimeout(closeAddInsumoModal, 700);
    } catch (err) {
      alert('No se pudo guardar el insumo. Revisá la conexión con el servidor.');
    }
  });

  window.renderStock = renderStock;
  window.openInsumoDrawer = openInsumoDrawer;
  window.closeInsumoDrawer = closeInsumoDrawer;
  window.openAddInsumoModal = openAddInsumoModal;
  window.closeAddInsumoModal = closeAddInsumoModal;

  renderStock();
})();
