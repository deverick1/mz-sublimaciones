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
    addCard.addEventListener('click', () => openAddInsumoModal());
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

  /* Estado real de publicación en la tienda, indexado por id de insumo.
     openInsumoDrawer() lo deduce de /api/publico/productos y fillInsumoForm()
     lo usa para marcar el checkbox: sin esto, editar un producto que está
     fuera de venta lo volvía a publicar sin querer. */
  const publicacionPorInsumo = new Map();

  async function openInsumoDrawer(id) {
    const i = insumosData.find(x => x.id === Number(id));
    if (!i) return;

    insumoDrawerActualId = i.id;
    const valorTotal = (i.precio || 0) * i.cantidad;
    const stockBajo = i.cantidad < i.minimo;

    const nombreEl = document.getElementById('insumoDrawerNombre');
    const unidadEl = document.getElementById('insumoDrawerUnidad');
    const valorEl = document.getElementById('insumoDrawerValorTotal');
    const estadoEl = document.getElementById('insumoDrawerEstado');
    const detalle = document.getElementById('insumoDrawerDetalle');
    const fotoWrap = document.getElementById('insumoDrawerFotoWrap');
    const fotoImg = document.getElementById('insumoDrawerFoto');
    const fotoEmpty = document.getElementById('insumoDrawerFotoEmpty');
    const toggle = document.getElementById('insumoPublicarToggle');

    if (nombreEl) nombreEl.textContent = i.nombre;
    if (unidadEl) unidadEl.textContent = `Se mide en ${i.unidad}`;
    if (valorEl) valorEl.textContent = fmtMoney(valorTotal);
    if (estadoEl) {
      estadoEl.className = `pay-flag ${stockBajo ? 'no' : 'si'}`;
      estadoEl.textContent = stockBajo ? 'Bajo mínimo' : 'Con Stock';
    }

    if (i.foto && fotoWrap && fotoImg) {
      fotoImg.src = i.foto;
      fotoWrap.style.display = 'block';
      if (fotoEmpty) fotoEmpty.style.display = 'none';
      fotoImg.onclick = () => openLightbox(i.foto);
    } else {
      if (fotoWrap) fotoWrap.style.display = 'none';
      if (fotoEmpty) fotoEmpty.style.display = 'block';
    }

    if (detalle) {
      detalle.innerHTML =
        detailRow('Precio individual', fmtMoney(i.precio || 0)) +
        detailRow('Cantidad en stock', `${i.cantidad} ${i.unidad}`) +
        detailRow('Stock mínimo', `${i.minimo} ${i.unidad}`) +
        detailRow('Proveedor', i.proveedor || 'Sin especificar') +
        detailRow('Valor total en stock', fmtMoney(valorTotal));
    }

    if (toggle) {
      let publicado = false;
      try {
        const response = await fetch('/api/publico/productos');
        if (response.ok) {
          const productosPublicos = await response.json();
          publicado = Array.isArray(productosPublicos)
            && productosPublicos.some(p => String(p.nombre || '').trim().toLowerCase() === String(i.nombre || '').trim().toLowerCase());
        }
      } catch (error) {
        publicado = false;
      }

      toggle.checked = publicado;
      publicacionPorInsumo.set(i.id, publicado);
      toggle.onchange = async () => {
        try {
          await apiPut(`/api/insumos/${i.id}`, {
            nombre: i.nombre,
            cantidad: i.cantidad,
            minimo: i.minimo,
            unidad: i.unidad,
            categoria: i.categoria,
            precio: i.precio,
            proveedor: i.proveedor || '',
            foto: i.foto || '',
            personalizable: i.personalizable,
            basico: i.basico,
            disenoListo: i.disenoListo,
            publicarEnTienda: toggle.checked
          });

          const toast = document.getElementById('insumoToast');
          if (toast) {
            toast.textContent = toggle.checked
              ? `${i.nombre}: ahora está habilitado para la venta.`
              : `${i.nombre}: quedó deshabilitado para la venta.`;
            toast.classList.add('show');
            setTimeout(() => toast.classList.remove('show'), 3000);
          }

          await cargarInsumos();
          renderStock();
          await openInsumoDrawer(i.id);
        } catch (error) {
          toggle.checked = !toggle.checked;
          alert('No se pudo actualizar el estado de venta del producto.');
        }
      };
    }

    insumoDrawer?.classList.add('open');
    insumoDrawerOverlay?.classList.add('open');
  }

  function closeInsumoDrawer() {
    insumoDrawer?.classList.remove('open');
    insumoDrawerOverlay?.classList.remove('open');
  }

  const addInsumoOverlay = document.getElementById('addInsumoOverlay');
  let insumoEditId = null;

  function fillInsumoForm(i) {
    document.getElementById('insNombre').value = i.nombre || '';
    document.getElementById('insCantidad').value = i.cantidad ?? '';
    document.getElementById('insUnidad').value = i.unidad || '';
    document.getElementById('insCategoria').value = i.categoria || 'Papelería';
    document.getElementById('insMinimo').value = i.minimo ?? '';
    document.getElementById('insPrecio').value = i.precio ?? '';
    document.getElementById('insProveedor').value = i.proveedor || '';

    const wrap = document.getElementById('insFotoPreviewWrap');
    const img = document.getElementById('insFotoPreview');
    if (i.foto && wrap && img) {
      img.src = i.foto;
      wrap.style.display = 'inline-block';
    } else if (wrap) {
      wrap.style.display = 'none';
    }

    // Refleja si el producto está hoy a la venta, en lugar del default del HTML.
    const checkPublicar = document.getElementById('insPublicar');
    if (checkPublicar) checkPublicar.checked = publicacionPorInsumo.get(i.id) === true;

    // Refleja las etiquetas del producto
    const checkPers = document.getElementById('insPersonalizable');
    const checkBasico = document.getElementById('insBasico');
    const checkDiseno = document.getElementById('insDisenoListo');
    if (checkPers) checkPers.checked = i.personalizable === true;
    if (checkBasico) checkBasico.checked = i.basico === true;
    if (checkDiseno) checkDiseno.checked = i.disenoListo === true;
  }

  function resetInsumoForm() {
    document.getElementById('addInsumoForm')?.reset();
    const wrap = document.getElementById('insFotoPreviewWrap');
    if (wrap) wrap.style.display = 'none';

    const checkPers = document.getElementById('insPersonalizable');
    const checkBasico = document.getElementById('insBasico');
    const checkDiseno = document.getElementById('insDisenoListo');
    if (checkPers) checkPers.checked = false;
    if (checkBasico) checkBasico.checked = false;
    if (checkDiseno) checkDiseno.checked = false;
  }

  function openAddInsumoModal(idToEdit) {
    const titulo = document.getElementById('addInsumoTitle');
    const submitBtn = document.getElementById('addInsumoSubmitBtn');

    if (idToEdit) {
      const i = insumosData.find(x => x.id === Number(idToEdit));
      if (!i) return;
      insumoEditId = i.id;
      resetInsumoForm();
      fillInsumoForm(i);
      if (titulo) titulo.textContent = 'Editar producto';
      if (submitBtn) submitBtn.textContent = 'Guardar cambios';
    } else {
      insumoEditId = null;
      resetInsumoForm();
      if (titulo) titulo.textContent = 'Agregar insumo';
      if (submitBtn) submitBtn.textContent = 'Agregar al stock';
    }

    addInsumoOverlay?.classList.add('open');
  }

  function closeAddInsumoModal() {
    addInsumoOverlay?.classList.remove('open');
    insumoEditId = null;
  }

  document.getElementById('stockSearch')?.addEventListener('input', renderStock);
  document.getElementById('openAddInsumoBtn')?.addEventListener('click', () => openAddInsumoModal());
  document.getElementById('addInsumoClose')?.addEventListener('click', closeAddInsumoModal);
  addInsumoOverlay?.addEventListener('click', e => { if (e.target === addInsumoOverlay) closeAddInsumoModal(); });
  document.getElementById('insumoDrawerClose')?.addEventListener('click', closeInsumoDrawer);
  insumoDrawerOverlay?.addEventListener('click', closeInsumoDrawer);

  document.getElementById('insumoDrawerEditar')?.addEventListener('click', () => {
    if (!insumoDrawerActualId) return;
    openAddInsumoModal(insumoDrawerActualId);
  });

  document.getElementById('insumoDrawerFotoEliminar')?.addEventListener('click', async () => {
    if (!insumoDrawerActualId) return;
    const i = insumosData.find(x => x.id === insumoDrawerActualId);
    if (!i) return;

    const ok = window.confirm('¿Eliminar la foto de este producto?');
    if (!ok) return;

    try {
      await apiPut(`/api/insumos/${insumoDrawerActualId}`, {
        nombre: i.nombre,
        cantidad: i.cantidad,
        minimo: i.minimo,
        unidad: i.unidad,
        categoria: i.categoria,
        precio: i.precio,
        proveedor: i.proveedor,
        foto: null
      });
      await cargarInsumos();
      renderStock();
      openInsumoDrawer(insumoDrawerActualId);
    } catch (err) {
      alert('No se pudo eliminar la foto. Revisá que exista el endpoint PUT /api/insumos/{id}.');
    }
  });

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
    const publicarEnTienda = document.getElementById('insPublicar')?.checked === true;
    const personalizable = document.getElementById('insPersonalizable')?.checked === true;
    const basico = document.getElementById('insBasico')?.checked === true;
    const disenoListo = document.getElementById('insDisenoListo')?.checked === true;
    const fotoFile = document.getElementById('insFoto')?.files?.[0] || null;

    if (!nombre || !unidad || !categoria) return;

    if (!personalizable && !basico && !disenoListo) {
      alert('Debés seleccionar al menos una etiqueta para el producto (Personalizable, Básica o Diseño Listo).');
      return;
    }

    try {
      let foto;
      if (fotoFile) {
        // Se seleccionó un archivo nuevo: lo convertimos a base64
        foto = await fileToBase64(fotoFile);
      } else {
        // No se tocó el input file: mantenemos la foto existente (si la hay)
        const wrap = document.getElementById('insFotoPreviewWrap');
        const img = document.getElementById('insFotoPreview');
        foto = (wrap && wrap.style.display !== 'none' && img?.src) ? img.src : null;
      }

      const payload = { nombre, cantidad, minimo, unidad, categoria, precio, proveedor, foto, publicarEnTienda, personalizable, basico, disenoListo };

      if (insumoEditId) {
        await apiPut(`/api/insumos/${insumoEditId}`, payload);
      } else {
        await apiPost('/api/insumos', payload);
      }

      await cargarInsumos();
      renderStock();

      const toast = document.getElementById('insumoToast');
      if (toast) {
        toast.textContent = insumoEditId
          ? `${nombre}: los datos se actualizaron correctamente.`
          : `${nombre}: se agregaron ${cantidad} ${unidad} a ${categoria}.`;
        toast.classList.add('show');
        setTimeout(() => toast.classList.remove('show'), 3000);
      }

      // Si veníamos editando desde el drawer, refrescamos su contenido
      if (insumoEditId && insumoDrawer?.classList.contains('open')) {
        openInsumoDrawer(insumoEditId);
      }

      resetInsumoForm();
      setTimeout(closeAddInsumoModal, 700);
    } catch (err) {
      alert(insumoEditId ? 'No se pudo actualizar el insumo.' : 'No se pudo guardar el insumo. Revisá la conexión con el servidor.');
    }
  });

  window.renderStock = renderStock;
  window.openInsumoDrawer = openInsumoDrawer;
  window.closeInsumoDrawer = closeInsumoDrawer;
  window.openAddInsumoModal = openAddInsumoModal;
  window.closeAddInsumoModal = closeAddInsumoModal;

  renderStock();
})();