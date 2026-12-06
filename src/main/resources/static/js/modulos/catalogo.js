/* =========================================================
   MZ Sublimaciones — Catálogo de productos, modos y filtros dinámicos
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.CatalogoTienda = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const MODOS_VALIDOS = new Set(['PERSONALIZAR', 'BASICOS', 'TAZAS', 'DISENOS_LISTOS']);

  function normalizarEtiquetaSlug(texto) {
    const slug = String(texto || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '');
    return slug || 'otros';
  }

  function resolverEtiquetaProducto(product) {
    if (!product || typeof product !== 'object') return 'Otros';
    const explicit = String(product.etiqueta || '').trim();
    if (explicit) return explicit;
    const nameLower = String(product.nombre || product.name || '').toLowerCase();
    if (product.taza === true || product.categoriaComercial === 'TAZA' || nameLower.includes('taza')) {
      return 'Taza';
    }
    if (product.disenoListo === true || product.tipo === 'DIGITAL_PACK' || product.categoriaComercial === 'DIGITAL') {
      return 'Pack digital';
    }
    if (product.remera === true || nameLower.includes('remera')) {
      return 'Remera';
    }
    if (nameLower.includes('campera')) return 'Campera';
    if (nameLower.includes('buzo')) return 'Buzo';
    if (nameLower.includes('gorra')) return 'Gorra';
    return 'Otros';
  }

  function construirFiltrosDinamicos(productos) {
    const list = Array.isArray(productos) ? productos : [];
    const mapa = new Map();

    list.forEach((p) => {
      if (!p) return;
      const label = resolverEtiquetaProducto(p);
      const slug = p.etiquetaSlug || normalizarEtiquetaSlug(label);
      if (!mapa.has(slug)) {
        mapa.set(slug, { slug, label, count: 0 });
      }
      mapa.get(slug).count += 1;
    });

    const ordenados = Array.from(mapa.values()).sort((a, b) =>
      a.label.localeCompare(b.label, 'es', { sensitivity: 'base' })
    );

    return [{ slug: 'todos', label: 'Todos', count: list.length }, ...ordenados];
  }

  function resolverModoCatalogo(pathname, attrMode) {
    const cleanAttr = typeof attrMode === 'string' ? attrMode.trim().toUpperCase() : '';
    if (MODOS_VALIDOS.has(cleanAttr)) {
      return cleanAttr;
    }

    const path = String(pathname || '').trim();
    if (path === '/catalogo-basicos') return 'BASICOS';
    if (path === '/catalogo-tazas') return 'TAZAS';
    if (path === '/catalogo-disenos-listos' || path === '/catalogo-general') return 'DISENOS_LISTOS';
    return 'PERSONALIZAR';
  }

  function toProductCardModel(product) {
    const personalizable = product.personalizable === true;
    const basico = product.basico === true;
    const disenoListo = product.disenoListo === true;
    const nameLowerForTag = String(product.nombre || '').toLowerCase();
    const etiqueta = resolverEtiquetaProducto(product);
    const etiquetaSlug = normalizarEtiquetaSlug(etiqueta);
    const taza = product.taza === true || product.categoriaComercial === 'TAZA' || nameLowerForTag.includes('taza');
    const remera = !taza && (product.remera === true || etiquetaSlug === 'remera' || nameLowerForTag.includes('remera'));

    const categoryName = String(product.categoria || '').trim().toLowerCase();
    const isInsumo = categoryName === 'insumo' || categoryName === 'blancos' || categoryName === 'blanco';
    const isPersonalizableProduct = personalizable || basico || isInsumo;
    const category = isPersonalizableProduct ? 'insumo' : 'general';

    let filterCat = category;
    if (category === 'insumo' || personalizable || basico) {
      if (remera) filterCat = 'remera';
      else if (taza) filterCat = 'taza';
      else filterCat = 'insumo';
    } else {
      if (remera) filterCat = 'remera';
      else if (taza) filterCat = 'taza';
      else filterCat = 'papeleria';
    }

    return {
      id: Number(product.id),
      name: product.nombre || 'Producto sin nombre',
      cat: category,
      filterCat: filterCat,
      etiqueta: etiqueta,
      etiquetaSlug: etiquetaSlug,
      talles: Array.isArray(product.talles)
        ? product.talles.map((t) => String(t || '').trim()).filter(Boolean)
        : [],
      icon: remera ? 'shirt' : (taza ? 'mug' : 'paper'),
      price: Number(product.precioFijo != null ? product.precioFijo : (product.precio || 0)),
      precioFijo: product.precioFijo != null ? Number(product.precioFijo) : null,
      precioMayorista: product.precioMayorista != null && Number(product.precioMayorista) > 0 ? Number(product.precioMayorista) : null,
      cantidadMinimaMayorista: product.cantidadMinimaMayorista != null && Number(product.cantidadMinimaMayorista) >= 1
        ? Math.round(Number(product.cantidadMinimaMayorista))
        : null,
      desc: product.descripcion || 'Producto disponible para pedir.',
      photo: product.imagenPortadaUrl || product.foto || null,
      fotosPorColor: product.fotosPorColor || {},
      tipo: product.tipo || (disenoListo ? 'DIGITAL_PACK' : (isPersonalizableProduct ? 'FISICO_PERSONALIZADO' : 'FISICO_LISO')),
      categoriaComercial: product.categoriaComercial || (taza ? 'TAZA' : (disenoListo ? 'DIGITAL' : 'TEXTIL')),
      tecnicaDefault: product.tecnicaDefault || (isPersonalizableProduct && !taza ? 'SUBLIMACION' : 'NONE'),
      insumoBaseId: product.insumoBaseId != null ? Number(product.insumoBaseId) : null,
      disponibleBajoProduccion: product.disponibleBajoProduccion === true,
      personalizable,
      basico,
      disenoListo,
      remera,
      taza
    };
  }

  function filtrarProductosPorModo(productos, modo) {
    const list = Array.isArray(productos) ? productos : [];
    const modoResuelto = MODOS_VALIDOS.has(modo) ? modo : 'PERSONALIZAR';

    if (modoResuelto === 'PERSONALIZAR') {
      return list.filter((p) => p && p.personalizable === true);
    }
    if (modoResuelto === 'BASICOS') {
      return list.filter(
        (p) =>
          p &&
          (p.basico === true || p.tipo === 'FISICO_LISO') &&
          !p.taza &&
          p.categoriaComercial !== 'TAZA' &&
          p.tipo !== 'DIGITAL_PACK'
      );
    }
    if (modoResuelto === 'TAZAS') {
      return list.filter(
        (p) =>
          p &&
          (p.taza === true || p.categoriaComercial === 'TAZA') &&
          p.disenoListo !== true &&
          p.tipo !== 'DIGITAL_PACK'
      );
    }
    if (modoResuelto === 'DISENOS_LISTOS') {
      return list.filter(
        (p) => p && (p.disenoListo === true || p.tipo === 'DIGITAL_PACK' || (!p.personalizable && !p.basico && !p.taza))
      );
    }
    return list;
  }

  if (typeof document !== 'undefined') {
    const grid = document.getElementById('productGrid');
    const filterBar = document.getElementById('filterBar');
    const catStrip = document.querySelector('.cat-strip');
    let catalogProducts = [];
    window.catalogProducts = catalogProducts;

    function escapeHtml(value) {
      return String(value ?? '').replace(/[&<>"']/g, (ch) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      })[ch]);
    }

    function renderFilterChips(activeFilter) {
      if (!filterBar) return;
      const filtros = construirFiltrosDinamicos(catalogProducts);
      if (filtros.length <= 2) {
        filterBar.hidden = true;
        filterBar.replaceChildren();
        return;
      }

      filterBar.hidden = false;
      filterBar.replaceChildren();
      filtros.forEach((f) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        const isActive = f.slug === activeFilter;
        btn.className = 'chip' + (isActive ? ' is-active' : '');
        btn.dataset.filter = f.slug;
        btn.setAttribute('aria-pressed', String(isActive));

        const labelNode = document.createTextNode(f.label);
        const countSpan = document.createElement('span');
        countSpan.className = 'chip-count';
        countSpan.textContent = String(f.count);
        btn.append(labelNode, countSpan);
        filterBar.appendChild(btn);
      });
    }

    function renderProducts(filter) {
      if (!grid) return;

      const list =
        filter === 'todos'
          ? catalogProducts
          : catalogProducts.filter((p) => p.etiquetaSlug === filter);

      if (list.length === 0) {
        grid.innerHTML = '<p class="empty-state">Todavía no hay productos cargados para este filtro.</p>';
        return;
      }

      const productVisual = window.productVisual || (() => '');
      const money = window.money || ((n) => '$' + n);

      grid.innerHTML = list
        .map(
          (p) => {
            const tieneMayorista = p.tipo !== 'DIGITAL_PACK'
              && p.precioMayorista != null
              && p.precioMayorista > 0
              && p.precioMayorista < p.price;
            const mayBadge = tieneMayorista
              ? `<span class="product-wholesale-badge">${p.cantidadMinimaMayorista ? `Mayorista (${p.cantidadMinimaMayorista}+ u.): ${money(p.precioMayorista)}` : `Mayorista ${money(p.precioMayorista)}`}</span>`
              : '';
            return `
      <article
        class="product-card"
        data-id="${p.id}"
        tabindex="0"
        role="button"
      >
        <div class="product-icon-wrap">${productVisual(p)}</div>
        <span class="product-cat-tag">${escapeHtml(p.etiqueta)}</span>
        <h3 class="product-name">${escapeHtml(p.name)}</h3>
        <p class="product-desc">${escapeHtml(p.desc)}</p>
        <div class="product-row">
          <span class="product-price">${money(p.price)}</span>
          ${mayBadge}
        </div>
      </article>
    `;
          }
        )
        .join('');
    }

    function setActiveFilter(filter) {
      const target = filter || 'todos';
      renderFilterChips(target);
      renderProducts(target);
    }

    async function loadCatalogProducts() {
      if (!grid) return;

      try {
        const response = await fetch('/api/publico/productos');
        if (!response.ok) {
          throw new Error('No se pudo cargar el catálogo');
        }

        const data = await response.json();
        const pathname = window.location ? window.location.pathname : '';
        const attrMode = document.body?.dataset?.catalogMode;
        const modo = resolverModoCatalogo(pathname, attrMode);

        const titleEl = document.getElementById('catalogTitle');
        if (titleEl && !titleEl.textContent.trim()) {
          titleEl.textContent = modo === 'BASICOS' ? 'Básicos' : (modo === 'TAZAS' ? 'Básicos (tazas)' : (modo === 'DISENOS_LISTOS' ? 'Diseños listos' : 'Personalizar'));
        }

        catalogProducts = Array.isArray(data)
          ? filtrarProductosPorModo(data.map(toProductCardModel), modo)
          : [];

        window.catalogProducts = catalogProducts;
        setActiveFilter('todos');
      } catch (error) {
        catalogProducts = [];
        window.catalogProducts = catalogProducts;
        if (filterBar) filterBar.hidden = true;
        if (grid) {
          grid.innerHTML = '<p class="empty-state">Todavía no hay productos publicados para la venta.</p>';
        }
      }
    }

    if (filterBar) {
      filterBar.addEventListener('click', (e) => {
        const chip = e.target.closest('.chip');
        if (!chip) return;
        setActiveFilter(chip.dataset.filter);
      });
    }

    if (catStrip) {
      catStrip.addEventListener('click', (e) => {
        const card = e.target.closest('.cat-card');
        if (!card) return;
        setActiveFilter(card.dataset.filter);
        const prodEl = document.getElementById('productos');
        if (prodEl) prodEl.scrollIntoView({ behavior: 'smooth' });
      });
    }

    if (grid) {
      grid.addEventListener('click', (e) => {
        const card = e.target.closest('.product-card');
        if (card && typeof window.openProductDetail === 'function') {
          window.openProductDetail(Number(card.dataset.id));
        }
      });

      grid.addEventListener('keydown', (e) => {
        const card = e.target.closest('.product-card');
        if (!card || e.target !== card) return;
        if ((e.key === 'Enter' || e.key === ' ') && typeof window.openProductDetail === 'function') {
          e.preventDefault();
          window.openProductDetail(Number(card.dataset.id));
        }
      });
    }

    loadCatalogProducts();
  }

  return {
    resolverModoCatalogo: resolverModoCatalogo,
    normalizarEtiquetaSlug: normalizarEtiquetaSlug,
    resolverEtiquetaProducto: resolverEtiquetaProducto,
    construirFiltrosDinamicos: construirFiltrosDinamicos,
    toProductCardModel: toProductCardModel,
    filtrarProductosPorModo: filtrarProductosPorModo
  };
});
