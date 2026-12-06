/* ============================================================
   MZ Sublimaciones — Gestión de Productos, Catálogos y Etiquetas (ADMIN)
   ============================================================ */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.StockAdmin = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const ETIQUETAS_SUGERIDAS_DEFAULT = Object.freeze([
    'Remera',
    'Campera',
    'Buzo',
    'Taza',
    'Gorra',
    'Chomba'
  ]);

  function normalizarEtiqueta(valor) {
    const collapsed = String(valor || '').trim().replace(/\s+/g, ' ').slice(0, 60).trim();
    if (!collapsed) return '';
    if (collapsed === collapsed.toLowerCase()) {
      return collapsed.charAt(0).toUpperCase() + collapsed.slice(1);
    }
    return collapsed;
  }

  function normalizarListaTalles(talles) {
    const origen = Array.isArray(talles)
      ? talles
      : (typeof talles === 'string' ? talles.split(',') : []);
    const vistos = new Set();
    const res = [];
    origen.forEach((raw) => {
      const limpio = String(raw || '').trim().replace(/,/g, '').replace(/\s+/g, ' ').slice(0, 20).trim();
      if (!limpio) return;
      const clave = limpio.toLowerCase();
      if (vistos.has(clave)) return;
      vistos.add(clave);
      res.push(limpio);
    });
    return res;
  }

  function obtenerCatalogosProducto(producto) {
    if (!producto || typeof producto !== 'object') return [];
    const catalogos = [];
    if (producto.personalizable === true) catalogos.push('Personalizar');
    if (producto.basico === true) catalogos.push('Básicos');
    if (producto.taza === true) catalogos.push('Tazas');
    return catalogos;
  }

  function validarDescuentoMayorista(precioMinorista, precioMayoristaRaw, cantidadMinimaRaw) {
    const rawPrecioMay = precioMayoristaRaw == null ? '' : String(precioMayoristaRaw).trim();
    const rawCantMin = cantidadMinimaRaw == null ? '' : String(cantidadMinimaRaw).trim();
    const precioRetail = Number(precioMinorista);

    if (rawPrecioMay === '' && rawCantMin === '') {
      return {
        ok: true,
        error: '',
        precioMayorista: null,
        cantidadMinimaMayorista: null,
        limpiarPrecioMayorista: true
      };
    }

    if (rawPrecioMay === '' && rawCantMin !== '') {
      return {
        ok: false,
        field: 'precioMayorista',
        error: 'Ingresá un precio mayorista o dejá ambos campos vacíos para desactivar el descuento.'
      };
    }

    const precioMay = Number(rawPrecioMay);
    if (!Number.isFinite(precioMay) || precioMay <= 0) {
      return {
        ok: false,
        field: 'precioMayorista',
        error: 'El precio mayorista debe ser un número mayor a 0.'
      };
    }

    if (Number.isFinite(precioRetail) && precioRetail > 0 && precioMay >= precioRetail) {
      return {
        ok: false,
        field: 'precioMayorista',
        error: 'El precio mayorista debe ser menor al precio minorista.'
      };
    }

    if (rawCantMin === '') {
      return {
        ok: false,
        field: 'cantidadMinimaMayorista',
        error: 'Indicá la cantidad mínima de unidades para activar el precio mayorista.'
      };
    }

    const cantMin = Number(rawCantMin);
    if (!Number.isInteger(cantMin) || cantMin < 1) {
      return {
        ok: false,
        field: 'cantidadMinimaMayorista',
        error: 'La cantidad mínima mayorista debe ser un entero mayor o igual a 1.'
      };
    }

    return {
      ok: true,
      error: '',
      precioMayorista: precioMay,
      cantidadMinimaMayorista: cantMin,
      limpiarPrecioMayorista: false
    };
  }

  function filtrarProductosAdmin(productos, filtros) {
    const lista = Array.isArray(productos) ? productos : [];
    const opts = filtros || {};
    const q = String(opts.query || '').trim().toLowerCase();
    const catalogo = String(opts.catalogo || 'TODOS').trim().toUpperCase();
    const etiqueta = String(opts.etiqueta || 'TODAS').trim().toLowerCase();

    return lista.filter((item) => {
      if (!item) return false;

      if (q) {
        const nombre = String(item.nombre || '').toLowerCase();
        const etq = String(item.etiqueta || '').toLowerCase();
        const prov = String(item.proveedor || '').toLowerCase();
        if (!nombre.includes(q) && !etq.includes(q) && !prov.includes(q)) {
          return false;
        }
      }

      if (catalogo === 'PERSONALIZAR' && item.personalizable !== true) return false;
      if (catalogo === 'BASICOS' && item.basico !== true) return false;
      if (catalogo === 'TAZAS' && item.taza !== true) return false;

      if (etiqueta && etiqueta !== 'todas') {
        const itemEtq = normalizarEtiqueta(item.etiqueta).toLowerCase();
        if (itemEtq !== etiqueta) return false;
      }

      return true;
    });
  }

  if (typeof document !== 'undefined') {
    let filtroCatalogoAdmin = 'TODOS';
    let filtroEtiquetaAdmin = 'TODAS';

    function escapeHtml(str) {
      if (!str) return '';
      return String(str).replace(/[&<>"']/g, (m) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      })[m]);
    }

    function escapeAttr(str) {
      return escapeHtml(str);
    }

    function mostrarErrorModalInsumo(mensaje, targetEl) {
      const errBox = document.getElementById('insumoFormError');
      if (errBox) {
        errBox.hidden = !mensaje;
        errBox.textContent = mensaje || '';
        errBox.classList.toggle('show', Boolean(mensaje));
      }
      if (targetEl && mensaje) {
        targetEl.setAttribute('aria-invalid', 'true');
        targetEl.focus();
      }
    }

    function limpiarErroresModalInsumo() {
      mostrarErrorModalInsumo('', null);
      document.getElementById('insEtiqueta')?.removeAttribute('aria-invalid');
    }

    function syncEtiquetaChipsUI(valorActual) {
      const clean = normalizarEtiqueta(valorActual).toLowerCase();
      document.querySelectorAll('.etiqueta-sugerencia-chip').forEach((btn) => {
        const chipVal = String(btn.dataset.etiqueta || '').trim().toLowerCase();
        btn.classList.toggle('is-active', Boolean(clean) && chipVal === clean);
      });
    }

    function obtenerEtiquetasDisponibles() {
      const lista = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
      const mapa = new Map();

      ETIQUETAS_SUGERIDAS_DEFAULT.forEach((et) => {
        mapa.set(et.toLowerCase(), et);
      });

      (Array.isArray(lista) ? lista : []).forEach((item) => {
        const norm = normalizarEtiqueta(item && item.etiqueta);
        if (norm && !mapa.has(norm.toLowerCase())) {
          mapa.set(norm.toLowerCase(), norm);
        }
      });

      return Array.from(mapa.values()).sort((a, b) => a.localeCompare(b, 'es', { sensitivity: 'base' }));
    }

    function sincronizarSugerenciasYSelectEtiquetas() {
      const etiquetas = obtenerEtiquetasDisponibles();

      const datalist = document.getElementById('insEtiquetasSugeridas');
      if (datalist) {
        datalist.replaceChildren();
        etiquetas.forEach((et) => {
          const opt = document.createElement('option');
          opt.value = et;
          datalist.appendChild(opt);
        });
      }

      const selectFiltro = document.getElementById('stockEtiquetaFilter');
      if (selectFiltro) {
        const valorPrevio = filtroEtiquetaAdmin;
        selectFiltro.replaceChildren();

        const optAll = document.createElement('option');
        optAll.value = 'TODAS';
        optAll.textContent = 'Todos los tipos';
        selectFiltro.appendChild(optAll);

        const listaProductos = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
        const presentes = new Map();
        (Array.isArray(listaProductos) ? listaProductos : []).forEach((item) => {
          const norm = normalizarEtiqueta(item && item.etiqueta);
          if (norm && !presentes.has(norm.toLowerCase())) {
            presentes.set(norm.toLowerCase(), norm);
          }
        });

        Array.from(presentes.values())
          .sort((a, b) => a.localeCompare(b, 'es', { sensitivity: 'base' }))
          .forEach((et) => {
            const opt = document.createElement('option');
            opt.value = et;
            opt.textContent = et;
            selectFiltro.appendChild(opt);
          });

        const matchVal = Array.from(presentes.values()).find((v) => v.toLowerCase() === valorPrevio.toLowerCase());
        filtroEtiquetaAdmin = matchVal || 'TODAS';
        selectFiltro.value = filtroEtiquetaAdmin;
      }
    }

    function renderStock() {
      const grid = document.getElementById('stockGrid');
      if (!grid) return;

      const listaActual = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
      sincronizarSugerenciasYSelectEtiquetas();

      const q = document.getElementById('stockSearch')?.value || '';
      const filtrados = filtrarProductosAdmin(listaActual, {
        query: q,
        catalogo: filtroCatalogoAdmin,
        etiqueta: filtroEtiquetaAdmin
      });

      grid.replaceChildren();

      if (filtrados.length === 0) {
        const emptyEl = document.createElement('div');
        emptyEl.className = 'variantes-empty';
        const hayFiltroActivo = Boolean(q.trim()) || filtroCatalogoAdmin !== 'TODOS' || filtroEtiquetaAdmin !== 'TODAS';
        emptyEl.textContent = hayFiltroActivo
          ? 'No se encontraron productos que coincidan con los filtros seleccionados.'
          : 'Todavía no hay productos cargados. Usá "+ Agregar producto" para crear el primero.';
        grid.appendChild(emptyEl);
      } else {
        const itemsWrap = document.createElement('div');
        itemsWrap.className = 'stock-items';

        filtrados.forEach((i) => {
          const low = i.cantidad <= i.minimo;
          const pct = i.minimo > 0 ? Math.min(100, Math.round((i.cantidad / i.minimo) * 100)) : 100;
          const etiquetaProd = normalizarEtiqueta(i.etiqueta) || (i.taza ? 'Taza' : 'Prenda');
          const catalogosProd = obtenerCatalogosProducto(i);

          const card = document.createElement('button');
          card.type = 'button';
          card.className = 'stock-card clickable' + (low ? ' low' : '');
          card.innerHTML = `
            <span class="top-row">
              <span>
                <span class="name">${escapeHtml(i.nombre)}</span>
                <span class="unit">${escapeHtml(i.unidad)}</span>
              </span>
              ${low ? '<span class="tag-low">Bajo</span>' : ''}
            </span>
            <span class="stock-card-tags">
              <span class="stock-tag-badge stock-tag-badge--etiqueta">${escapeHtml(etiquetaProd)}</span>
              ${catalogosProd.map((cat) => `<span class="stock-tag-badge">${escapeHtml(cat)}</span>`).join('')}
            </span>
            <span class="qty-row">
              <span class="qty">${i.cantidad}</span>
              <span class="min">mínimo ${i.minimo}</span>
            </span>
            <span class="meter"><span class="meter-fill" style="width:${pct}%"></span></span>
            <span class="price-row"><span>Precio</span><b>${fmtMoney(i.precio || 0)}</b></span>
          `;
          card.addEventListener('click', () => openInsumoDrawer(i.id));
          itemsWrap.appendChild(card);
        });

        grid.appendChild(itemsWrap);
      }

      if (typeof window.mzRenderIcons === 'function') window.mzRenderIcons();

      const totalEl = document.getElementById('stockTotal');
      const bajoEl = document.getElementById('stockBajo');
      const okEl = document.getElementById('stockOk');

      if (totalEl) totalEl.textContent = listaActual.length;
      if (bajoEl) bajoEl.textContent = listaActual.filter((i) => (i.cantidad ?? i.stock ?? 0) <= (i.minimo ?? 0)).length;
      if (okEl) okEl.textContent = listaActual.filter((i) => (i.cantidad ?? i.stock ?? 0) > (i.minimo ?? 0)).length;

      if (typeof window.actualizarAlertasStock === 'function') window.actualizarAlertasStock();
    }

    const insumoDrawer = document.getElementById('insumoDrawer');
    const insumoDrawerOverlay = document.getElementById('insumoDrawerOverlay');
    let insumoDrawerActualId = null;
    const publicacionPorInsumo = new Map();

    async function openInsumoDrawer(id) {
      const listaActual = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
      const i = listaActual.find((x) => x.id === Number(id));
      if (!i) return;

      insumoDrawerActualId = i.id;
      const valorTotal = (i.precio || 0) * i.cantidad;

      const nombreEl = document.getElementById('insumoDrawerNombre');
      const unidadEl = document.getElementById('insumoDrawerUnidad');
      const valorEl = document.getElementById('insumoDrawerValorTotal');
      const detalle = document.getElementById('insumoDrawerDetalle');
      const fotoWrap = document.getElementById('insumoDrawerFotoWrap');
      const fotoImg = document.getElementById('insumoDrawerFoto');
      const fotoEmpty = document.getElementById('insumoDrawerFotoEmpty');
      const toggle = document.getElementById('insumoPublicarToggle');

      if (nombreEl) nombreEl.textContent = i.nombre;
      if (unidadEl) unidadEl.textContent = `Se mide en ${i.unidad}`;
      if (valorEl) valorEl.textContent = fmtMoney(valorTotal);

      if (i.foto && fotoWrap && fotoImg) {
        fotoImg.src = i.foto;
        fotoWrap.style.display = 'flex';
        if (fotoEmpty) fotoEmpty.style.display = 'none';
        fotoImg.onclick = () => openLightbox(i.foto);
      } else {
        if (fotoWrap) fotoWrap.style.display = 'none';
        if (fotoEmpty) fotoEmpty.style.display = 'block';
      }

      if (detalle) {
        const isBajo = (i.cantidad ?? i.stock ?? 0) <= (i.minimo ?? 0);
        const mayoristaText = i.precioMayorista && i.precioMayorista > 0 && i.cantidadMinimaMayorista >= 1
          ? `${fmtMoney(i.precioMayorista)} <small>(desde ${i.cantidadMinimaMayorista} un.)</small>`
          : 'Sin descuento mayorista';
        const etiquetaText = normalizarEtiqueta(i.etiqueta) || 'Sin etiqueta';
        const catalogos = obtenerCatalogosProducto(i);
        const tallesProd = normalizarListaTalles(i.tallesDisponibles || i.talles);

        detalle.innerHTML =
          detailRow('Tipo / Etiqueta', escapeHtml(etiquetaText)) +
          detailRow('Catálogos en tienda', catalogos.length ? escapeHtml(catalogos.join(' · ')) : 'Ninguno') +
          detailRow('Talles', tallesProd.length ? escapeHtml(tallesProd.join(', ')) : 'No aplica (sin talles)') +
          detailRow('Precio minorista', fmtMoney(i.precio || 0)) +
          detailRow('Precio mayorista', mayoristaText) +
          detailRow('Cantidad en stock', `${i.cantidad ?? i.stock ?? 0} ${i.unidad}`) +
          detailRow('Stock mínimo', `${i.minimo} ${i.unidad}`) +
          detailRow('Estado', isBajo ? '<span class="pay-flag no">Bajo mínimo</span>' : '<span class="pay-flag si">Con Stock</span>') +
          detailRow('Proveedor', escapeHtml(i.proveedor || 'Sin especificar')) +
          detailRow('Valor total en stock', fmtMoney(valorTotal));
      }

      if (toggle) {
        let publicado = false;
        try {
          const response = await fetch('/api/publico/productos');
          if (response.ok) {
            const productosPublicos = await response.json();
            publicado = Array.isArray(productosPublicos)
              && productosPublicos.some((p) => String(p.nombre || '').trim().toLowerCase() === String(i.nombre || '').trim().toLowerCase());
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
              etiqueta: i.etiqueta,
              precio: i.precio,
              proveedor: i.proveedor || '',
              foto: i.foto || '',
              personalizable: i.personalizable,
              basico: i.basico,
              disenoListo: i.disenoListo,
              remera: i.remera,
              taza: i.taza,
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
            window.mostrarAvisoAdmin?.('No se pudo actualizar el estado de venta del producto.', 'error');
          }
        };
      }

      if (typeof window.openAdminDrawer === 'function') {
        window.openAdminDrawer(insumoDrawer, insumoDrawerOverlay);
      } else {
        insumoDrawer?.classList.add('open');
        insumoDrawerOverlay?.classList.add('open');
      }
    }

    function closeInsumoDrawer() {
      if (typeof window.closeAdminDrawer === 'function') {
        window.closeAdminDrawer(insumoDrawer, insumoDrawerOverlay);
      } else {
        insumoDrawer?.classList.remove('open');
        insumoDrawerOverlay?.classList.remove('open');
      }
    }

    const addInsumoOverlay = document.getElementById('addInsumoOverlay');
    let insumoEditId = null;
    let variantesDinamicas = [];
    let tallesDinamicos = [];

    function renderTallesDinamicos() {
      const container = document.getElementById('tallesListContainer');
      const badge = document.getElementById('tallesCountBadge');
      const chipBtns = document.querySelectorAll('.talle-sugerencia-chip');

      if (badge) {
        badge.textContent = tallesDinamicos.length === 0
          ? 'Sin talles'
          : `${tallesDinamicos.length} ${tallesDinamicos.length === 1 ? 'talle' : 'talles'}`;
      }

      const activos = new Set(tallesDinamicos.map((t) => t.toLowerCase()));
      chipBtns.forEach((btn) => {
        const val = String(btn.dataset.talle || '').trim().toLowerCase();
        const isActive = Boolean(val) && activos.has(val);
        btn.classList.toggle('active', isActive);
        btn.setAttribute('aria-pressed', String(isActive));
      });

      if (!container) return;
      if (tallesDinamicos.length === 0) {
        container.innerHTML = `
          <div class="variantes-empty">
            Sin talles configurados. Ideal para vasos, tazas o accesorios; si es prenda, agregá los talles arriba.
          </div>
        `;
        return;
      }

      container.replaceChildren();
      tallesDinamicos.forEach((talle, index) => {
        const pill = document.createElement('span');
        pill.className = 'talle-pill';
        pill.innerHTML = `
          <span>${escapeHtml(talle)}</span>
          <button type="button" class="talle-pill__remove" data-index="${index}" aria-label="Quitar talle ${escapeAttr(talle)}" title="Quitar talle"><i data-lucide="x" aria-hidden="true"></i></button>
        `;
        pill.querySelector('.talle-pill__remove')?.addEventListener('click', () => {
          tallesDinamicos.splice(index, 1);
          renderTallesDinamicos();
        });
        container.appendChild(pill);
      });
      if (typeof window.mzRenderIcons === 'function') window.mzRenderIcons();
    }

    function agregarNuevoTalle(nombre) {
      const limpio = String(nombre || '').trim().replace(/,/g, '').replace(/\s+/g, ' ').slice(0, 20).trim();
      if (!limpio) return;
      const existe = tallesDinamicos.some((t) => t.toLowerCase() === limpio.toLowerCase());
      if (existe) {
        const input = document.getElementById('nuevoTalleInput');
        if (input) input.value = '';
        return;
      }
      tallesDinamicos.push(limpio);
      renderTallesDinamicos();
      const input = document.getElementById('nuevoTalleInput');
      if (input) {
        input.value = '';
        input.focus();
      }
    }

    function renderVariantesDinamicas() {
      const container = document.getElementById('variantesListContainer');
      const badge = document.getElementById('variantesCountBadge');
      if (!container) return;

      if (badge) {
        badge.textContent = `${variantesDinamicas.length} ${variantesDinamicas.length === 1 ? 'variante' : 'variantes'}`;
      }

      if (variantesDinamicas.length === 0) {
        container.innerHTML = `
          <div class="variantes-empty">
            Sin variantes configuradas. Escribí un nombre arriba o tocá una sugerencia para agregarla.
          </div>
        `;
        return;
      }

      container.replaceChildren();
      variantesDinamicas.forEach((v, index) => {
        const card = document.createElement('div');
        card.className = 'variante-card';
        const tieneFoto = Boolean(v.foto && v.foto.trim());

        card.innerHTML = `
          <div class="variante-card__info">
            <span class="variante-card__dot" aria-hidden="true"></span>
            <strong class="variante-card__name">${escapeHtml(v.nombre)}</strong>
          </div>
          <div class="variante-card__media">
            <div class="variante-card__thumb ${tieneFoto ? 'has-photo' : ''}">
              ${tieneFoto
                ? `<img src="${v.foto}" alt="${escapeAttr(v.nombre)}">
                   <button type="button" class="btn-var-del-foto" data-index="${index}" title="Quitar foto" aria-label="Quitar foto de ${escapeAttr(v.nombre)}"><i data-lucide="x" aria-hidden="true"></i></button>`
                : `<span class="variante-card__placeholder" aria-hidden="true"><i data-lucide="image" aria-hidden="true"></i></span>`
              }
            </div>
            <label class="btn secondary variante-card__upload">
              ${tieneFoto ? 'Cambiar foto' : 'Subir foto'}
              <input type="file" accept="image/*" class="var-file-input is-hidden" data-index="${index}">
            </label>
            <span class="variante-card__status ${tieneFoto ? 'is-loaded' : ''}">
              ${tieneFoto ? '✓ Foto cargada' : 'Sin foto'}
            </span>
          </div>
          <button type="button" class="btn-var-del" data-index="${index}" title="Eliminar variante" aria-label="Eliminar variante ${escapeAttr(v.nombre)}">
            <i data-lucide="trash-2" aria-hidden="true"></i>
          </button>
        `;

        const fileInput = card.querySelector('.var-file-input');
        fileInput?.addEventListener('change', async (e) => {
          const file = e.target.files?.[0];
          if (!file) return;
          const b64 = await fileToBase64(file);
          variantesDinamicas[index].foto = b64;
          renderVariantesDinamicas();
        });

        card.querySelector('.btn-var-del-foto')?.addEventListener('click', (e) => {
          e.stopPropagation();
          variantesDinamicas[index].foto = '';
          renderVariantesDinamicas();
        });

        card.querySelector('.btn-var-del')?.addEventListener('click', () => {
          variantesDinamicas.splice(index, 1);
          renderVariantesDinamicas();
        });

        container.appendChild(card);
      });

      if (typeof window.mzRenderIcons === 'function') window.mzRenderIcons();
    }

    function agregarNuevaVariante(nombre) {
      const normalizado = (nombre || '').trim();
      if (!normalizado) return;

      const existe = variantesDinamicas.some((v) => v.nombre.toLowerCase() === normalizado.toLowerCase());
      if (existe) {
        mostrarErrorModalInsumo(`La variante "${normalizado}" ya está en la lista.`, document.getElementById('nuevoVarianteInput'));
        return;
      }

      variantesDinamicas.push({ nombre: normalizado, foto: '' });
      renderVariantesDinamicas();

      const input = document.getElementById('nuevoVarianteInput');
      if (input) {
        input.value = '';
        input.focus();
      }
    }

    function fillInsumoForm(i) {
      document.getElementById('insNombre').value = i.nombre || '';
      document.getElementById('insCantidad').value = i.cantidad ?? '';
      document.getElementById('insUnidad').value = i.unidad || '';
      document.getElementById('insMinimo').value = i.minimo ?? '';
      document.getElementById('insPrecio').value = i.precio ?? '';

      const precioMayEl = document.getElementById('insPrecioMayorista');
      const tieneMay = i.precioMayorista != null && Number(i.precioMayorista) > 0;
      if (precioMayEl) precioMayEl.value = tieneMay ? i.precioMayorista : '';

      const cantMinEl = document.getElementById('insCantidadMinimaMayorista');
      if (cantMinEl) {
        cantMinEl.value = (tieneMay && i.cantidadMinimaMayorista != null && Number(i.cantidadMinimaMayorista) >= 1)
          ? i.cantidadMinimaMayorista
          : '';
      }

      document.getElementById('insProveedor').value = i.proveedor || '';

      const wrap = document.getElementById('insFotoPreviewWrap');
      const img = document.getElementById('insFotoPreview');
      if (i.foto && wrap && img) {
        img.src = i.foto;
        wrap.style.display = 'inline-block';
      } else if (wrap) {
        wrap.style.display = 'none';
      }

      variantesDinamicas = [];
      if (i.fotosPorColor && typeof i.fotosPorColor === 'object') {
        Object.entries(i.fotosPorColor).forEach(([nombre, foto]) => {
          if (nombre && nombre.trim()) {
            variantesDinamicas.push({ nombre: nombre.trim(), foto: foto || '' });
          }
        });
      }
      renderVariantesDinamicas();

      tallesDinamicos = normalizarListaTalles(i.tallesDisponibles || i.talles);
      renderTallesDinamicos();

      const checkPublicar = document.getElementById('insPublicar');
      if (checkPublicar) checkPublicar.checked = publicacionPorInsumo.get(i.id) === true;

      const checkPers = document.getElementById('insPersonalizable');
      const checkBasico = document.getElementById('insBasico');
      const checkTaza = document.getElementById('insTaza');
      if (checkPers) checkPers.checked = i.personalizable === true;
      if (checkBasico) checkBasico.checked = i.basico === true;
      if (checkTaza) checkTaza.checked = i.taza === true;

      const etiquetaEl = document.getElementById('insEtiqueta');
      const etiquetaVal = normalizarEtiqueta(i.etiqueta) || (i.taza ? 'Taza' : (i.remera ? 'Remera' : ''));
      if (etiquetaEl) {
        etiquetaEl.value = etiquetaVal;
        syncEtiquetaChipsUI(etiquetaVal);
      }
    }

    function resetInsumoForm() {
      document.getElementById('addInsumoForm')?.reset();
      limpiarErroresModalInsumo();
      const wrap = document.getElementById('insFotoPreviewWrap');
      if (wrap) wrap.style.display = 'none';

      variantesDinamicas = [];
      renderVariantesDinamicas();

      tallesDinamicos = [];
      renderTallesDinamicos();
      const inputTalle = document.getElementById('nuevoTalleInput');
      if (inputTalle) inputTalle.value = '';

      const input = document.getElementById('nuevoVarianteInput');
      if (input) input.value = '';

      const checkPers = document.getElementById('insPersonalizable');
      const checkBasico = document.getElementById('insBasico');
      const checkTaza = document.getElementById('insTaza');
      if (checkPers) checkPers.checked = false;
      if (checkBasico) checkBasico.checked = false;
      if (checkTaza) checkTaza.checked = false;

      const etiquetaEl = document.getElementById('insEtiqueta');
      if (etiquetaEl) etiquetaEl.value = '';
      syncEtiquetaChipsUI('');

      const precioMayEl = document.getElementById('insPrecioMayorista');
      if (precioMayEl) precioMayEl.value = '';
      const cantMinEl = document.getElementById('insCantidadMinimaMayorista');
      if (cantMinEl) cantMinEl.value = '';
    }

    function openAddInsumoModal(idToEdit) {
      const titulo = document.getElementById('addInsumoTitle');
      const submitBtn = document.getElementById('addInsumoSubmitBtn');
      sincronizarSugerenciasYSelectEtiquetas();

      if (idToEdit) {
        const listaActual = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
        const i = listaActual.find((x) => x.id === Number(idToEdit));
        if (!i) return;
        insumoEditId = i.id;
        resetInsumoForm();
        fillInsumoForm(i);
        if (titulo) titulo.textContent = 'Editar producto';
        if (submitBtn) submitBtn.textContent = 'Guardar cambios';
      } else {
        insumoEditId = null;
        resetInsumoForm();
        if (titulo) titulo.textContent = 'Agregar producto';
        if (submitBtn) submitBtn.textContent = 'Agregar al stock';
      }

      if (typeof window.openAdminDialog === 'function') {
        window.openAdminDialog(addInsumoOverlay);
      } else {
        addInsumoOverlay?.showModal?.();
      }
    }

    function closeAddInsumoModal() {
      if (typeof window.closeAdminDialog === 'function') {
        window.closeAdminDialog(addInsumoOverlay);
      } else {
        addInsumoOverlay?.close?.();
      }
      insumoEditId = null;
    }

    document.getElementById('stockSearch')?.addEventListener('input', renderStock);

    document.getElementById('stockCatalogFilters')?.addEventListener('click', (e) => {
      const btn = e.target.closest('.pill[data-catalogo]');
      if (!btn) return;
      filtroCatalogoAdmin = btn.dataset.catalogo || 'TODOS';
      document.querySelectorAll('#stockCatalogFilters .pill').forEach((p) => {
        const active = p === btn;
        p.classList.toggle('active', active);
        p.setAttribute('aria-pressed', String(active));
      });
      renderStock();
    });

    document.getElementById('stockEtiquetaFilter')?.addEventListener('change', (e) => {
      filtroEtiquetaAdmin = e.target.value || 'TODAS';
      renderStock();
    });

    document.getElementById('insEtiqueta')?.addEventListener('input', (e) => {
      e.target.removeAttribute('aria-invalid');
      limpiarErroresModalInsumo();
      syncEtiquetaChipsUI(e.target.value);
    });

    document.querySelectorAll('.etiqueta-sugerencia-chip').forEach((btn) => {
      btn.addEventListener('click', () => {
        const etiqueta = btn.dataset.etiqueta || '';
        const input = document.getElementById('insEtiqueta');
        if (input) {
          input.value = etiqueta;
          input.removeAttribute('aria-invalid');
        }
        limpiarErroresModalInsumo();
        syncEtiquetaChipsUI(etiqueta);
      });
    });

    ['insPersonalizable', 'insBasico', 'insTaza'].forEach((id) => {
      document.getElementById(id)?.addEventListener('change', limpiarErroresModalInsumo);
    });

    document.getElementById('openAddInsumoBtn')?.addEventListener('click', () => openAddInsumoModal());
    document.getElementById('addInsumoClose')?.addEventListener('click', closeAddInsumoModal);
    addInsumoOverlay?.addEventListener('close', () => {
      addInsumoOverlay.returnValue = '';
      insumoEditId = null;
    });
    document.getElementById('insumoDrawerClose')?.addEventListener('click', closeInsumoDrawer);
    insumoDrawerOverlay?.addEventListener('click', closeInsumoDrawer);

    document.getElementById('insFotoRemove')?.addEventListener('click', () => {
      const wrap = document.getElementById('insFotoPreviewWrap');
      const img = document.getElementById('insFotoPreview');
      const input = document.getElementById('insFoto');
      if (wrap) wrap.style.display = 'none';
      if (img) img.src = '';
      if (input) input.value = '';
    });

    document.getElementById('btnAgregarVariante')?.addEventListener('click', () => {
      const input = document.getElementById('nuevoVarianteInput');
      agregarNuevaVariante(input?.value);
    });

    document.getElementById('nuevoVarianteInput')?.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        if (e.isComposing || e.keyCode === 229) return;
        agregarNuevaVariante(e.target.value);
      }
    });

    document.getElementById('btnAgregarTalle')?.addEventListener('click', () => {
      const input = document.getElementById('nuevoTalleInput');
      agregarNuevoTalle(input?.value);
    });

    document.getElementById('nuevoTalleInput')?.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        if (e.isComposing || e.keyCode === 229) return;
        agregarNuevoTalle(e.target.value);
      }
    });

    document.querySelectorAll('.talle-sugerencia-chip').forEach((btn) => {
      btn.addEventListener('click', () => {
        const talle = btn.getAttribute('data-talle');
        if (!talle) return;
        const idx = tallesDinamicos.findIndex((t) => t.toLowerCase() === talle.trim().toLowerCase());
        if (idx >= 0) {
          tallesDinamicos.splice(idx, 1);
          renderTallesDinamicos();
        } else {
          agregarNuevoTalle(talle);
        }
      });
    });

    document.querySelectorAll('.sugerencia-chip[data-color]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const color = btn.getAttribute('data-color');
        agregarNuevaVariante(color);
      });
    });

    document.getElementById('insumoDrawerEditar')?.addEventListener('click', () => {
      if (!insumoDrawerActualId) return;
      openAddInsumoModal(insumoDrawerActualId);
    });

    document.getElementById('insumoDrawerFotoEliminar')?.addEventListener('click', async () => {
      if (!insumoDrawerActualId) return;
      const listaActual = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
      const i = listaActual.find((x) => x.id === insumoDrawerActualId);
      if (!i) return;

      const ok = await window.confirmarAccionAdmin({
        titulo: 'Eliminar foto del producto',
        mensaje: '¿Eliminar la foto de este producto?',
        textoConfirmar: 'Eliminar foto',
        peligro: true
      });
      if (!ok) return;

      try {
        await apiPut(`/api/insumos/${insumoDrawerActualId}`, {
          nombre: i.nombre,
          cantidad: i.cantidad,
          minimo: i.minimo,
          unidad: i.unidad,
          categoria: i.categoria,
          etiqueta: i.etiqueta,
          precio: i.precio,
          proveedor: i.proveedor,
          personalizable: i.personalizable,
          basico: i.basico,
          disenoListo: i.disenoListo,
          remera: i.remera,
          taza: i.taza,
          foto: null
        });
        await cargarInsumos();
        renderStock();
        openInsumoDrawer(insumoDrawerActualId);
      } catch (err) {
        window.mostrarAvisoAdmin?.('No se pudo eliminar la foto. Revisá la conexión con el servidor.', 'error');
      }
    });

    document.getElementById('insumoDrawerEliminar')?.addEventListener('click', async () => {
      if (!insumoDrawerActualId) return;
      const listaActual = Array.isArray(window.insumosData) ? window.insumosData : (typeof insumosData !== 'undefined' ? insumosData : []);
      const i = listaActual.find((x) => x.id === insumoDrawerActualId);
      const ok = await window.confirmarAccionAdmin({
        titulo: 'Eliminar producto',
        mensaje: `¿Eliminar "${i ? i.nombre : ''}" del stock? Esta acción no se puede deshacer.`,
        textoConfirmar: 'Eliminar producto',
        peligro: true
      });
      if (!ok) return;

      try {
        await apiDelete(`/api/insumos/${insumoDrawerActualId}`);
        closeInsumoDrawer();
        await cargarInsumos();
        renderStock();
      } catch (err) {
        window.mostrarAvisoAdmin?.('No se pudo eliminar el insumo.', 'error');
      }
    });

    document.getElementById('addInsumoForm')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      limpiarErroresModalInsumo();

      const nombre = document.getElementById('insNombre').value.trim();
      const cantidad = Number(document.getElementById('insCantidad').value);
      const unidad = document.getElementById('insUnidad').value.trim();
      const minimo = Number(document.getElementById('insMinimo').value);
      const precio = Number(document.getElementById('insPrecio').value);

      const precioMayoristaVal = document.getElementById('insPrecioMayorista')?.value;
      const cantMinVal = document.getElementById('insCantidadMinimaMayorista')?.value;
      const checkMay = validarDescuentoMayorista(precio, precioMayoristaVal, cantMinVal);
      if (!checkMay.ok) {
        const targetId = checkMay.field === 'cantidadMinimaMayorista'
          ? 'insCantidadMinimaMayorista'
          : 'insPrecioMayorista';
        mostrarErrorModalInsumo(checkMay.error, document.getElementById(targetId));
        return;
      }
      const precioMayorista = checkMay.precioMayorista;
      const cantidadMinimaMayorista = checkMay.cantidadMinimaMayorista;
      const limpiarPrecioMayorista = checkMay.limpiarPrecioMayorista;

      const proveedor = document.getElementById('insProveedor').value.trim();
      const publicarEnTienda = document.getElementById('insPublicar')?.checked === true;
      const personalizable = document.getElementById('insPersonalizable')?.checked === true;
      const basico = document.getElementById('insBasico')?.checked === true;
      const taza = document.getElementById('insTaza')?.checked === true;
      const etiquetaEl = document.getElementById('insEtiqueta');
      const etiqueta = normalizarEtiqueta(etiquetaEl?.value);
      const fotoFile = document.getElementById('insFoto')?.files?.[0] || null;

      if (!nombre || !unidad) return;

      if (!personalizable && !basico && !taza) {
        mostrarErrorModalInsumo(
          'Elegí al menos un catálogo donde aparezca el producto (Personalizar, Básicos o Tazas).',
          document.getElementById('insPersonalizable')
        );
        return;
      }

      if (!etiqueta) {
        mostrarErrorModalInsumo(
          'Ingresá o seleccioná el tipo/etiqueta del producto (ej: Campera, Remera, Buzo, Taza).',
          etiquetaEl
        );
        return;
      }

      try {
        let foto;
        if (fotoFile) {
          foto = await fileToBase64(fotoFile);
        } else {
          const wrap = document.getElementById('insFotoPreviewWrap');
          const img = document.getElementById('insFotoPreview');
          foto = (wrap && wrap.style.display !== 'none' && img?.src) ? img.src : null;
        }

        const fotosPorColor = {};
        variantesDinamicas.forEach((v) => {
          if (v.nombre && v.nombre.trim()) {
            fotosPorColor[v.nombre.trim()] = v.foto || '';
          }
        });

        const payload = {
          nombre,
          cantidad,
          minimo,
          unidad,
          precio,
          precioMayorista,
          cantidadMinimaMayorista,
          limpiarPrecioMayorista,
          proveedor,
          foto,
          fotosPorColor,
          publicarEnTienda,
          personalizable,
          basico,
          disenoListo: false,
          taza,
          etiqueta,
          talles: tallesDinamicos.slice()
        };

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
            : `${nombre}: se agregaron ${cantidad} ${unidad} al stock.`;
          toast.classList.add('show');
          setTimeout(() => toast.classList.remove('show'), 3000);
        }

        if (insumoEditId && insumoDrawer?.classList.contains('open')) {
          openInsumoDrawer(insumoEditId);
        }

        resetInsumoForm();
        setTimeout(closeAddInsumoModal, 700);
      } catch (err) {
        mostrarErrorModalInsumo(
          (err && err.message) || (insumoEditId
            ? 'No se pudo actualizar el producto.'
            : 'No se pudo guardar el producto. Revisá la conexión con el servidor.'),
          null
        );
      }
    });

    window.renderStock = renderStock;
    window.openInsumoDrawer = openInsumoDrawer;
    window.closeInsumoDrawer = closeInsumoDrawer;
    window.openAddInsumoModal = openAddInsumoModal;
    window.closeAddInsumoModal = closeAddInsumoModal;

    renderStock();
  }

  return {
    ETIQUETAS_SUGERIDAS_DEFAULT: ETIQUETAS_SUGERIDAS_DEFAULT,
    normalizarEtiqueta: normalizarEtiqueta,
    normalizarListaTalles: normalizarListaTalles,
    obtenerCatalogosProducto: obtenerCatalogosProducto,
    validarDescuentoMayorista: validarDescuentoMayorista,
    filtrarProductosAdmin: filtrarProductosAdmin
  };
});
