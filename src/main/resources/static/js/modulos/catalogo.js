/* =========================================================
   MZ Sublimaciones — Catálogo de productos y filtros
   ========================================================= */

(function () {
  'use strict';

  const grid = document.getElementById('productGrid');
  const filterBar = document.getElementById('filterBar');
  const catStrip = document.querySelector('.cat-strip');
  let catalogProducts = [];
  window.catalogProducts = catalogProducts;

  function toProductCardModel(product) {
    const personalizable = product.personalizable === true;
    const basico = product.basico === true;
    const disenoListo = product.disenoListo === true;
    const nameLowerForTag = String(product.nombre || '').toLowerCase();
    const remera = product.remera === true || nameLowerForTag.includes('remera');
    const taza = !remera && (product.taza === true || nameLowerForTag.includes('taza'));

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
      icon: remera ? 'shirt' : (taza ? 'mug' : 'paper'),
      price: Number(product.precioFijo != null ? product.precioFijo : (product.precio || 0)),
      precioFijo: product.precioFijo != null ? Number(product.precioFijo) : null,
      precioMayorista: product.precioMayorista ? Number(product.precioMayorista) : null,
      cantidadMinimaMayorista: product.cantidadMinimaMayorista ? Number(product.cantidadMinimaMayorista) : 10,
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

  function renderProducts(filter) {
    if (!grid) return;

    const list =
      filter === 'todos'
        ? catalogProducts
        : catalogProducts.filter((p) => p.filterCat === filter);

    if (list.length === 0) {
      grid.innerHTML = '<p class="empty-state">Todavía no hay productos cargados en esta categoría.</p>';
      return;
    }

    const productVisual = window.productVisual || (() => '');
    const CATEGORY_COLORS = window.CATEGORY_COLORS || {};
    const CATEGORY_LABELS = window.CATEGORY_LABELS || {};
    const money = window.money || ((n) => '$' + n);

    grid.innerHTML = list
      .map(
        (p) => `
      <article
        class="product-card"
        data-id="${p.id}"
        tabindex="0"
        role="button"
      >
        <div class="product-icon-wrap">${productVisual(p)}</div>
        <span
          class="product-cat-tag"
          style="background:${CATEGORY_COLORS[p.cat] || '#D6336C'}"
        >
          ${CATEGORY_LABELS[p.cat] || 'Sublimación'}
        </span>
        <h3 class="product-name">${p.name}</h3>
        <p class="product-desc">${p.desc}</p>
        <div class="product-row">
          <span class="product-price">${money(p.price)}</span>
          ${p.precioMayorista && p.precioMayorista > 0 ? `<span class="product-wholesale-badge" style="font-size:0.75rem; color:#059669; background:#ecfdf5; padding:2px 6px; border-radius:4px; font-weight:600; margin-left:auto;">Mayorista ${money(p.precioMayorista)}</span>` : ''}
        </div>
      </article>
    `
      )
      .join('');
  }

  function setActiveFilter(filter) {
    document.querySelectorAll('.chip').forEach((chip) => {
      chip.classList.toggle('is-active', chip.dataset.filter === filter);
    });
    renderProducts(filter);
  }

  async function loadCatalogProducts() {
    if (!grid) return;

    try {
      const response = await fetch('/api/publico/productos');
      if (!response.ok) {
        throw new Error('No se pudo cargar el catálogo');
      }

      const data = await response.json();
      const pathname = window.location.pathname;
      const titleEl = document.querySelector('.section-title');
      const subEl = document.querySelector('.section-sub');
      const filterBarEl = document.getElementById('filterBar');

      if (pathname === '/catalogo-personalizado') {
        if (titleEl) titleEl.textContent = 'Personalizar';
        if (subEl) subEl.textContent = 'Elegí la prenda, subí tu diseño y mirá cómo queda antes de pedir.';
        if (filterBarEl) {
          const insumoBtn = filterBarEl.querySelector('[data-filter="insumo"]');
          if (insumoBtn) insumoBtn.textContent = 'Otros';
        }
      } else if (pathname === '/catalogo-general') {
        if (titleEl) titleEl.textContent = 'Catálogo General';
        if (subEl) subEl.textContent = 'Prendas con prediseños y artículos de papelería.';
        if (filterBarEl) {
          const insumoBtn = filterBarEl.querySelector('[data-filter="insumo"]');
          if (insumoBtn) insumoBtn.textContent = 'Otros';
        }
      }

      catalogProducts = Array.isArray(data)
        ? data.map(toProductCardModel).filter((p) => {
            if (pathname === '/catalogo-personalizado') {
              return p.personalizable === true || p.basico === true;
            } else if (pathname === '/catalogo-general') {
              return p.disenoListo === true || (!p.personalizable && !p.basico);
            }
            return true;
          })
        : [];

      window.catalogProducts = catalogProducts;
      setActiveFilter('todos');
    } catch (error) {
      catalogProducts = [];
      window.catalogProducts = catalogProducts;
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
})();

