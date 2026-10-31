/* =========================================================
   MZ Sublimaciones — script
   ========================================================= */

(function () {
  'use strict';

  window.onerror = function(msg, url, line, col, error) {
    if (url && url.includes('script.js')) {
      alert(`CRASH in script.js line ${line}: ${msg}`);
    }
  };

  /* ---------- datos de productos (desde el backend) ---------- */

  const CATEGORY_LABELS = {
    papeleria: 'Papelería',
    insumo: 'Sublimación'
  };

  const CATEGORY_COLORS = {
    papeleria: '#12A6B0',
    insumo: '#D6336C'
  };

  // Pre-export helpers so they are available even if the script crashes later
  window.mzCart = window.mzCart || {};
  window.mzCart.items = [];
  
  function money(m) {
    if (m === undefined || m === null) return "$0";
    return "$" + Number(m).toLocaleString('es-AR');
  }
  window.money = money;

  const ICONS = {
    mug: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><path d="M10 10h22v18a11 11 0 0 1-22 0z"/><path d="M32 16h4a6 6 0 0 1 0 12h-4"/></svg>',
    shirt: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5" stroke-linejoin="round"><path d="M16 8 8 14v8h5v18h22V22h5v-8l-8-6-8 5z"/></svg>',
    plate: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><circle cx="24" cy="24" r="15"/><circle cx="24" cy="24" r="6"/></svg>',
    keychain: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><circle cx="16" cy="14" r="6"/><path d="M20 18l14 14M28 26l6-6M32 30l6-6" stroke-linecap="round"/></svg>',
    paper: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><rect x="10" y="8" width="20" height="32" rx="2"/><path d="M30 14h8v22a4 4 0 0 1-8 0z"/></svg>',
    press: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><rect x="8" y="10" width="32" height="8" rx="1.5"/><path d="M24 22v10M18 32h12" stroke-linecap="round"/><rect x="10" y="34" width="28" height="6" rx="1.5"/></svg>'
  };

  /* ---------- constante de contacto ---------- */

  const WHATSAPP_NUMBER = '5493624941616';

  /* ---------- helpers de render ---------- */

  function escapeAttr(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/"/g, '&quot;')
      .replace(/</g, '&lt;');
  }
  window.escapeAttr = escapeAttr;

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }
  window.escapeHtml = escapeHtml;

  /* La foto la sube el admin en el panel; si el producto no tiene,
     se cae al ícono de la categoría como antes. */
  function productVisual(product) {
    if (product.photo) {
      return `<img src="${escapeAttr(product.photo)}" alt="${escapeAttr(product.name)}">`;
    }
    return ICONS[product.icon] || '';
  }

  /* ---------- render de productos ---------- */

  const grid = document.getElementById('productGrid');
  const filterBar = document.getElementById('filterBar');
  const catStrip = document.querySelector('.cat-strip');
  let catalogProducts = [];

  function money(n) {
    return '$' + Number(n || 0).toLocaleString('es-AR');
  }

  function toProductCardModel(product) {
    const personalizable = product.personalizable === true;
    const basico = product.basico === true;
    const disenoListo = product.disenoListo === true;

    // Backward compatibility for old categories
    const categoryName = String(product.categoria || '').trim().toLowerCase();
    const isInsumo = categoryName === 'insumo' || categoryName === 'blancos' || categoryName === 'blanco';
    
    // Si es personalizable o insumo, la categoría principal para la lógica es 'insumo'
    const isPersonalizableProduct = personalizable || basico || isInsumo;
    const category = isPersonalizableProduct ? 'insumo' : 'general';

    const nameLower = String(product.nombre || '').toLowerCase();
    
    let filterCat = category;
    if (category === 'insumo' || personalizable || basico) {
      if (nameLower.includes('remera')) filterCat = 'remera';
      else if (nameLower.includes('taza')) filterCat = 'taza';
      else filterCat = 'insumo';
    } else {
      if (nameLower.includes('remera')) filterCat = 'remera';
      else if (nameLower.includes('taza')) filterCat = 'taza';
      else filterCat = 'papeleria';
    }

    const iconKey = 'paper';

    return {
      id: Number(product.id),
      name: product.nombre || 'Producto sin nombre',
      cat: category, // 'insumo' para personalizar, 'general' para el resto
      filterCat: filterCat,
      icon: iconKey,
      price: Number(product.precio || 0),
      desc: product.descripcion || 'Producto disponible para pedir.',
      photo: product.foto || null,
      fotosPorColor: product.fotosPorColor || {},
      personalizable,
      basico,
      disenoListo
    };
  }

  async function loadCatalogProducts() {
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
        
      setActiveFilter('todos');
    } catch (error) {
      catalogProducts = [];
      if (grid) {
        grid.innerHTML = '<p class="empty-state">Todavía no hay productos publicados para la venta.</p>';
      }
    }
  }

  function renderProducts(filter) {
    const list = filter === 'todos'
      ? catalogProducts
      : catalogProducts.filter((p) => p.filterCat === filter);

    if (!grid) return;

    if (list.length === 0) {
      grid.innerHTML =
        '<p class="empty-state">Todavía no hay productos cargados en esta categoría.</p>';
      return;
    }

    grid.innerHTML = list.map((p) => `
      <article
        class="product-card"
        data-id="${p.id}"
        tabindex="0"
        role="button"
      >
        <div class="product-icon-wrap">${productVisual(p)}</div>

        <span
          class="product-cat-tag"
          style="background:${CATEGORY_COLORS[p.cat]}"
        >
          ${CATEGORY_LABELS[p.cat]}
        </span>

        <h3 class="product-name">${p.name}</h3>

        <p class="product-desc">${p.desc}</p>

        <div class="product-row">
          <span class="product-price">${money(p.price)}</span>
        </div>
      </article>
    `).join('');
  }

  loadCatalogProducts();

  /* ---------- filtros ---------- */

  function setActiveFilter(filter) {
    document.querySelectorAll('.chip').forEach((chip) => {
      chip.classList.toggle(
        'is-active',
        chip.dataset.filter === filter
      );
    });

    renderProducts(filter);
  }

  if (filterBar) {
    if (filterBar) filterBar.addEventListener('click', (e) => {
      const chip = e.target.closest('.chip');

      if (!chip) return;

      setActiveFilter(chip.dataset.filter);
    });
  }

  if (catStrip) {
    if (catStrip) catStrip.addEventListener('click', (e) => {
      const card = e.target.closest('.cat-card');

      if (!card) return;

      setActiveFilter(card.dataset.filter);

      document
        .getElementById('productos')
        .scrollIntoView({
          behavior: 'smooth'
        });
    });
  }

  /* ---------- toast ---------- */

  const toast = document.getElementById('toast');
  let toastTimer = null;

  function showToast(message) {
    toast.textContent = message;
    toast.classList.add('is-visible');

    clearTimeout(toastTimer);

    toastTimer = setTimeout(() => {
      toast.classList.remove('is-visible');
    }, 2200);
  }
  window.showToast = showToast;

  /* ---------- modal de detalle de producto ---------- */

  const productOverlay = document.getElementById('productOverlay');
  const productClose = document.getElementById('productClose');
  const productDetailVisual = document.getElementById('productDetailVisual');
  const productDetailCat = document.getElementById('productDetailCat');
  const productTitleEl = document.getElementById('productTitle');
  const productDetailDesc = document.getElementById('productDetailDesc');
  const productDetailPrice = document.getElementById('productDetailPrice');
  const productForm = document.getElementById('productForm');
  const productFormMsg = document.getElementById('productFormMsg');
  const productNotas = document.getElementById('productNotas');

  let currentProduct = null;

  function openProductDetail(id) {
    const product = catalogProducts.find((p) => p.id === id);

    if (!product) return;

    currentProduct = product;

    productDetailVisual.innerHTML = productVisual(product);

    productDetailCat.textContent =
      CATEGORY_LABELS[product.cat];

    productDetailCat.style.background =
      CATEGORY_COLORS[product.cat];

    productTitleEl.textContent = product.name;

    productDetailDesc.textContent =
      product.desc;

    productDetailPrice.textContent =
      money(product.price);

    const esPersonalizable = product.personalizable || product.basico || product.cat === 'insumo';
    const esRemera = product.name.toLowerCase().includes('remera');
    const esTaza = product.name.toLowerCase().includes('taza');

    const variantsContainer = document.getElementById('productVariants');
    const colorSelect = document.getElementById('productColor');
    const talleSelect = document.getElementById('productTalle');
    const colorLabel = document.getElementById('productColorLabel');
    const talleLabel = document.getElementById('productTalleLabel');

    if (variantsContainer) {
      variantsContainer.hidden = false;

      const customVariants = product.fotosPorColor ? Object.keys(product.fotosPorColor).filter(k => k && k.trim()) : [];

      if (customVariants.length > 0) {
        if (colorLabel) colorLabel.textContent = esRemera ? 'Color' : 'Variante / Color';
        if (colorSelect) {
          colorSelect.innerHTML = customVariants.map((v, idx) => `
            <option value="${escapeAttr(v)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(v)}</option>
          `).join('');
        }
      } else {
        if (esRemera) {
          if (colorLabel) colorLabel.textContent = 'Color';
          if (colorSelect) {
            colorSelect.innerHTML = `
              <option value="Blanco" selected>Blanco</option>
              <option value="Negro">Negro</option>
              <option value="Gris Melange">Gris Melange</option>
            `;
          }
        } else if (esTaza) {
          if (colorLabel) colorLabel.textContent = 'Color / Modelo';
          if (colorSelect) {
            colorSelect.innerHTML = `
              <option value="Cerámica Blanca" selected>Cerámica Blanca</option>
              <option value="Taza Mágica">Taza Mágica</option>
              <option value="Asa y Fondo Color">Asa y Fondo Color</option>
            `;
          }
        } else {
          if (colorLabel) colorLabel.textContent = 'Color';
          if (colorSelect) {
            colorSelect.innerHTML = `
              <option value="Blanco" selected>Blanco</option>
              <option value="Negro">Negro</option>
            `;
          }
        }
      }

      if (esRemera) {
        if (talleLabel) talleLabel.textContent = 'Talle';
        if (talleSelect) {
          talleSelect.innerHTML = `
            <option value="S">S</option>
            <option value="M" selected>M</option>
            <option value="L">L</option>
            <option value="XL">XL</option>
            <option value="XXL">XXL</option>
          `;
        }
      } else if (esTaza) {
        if (talleLabel) talleLabel.textContent = 'Tamaño';
        if (talleSelect) {
          talleSelect.innerHTML = `
            <option value="Estándar (11 oz)" selected>Estándar (11 oz)</option>
            <option value="Grande (15 oz)">Grande (15 oz)</option>
          `;
        }
      } else {
        if (talleLabel) talleLabel.textContent = 'Tamaño';
        if (talleSelect) {
          talleSelect.innerHTML = `
            <option value="Estándar" selected>Estándar</option>
            <option value="Grande">Grande</option>
          `;
        }
      }

      const actualizarVisualPorColor = () => {
        const colorVal = colorSelect ? colorSelect.value : null;
        if (colorVal && product.fotosPorColor && product.fotosPorColor[colorVal]) {
          productDetailVisual.innerHTML = `<img src="${escapeAttr(product.fotosPorColor[colorVal])}" alt="${escapeAttr(product.name)} - ${escapeAttr(colorVal)}" style="width:100%;height:100%;object-fit:cover;border-radius:12px;">`;
        } else {
          productDetailVisual.innerHTML = productVisual(product);
        }
      };
      if (colorSelect) {
        colorSelect.onchange = actualizarVisualPorColor;
        actualizarVisualPorColor();
      }
    }

    const btnSubmit = document.getElementById('productSubmitBtn');
    btnSubmit.textContent = esPersonalizable ? 'Confirmar y diseñar' : 'Agregar al carrito';

    productForm.reset();
    productFormMsg.textContent = '';

    productOverlay.hidden = false;
  }

  function closeProductDetail() {
    productOverlay.hidden = true;
    currentProduct = null;
  }

  if (productClose) {
    if (productClose) productClose.addEventListener('click', closeProductDetail);
  }

  if (productOverlay) {
    if (productOverlay) productOverlay.addEventListener('click', (e) => {
      if (e.target === productOverlay) {
        closeProductDetail();
      }
    });
  }

  document.addEventListener('keydown', (e) => {
    if (
      e.key === 'Escape' &&
      !productOverlay.hidden
    ) {
      closeProductDetail();
    }
  });

  function addProductDirectly(id) {
    const product = catalogProducts.find((item) => item.id === id);

    if (!product) return;

    addToCart({
      cartItemId: `${product.id}-${Date.now()}`,
      productId: product.id,
      nombre: product.name,
      precio: product.price,
      icon: product.icon,
      foto: product.photo,
      cat: product.cat,
      cantidad: 1,
      notas: '',
      unidades: [{ archivo: null, notas: '' }]
    });

    showToast(`Se agregó ${product.name} al carrito`);
  }

  if (grid) {
    if (grid) grid.addEventListener('click', (e) => {
      const addButton = e.target.closest('.add-btn');

      if (addButton) {
        e.stopPropagation();
        addProductDirectly(Number(addButton.dataset.id));
        return;
      }

      const card = e.target.closest('.product-card');

      if (card) {
        openProductDetail(Number(card.dataset.id));
      }
    });

    if (grid) grid.addEventListener('keydown', (e) => {
      const card = e.target.closest('.product-card');

      if (!card || e.target !== card) return;

      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        openProductDetail(Number(card.dataset.id));
      }
    });
  }

  if (productForm) {
    productForm.addEventListener('submit', (e) => {
      e.preventDefault();
      try {
        if (!currentProduct) {
          alert('No hay un producto seleccionado.');
          return;
        }

        const notasValue = productNotas ? productNotas.value.trim() : '';
        const esRemera = currentProduct.name.toLowerCase().includes('remera');
        
        const elColor = document.getElementById('productColor');
        const elTalle = document.getElementById('productTalle');
        const colorVal = elColor && elColor.value ? elColor.value : (esRemera ? 'Blanco' : 'Estándar');
        const talleVal = elTalle && elTalle.value ? elTalle.value : (esRemera ? 'M' : 'Estándar');

        const labelVariante = esRemera
          ? `(Color: ${colorVal}, Talle: ${talleVal})`
          : `(Color: ${colorVal}, Tamaño: ${talleVal})`;
        const notasFinales = notasValue ? `${labelVariante}\n${notasValue}`.trim() : labelVariante;

        const fotoVariante = (currentProduct.fotosPorColor && currentProduct.fotosPorColor[colorVal])
          ? currentProduct.fotosPorColor[colorVal]
          : currentProduct.photo;

        const cartItemId = `${currentProduct.id}-${Date.now()}`;
        addToCart({
          cartItemId: cartItemId,
          productId: currentProduct.id,
          nombre: currentProduct.name,
          precio: currentProduct.price,
          icon: currentProduct.icon,
          foto: fotoVariante,
          cat: currentProduct.cat,
          cantidad: 1,
          talle: talleVal,
          color: colorVal,
          notas: notasFinales,
          unidades: [{ archivoClave: null, archivoNombre: null, notas: '' }]
        });

        const cat = currentProduct.cat;
        const personalizable = currentProduct.personalizable;
        const basico = currentProduct.basico;

        closeProductDetail();

        if (cat === 'insumo' || personalizable || basico) {
          saveCart();
          const caraInicial = esRemera ? 'FRENTE' : 'FRENTE';
          window.location.href = `/editor?item=${cartItemId}&cara=${caraInicial}`;
        } else {
          saveCart();
          window.location.href = '/carrito';
        }
      } catch (err) {
        alert('Hubo un error al agregar al carrito: ' + err.message);
        console.error(err);
      }
    });
  }

  /* ---------- carrito ---------- */

  const cartCountEl =
    document.getElementById('cartCount');

  const cartOverlay =
    document.getElementById('cartOverlay');

  const cartBtn =
    document.getElementById('cartBtn');

  const cartClose =
    document.getElementById('cartClose');

  const cartItemsList = document.getElementById('cartItemsList');
  const cartTotalEl = document.getElementById('cartTotal');
  const cartCheckoutBtn = document.getElementById('cartCheckoutBtn');
  
  window.mzCart = window.mzCart || {};

  let cartItems = [];
  try {
    const saved = localStorage.getItem('mz_cart');
    if (saved) cartItems = JSON.parse(saved);
  } catch(e) {}

  window.mzCart.items = cartItems;

  function saveCart() {
    window.mzCart.items = cartItems;
    localStorage.setItem('mz_cart', JSON.stringify(cartItems));
  }
  window.mzCart.saveCart = saveCart;

  function addToCart(item) {
    item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
      item.unidades?.[index] || { archivoClave: null, archivoNombre: null, notas: '' }
    );
    cartItems.push(item);
    saveCart();
    renderCart();
  }
  window.mzCart.addToCart = addToCart;

  function removeFromCart(cartItemId) {
    cartItems =
      cartItems.filter(
        (i) => i.cartItemId !== cartItemId
      );
    saveCart();
    renderCart();
  }
  window.mzCart.removeFromCart = removeFromCart;

  function cartTotal() {
    return cartItems.reduce(
      (acc, i) => acc + i.cantidad * i.precio,
      0
    );
  }

  window.mzCart.renderCart = renderCart;
  function renderCart() {
    const totalCantidad =
      cartItems.reduce(
        (acc, i) => acc + i.cantidad,
        0
      );

    if (cartCountEl) {
      cartCountEl.textContent = totalCantidad;
    }

    if (cartTotalEl) {
      cartTotalEl.textContent = money(cartTotal());
    }

    if (typeof window.renderCartPage === 'function' && document.body.classList.contains('page-carrito')) {
      window.renderCartPage(cartItems);
      return;
    }

    if (!cartItemsList) return;

    if (cartItems.length === 0) {
      cartItemsList.innerHTML =
        '<p class="cart-empty">Todavía no agregaste nada al carrito.</p>';

      return;
    }

    cartItemsList.innerHTML =
      cartItems.map((i) => `
        <div class="cart-item">

          <div class="cart-item-thumb">
            ${i.foto ? `<img src="${escapeAttr(i.foto)}" alt="" style="width:100%;height:100%;object-fit:cover;border-radius:8px;">` : (ICONS[i.icon] || '')}
          </div>

          <div class="cart-item-info">

            <h4>${escapeHtml(i.nombre)}</h4>

            <p>${money(i.precio)} c/u</p>

            ${
              i.notas
                ? `<p>Nota: ${escapeHtml(i.notas)}</p>`
                : ''
            }

          </div>

          <div class="cart-item-stepper-wrap">
            <span class="stepper-label">Cantidad</span>
            <div class="cart-item-stepper">
              <button type="button" class="stepper-btn stepper-minus" data-stepper-action="minus" data-cart-id="${i.cartItemId}">-</button>
              <input
                type="number"
                min="1"
                step="1"
                value="${i.cantidad}"
                data-cart-quantity="${i.cartItemId}"
                aria-label="Cantidad"
              >
              <button type="button" class="stepper-btn stepper-plus" data-stepper-action="plus" data-cart-id="${i.cartItemId}">+</button>
            </div>
          </div>

          ${i.cat === 'insumo' ? `
          <div class="cart-item-designs">
            ${i.unidades.slice(0, 20).map((unidad, index) => {
              const esRemera = i.nombre ? i.nombre.toLowerCase().includes('remera') : false;
              if (esRemera) {
                return `
                  <div class="cart-unit-row cart-unit-row-multiple">
                    <span class="cart-unit-label">Unidad ${index + 1}</span>
                    <div class="cart-unit-faces">
                        <button type="button" class="cart-unit-btn ${unidad.previewFrente ? 'has-design' : ''}" data-open-editor="${i.cartItemId}:${index}:FRENTE" data-producto-nombre="${escapeAttr(i.nombre || 'Producto')}" title="Frente">
                        ${unidad.previewFrente 
                            ? `<img src="${unidad.previewFrente}" class="cart-unit-thumb" alt="Frente"> <span class="cart-unit-status">Frente</span>` 
                            : `<span class="cart-unit-add">+ Frente</span>`}
                        </button>
                        <button type="button" class="cart-unit-btn ${unidad.previewEspalda ? 'has-design' : ''}" data-open-editor="${i.cartItemId}:${index}:ESPALDA" data-producto-nombre="${escapeAttr(i.nombre || 'Producto')}" title="Espalda">
                        ${unidad.previewEspalda 
                            ? `<img src="${unidad.previewEspalda}" class="cart-unit-thumb" alt="Espalda"> <span class="cart-unit-status">Espalda</span>` 
                            : `<span class="cart-unit-add">+ Espalda</span>`}
                        </button>
                    </div>
                  </div>
                `;
              } else {
                return `
                  <div class="cart-unit-row">
                    <span class="cart-unit-label">Unidad ${index + 1}</span>
                    <button type="button" class="cart-unit-btn ${unidad.preview ? 'has-design' : ''}" data-open-editor="${i.cartItemId}:${index}:FRENTE" data-producto-nombre="${escapeAttr(i.nombre || 'Producto')}" title="Hacer clic para editar el diseño">
                      ${unidad.preview 
                        ? `<img src="${unidad.preview}" class="cart-unit-thumb" alt="Preview"> <span class="cart-unit-status">Diseño listo</span>` 
                        : `<span class="cart-unit-add">+ Añadir diseño</span>`}
                    </button>
                  </div>
                `;
              }
            }).join('')}
            ${i.cantidad > 20 ? '<small class="cart-designs-limit">Máximo 20 diseños por pedido.</small>' : ''}
          </div>
          ` : ''}

          <button
            type="button"
            class="cart-item-remove"
            data-cart-id="${i.cartItemId}"
          >
            Quitar
          </button>

        </div>
      `).join('');
  }

  function openCart() {
    if (document.getElementById('cartOverlay')) {
      document.getElementById('cartOverlay').hidden = false;
    } else {
      window.location.href = '/carrito';
    }
  }

  function closeCart() {
    if (document.getElementById('cartOverlay')) {
      document.getElementById('cartOverlay').hidden = true;
    }
  }

  if (cartBtn) {
    if (cartBtn) cartBtn.addEventListener('click', (e) => {
      // Si no es un enlace, abrimos el modal
      if (cartBtn.tagName !== 'A') {
        openCart();
      }
    });
  }

  if (document.getElementById('cartClose')) {
    if (document.getElementById('cartClose')) document.getElementById('cartClose').addEventListener('click', closeCart);
  }

  if (cartOverlay) {
    if (cartOverlay) cartOverlay.addEventListener('click', (e) => {
      if (e.target === cartOverlay) closeCart();
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !cartOverlay.hidden) closeCart();
    });
  }
  if (cartItemsList) {
    if (cartItemsList) cartItemsList.addEventListener(
      'change',
      (e) => {
        const quantityInput = e.target.closest('[data-cart-quantity]');

      if (!quantityInput) return;

      const item = cartItems.find(
        (cartItem) => cartItem.cartItemId === quantityInput.dataset.cartQuantity
      );

      if (!item) return;

      item.cantidad = Math.max(1, Math.floor(Number(quantityInput.value) || 1));
      item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
        item.unidades[index] || { archivoClave: null, archivoNombre: null, notas: '' }
      );
      saveCart();
      renderCart();
    }
  );

  if (cartItemsList) cartItemsList.addEventListener('click', (e) => {
    // Stepper buttons for quantity
    const stepperBtn = e.target.closest('[data-stepper-action]');
    if (stepperBtn) {
      const cartItemId = stepperBtn.dataset.cartId;
      const item = cartItems.find((i) => i.cartItemId === cartItemId);
      if (item) {
        if (stepperBtn.dataset.stepperAction === 'plus') {
          item.cantidad++;
        } else if (stepperBtn.dataset.stepperAction === 'minus' && item.cantidad > 1) {
          item.cantidad--;
        }
        item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
          item.unidades[index] || { archivoClave: null, archivoNombre: null, notas: '' }
        );
        saveCart();
        renderCart();
      }
      return;
    }

    const removeBtn = e.target.closest('.cart-item-remove');
    if (removeBtn) {
      removeFromCart(removeBtn.dataset.cartId);
      return;
    }
    const btnEditor = e.target.closest('[data-open-editor]');
    if (!btnEditor) return;
    
    const parts = btnEditor.dataset.openEditor.split(':');
    const cartItemId = parts[0];
    const unitIndex = Number(parts[1]);
    const cara = parts[2] || 'FRENTE';
    const productName = btnEditor.dataset.productoNombre;
    
    const item = cartItems.find((cartItem) => cartItem.cartItemId === cartItemId);
    if (!item || !Number.isInteger(unitIndex) || !item.unidades[unitIndex]) return;

    const esRemera = productName.toLowerCase().includes('remera');
    const propArchivoClave = esRemera ? (cara === 'ESPALDA' ? 'archivoClaveEspalda' : 'archivoClaveFrente') : 'archivoClave';
    const propArchivoNombre = esRemera ? (cara === 'ESPALDA' ? 'archivoNombreEspalda' : 'archivoNombreFrente') : 'archivoNombre';
    const propPreview = esRemera ? (cara === 'ESPALDA' ? 'previewEspalda' : 'previewFrente') : 'preview';
    const propTransform = esRemera ? (cara === 'ESPALDA' ? 'transformDataEspalda' : 'transformDataFrente') : 'transformData';
    const propDpi = esRemera ? (cara === 'ESPALDA' ? 'dpiEspalda' : 'dpiFrente') : 'dpi';

    if (window.abrirEditorDiseno) {
        window.abrirEditorDiseno({
            productoNombre: productName,
            mostrarOpcionMultiples: item.cantidad > 1,
            cara: cara
        }, (resultado) => {
            const archivoClave = resultado.archivoClave;
            const archivoNombre = resultado.archivoNombre;

            // Guardar resultado
            if (resultado.aplicarATodos) {
                item.unidades.forEach(u => {
                    if (archivoClave) {
                        u[propArchivoClave] = archivoClave;
                        u[propArchivoNombre] = archivoNombre;
                    }
                    u[propPreview] = resultado.preview;
                    u[propTransform] = JSON.stringify(resultado.transform);
                    u[propDpi] = resultado.dpi;
                });
                showToast(`Diseño aplicado a todas las unidades (${cara.toLowerCase()}).`);
            } else {
                if (archivoClave) {
                    item.unidades[unitIndex][propArchivoClave] = archivoClave;
                    item.unidades[unitIndex][propArchivoNombre] = archivoNombre;
                }
                item.unidades[unitIndex][propPreview] = resultado.preview;
                item.unidades[unitIndex][propTransform] = JSON.stringify(resultado.transform);
                item.unidades[unitIndex][propDpi] = resultado.dpi;
                showToast('Diseño guardado en el carrito.');
            }
            
            saveCart();
            renderCart();
        });
    } else {
        showToast('El editor no está disponible temporalmente.');
    }
  });

  if (cartItemsList) cartItemsList.addEventListener(
    'click',
    (e) => {
      const btn =
        e.target.closest('.cart-item-remove');

      if (!btn) return;

      removeFromCart(
        btn.dataset.cartId
      );
    }
  );
  } // fin if (cartItemsList)

  /* ---------- formulario de datos del cliente / pedido ---------- */

  const orderOverlay = document.getElementById('orderOverlay');
  const orderClose = document.getElementById('orderClose');
  const orderForm = document.getElementById('orderForm');
  const orderMsg = document.getElementById('orderMsg');
  const orderSummary = document.getElementById('orderSummary');
  const orderEntrega = document.getElementById('orderEntrega');
  const orderDireccionGroup = document.getElementById('orderDireccionGroup');
  const orderDireccion = document.getElementById('orderDireccion');
  const orderSubmitBtn = document.getElementById('orderSubmitBtn');

  function renderOrderSummary() {
  if (!orderSummary) return;

  const contarDisenos = (item) => {
    return (item.unidades || []).filter((unit) =>
      Boolean(
        unit.archivoClave ||
        unit.archivoClaveFrente ||
        unit.archivoClaveEspalda ||
        unit.archivo
      )
    ).length;
  };

  orderSummary.innerHTML = `
    <p class="order-summary-label">
      Tu pedido (${cartItems.length}
      ${cartItems.length === 1 ? 'producto' : 'productos'})
    </p>

    <ul class="order-summary-list">
      ${cartItems.map((item) => {
        const cantidadDisenos = contarDisenos(item);

        return `
          <li>
            ${item.cantidad} × ${escapeHtml(item.nombre)}
            — ${money(item.cantidad * item.precio)}
            ${
              cantidadDisenos > 0
                ? `<small> · ${cantidadDisenos} unidad(es) con diseño</small>`
                : ''
            }
          </li>
        `;
      }).join('')}
    </ul>

    <p class="order-summary-total">
      Total: ${money(cartTotal())}
    </p>
  `;
}

  function openOrderForm() {
    if (cartItems.length === 0) {
      showToast('Tu carrito está vacío.');
      return;
    }

    renderOrderSummary();

    orderForm.reset();
    orderMsg.textContent = '';
    orderDireccionGroup.hidden = true;

    closeCart();
    orderOverlay.hidden = false;
  }

  function closeOrderForm() {
    orderOverlay.hidden = true;
  }

  if (orderClose) {
    if (orderClose) orderClose.addEventListener('click', closeOrderForm);
  }

  if (orderOverlay) {
    if (orderOverlay) orderOverlay.addEventListener('click', (e) => {
      if (e.target === orderOverlay) {
        closeOrderForm();
      }
    });
  }

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && orderOverlay && !orderOverlay.hidden) {
      closeOrderForm();
    }
  });

  if (orderEntrega) {
    if (orderEntrega) orderEntrega.addEventListener('change', () => {
      orderDireccionGroup.hidden = orderEntrega.value !== 'envio';
    });
  }

  if (cartCheckoutBtn) {
    if (cartCheckoutBtn) cartCheckoutBtn.addEventListener(
      'click',
      openOrderForm
    );
  }

  
if (orderForm) {
  orderForm.addEventListener('submit', async (e) => {
    e.preventDefault();

    const nombre =
      document.getElementById('orderNombre')?.value.trim() || '';

    const telefono =
      document.getElementById('orderTelefono')?.value.trim() || '';

    const email =
      document.getElementById('orderEmail')?.value.trim() || '';

    const entrega = orderEntrega?.value || '';

    const direccion =
      orderDireccion?.value.trim() || '';

    const notas =
      document.getElementById('orderNotas')?.value.trim() || '';

    if (!nombre || !telefono) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent =
        'Completá al menos tu nombre y teléfono.';
      return;
    }

    if (entrega === 'envio' && !direccion) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent =
        'Ingresá la dirección de envío.';
      return;
    }

    if (!['envio', 'retiro'].includes(entrega)) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent =
        'Elegí una forma de entrega válida.';
      return;
    }

    if (!cartItems.length) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent = 'Tu carrito está vacío.';
      return;
    }

    if (cartItems.some((item) =>
      !Number.isInteger(Number(item.productId)) ||
      Number(item.productId) <= 0 ||
      !Number.isInteger(Number(item.cantidad)) ||
      Number(item.cantidad) < 1
    )) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent =
        'Hay un producto o una cantidad inválida en el carrito.';
      return;
    }

    orderSubmitBtn.disabled = true;
    orderMsg.style.color = '#8E9A98';
    orderMsg.textContent =
      'Registrando tu pedido y preparando el pago...';

    try {
      const items = cartItems.map((item) => {
        const unidadesOriginales = Array.isArray(item.unidades)
          ? item.unidades
          : [];

        const unidades = Array.from(
          { length: Number(item.cantidad) },
          (_, index) => {
            const unit = unidadesOriginales[index] || {};
            const disenos = [];

            // Remeras: cada unidad puede tener frente y espalda.
            const esRemera = String(item.nombre || '')
              .toLowerCase()
              .includes('remera');

            if (esRemera) {
              if (unit.archivoClaveFrente) {
                disenos.push({
                  archivoClave: unit.archivoClaveFrente,
                  archivoNombre:
                    unit.archivoNombreFrente || '',
                  notas: ''
                });
              }

              if (unit.archivoClaveEspalda) {
                disenos.push({
                  archivoClave: unit.archivoClaveEspalda,
                  archivoNombre:
                    unit.archivoNombreEspalda || '',
                  notas: ''
                });
              }
            } else {
              // Tazas y otros productos personalizables.
              const clave =
                unit.archivoClave || unit.archivo?.clave || null;

              const archivoNombre =
                unit.archivoNombre ||
                unit.archivo?.nombre ||
                '';

              if (clave) {
                disenos.push({
                  archivoClave: clave,
                  archivoNombre,
                  notas: ''
                });
              }
            }

            return {
              archivoClave: null,
              archivoNombre: null,
              notas: unit.notas || '',
              disenos
            };
          }
        );

        return {
          productoId: Number(item.productId),
          cantidad: Number(item.cantidad),
          talle: item.talle || null,
          color: item.color || null,
          notas: item.notas || '',
          unidades
        };
      });

      const response = await fetch('/api/publico/pedidos', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Accept': 'application/json'
        },
        body: JSON.stringify({
          nombre,
          telefono,
          email,
          formaEntrega: entrega,
          direccionEntrega: entrega === 'envio' ? direccion : '',
          notas,
          items
        })
      });

      let pedido;

      try {
        pedido = await response.json();
      } catch {
        throw new Error(
          'El servidor devolvió una respuesta inválida.'
        );
      }

      if (!response.ok) {
        throw new Error(
          pedido?.error ||
          pedido?.message ||
          'No se pudo registrar el pedido.'
        );
      }

      if (
        typeof pedido?.initPoint !== 'string' ||
        !/^https:\/\/\S+$/i.test(pedido.initPoint)
      ) {
        throw new Error(
          'El pedido pudo haberse registrado, pero no se recibió un enlace de pago válido. Verificá el pedido antes de volver a enviarlo.'
        );
      }

      orderMsg.style.color = '#12A6B0';
      orderMsg.textContent =
        `Pedido #${pedido.pedidoId} registrado. Redirigiendo a Mercado Pago...`;

      // No borrar el carrito antes de confirmar el pago.
      window.location.assign(pedido.initPoint);

    } catch (error) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent =
        error.message ||
        'No se pudo procesar el pedido. Intentá nuevamente.';

      console.error('Error durante el checkout:', error);

    } finally {
      orderSubmitBtn.disabled = false;
    }
  });
}
// Fin if (orderForm)

  renderCart();

  /* ---------- menú móvil ---------- */

  const navToggle =
    document.getElementById('navToggle');

  const mainNav =
    document.getElementById('mainNav');

  if (navToggle) {
    navToggle.addEventListener(
      'click',
      () => {

      const isOpen =
        mainNav.classList.toggle(
          'is-open'
        );

      navToggle.setAttribute(
        'aria-expanded',
        String(isOpen)
      );
    }
  );

  mainNav
    .querySelectorAll('a')
    .forEach((link) => {

      link.addEventListener(
        'click',
        () => {

          mainNav.classList.remove(
            'is-open'
          );

          navToggle.setAttribute(
            'aria-expanded',
            'false'
          );
        }
      );
    });
  } // Fin if (navToggle)

  /* ---------- newsletter ---------- */

  const newsletterForm =
    document.getElementById(
      'newsletterForm'
    );

  const formMsg =
    document.getElementById(
      'formMsg'
    );

  if (newsletterForm) {
    if (newsletterForm) newsletterForm.addEventListener(
      'submit',
      (e) => {

        e.preventDefault();

        const email =
          document.getElementById(
            'newsletterEmail'
          );

        if (!email.checkValidity()) {

          formMsg.textContent =
            'Ingresá un email válido.';

          formMsg.style.color =
            '#D6336C';

          return;
        }

        formMsg.textContent =
          '¡Listo! Te vamos a escribir con las novedades.';

        formMsg.style.color =
          '#12A6B0';

        newsletterForm.reset();
      }
    );
  }

  /* ---------- año en el footer ---------- */

  const yearEl = document.getElementById('year');
  if (yearEl) {
    yearEl.textContent = new Date().getFullYear();
  }

  /* ---------- API de autenticación ---------- */

  const API_BASE = '';

  async function registrarUsuario(
    nombre,
    email,
    password
  ) {

    const res = await fetch(
      `${API_BASE}/api/auth/registro`,
      {
        method: 'POST',

        headers: {
          'Content-Type':
            'application/json'
        },

        body: JSON.stringify({
          nombre,
          email,
          password
        })
      }
    );

    let data = null;

    try {
      data = await res.json();
    } catch (e) {
      /* respuesta sin body */
    }

    if (!res.ok) {

      const err = new Error(
        (
          data &&
          data.message
        ) ||
        'No se pudo completar el registro.'
      );

      err.status = res.status;

      throw err;
    }

    return data;
  }

  async function loginUsuario(
    email,
    password
  ) {

    const res = await fetch(
      `${API_BASE}/api/auth/login`,
      {
        method: 'POST',

        headers: {
          'Content-Type':
            'application/json'
        },

        body: JSON.stringify({
          email,
          password
        })
      }
    );

    let data = null;

    try {
      data = await res.json();
    } catch (e) {
      /* respuesta sin body */
    }

    if (!res.ok) {

      const err = new Error(
        (
          data &&
          data.message
        ) ||
        'Email o contraseña incorrectos.'
      );

      err.status = res.status;

      throw err;
    }

    return data;
  }

  /* ---------- fetch autenticado ---------- */

  function authFetch(
    url,
    options = {}
  ) {

    const token =
      getToken();

    const headers =
      Object.assign(
        {},
        options.headers,
        {
          Authorization:
            token
              ? `Bearer ${token}`
              : ''
        }
      );

    return fetch(
      url,
      Object.assign(
        {},
        options,
        { headers }
      )
    );
  }

  /* ---------- sesión ---------- */

  const TOKEN_KEY =
    'mzsub_token';

  const AUTH_KEY =
    'mzsub_user';

  function getUser() {

    try {

      return JSON.parse(
        localStorage.getItem(
          AUTH_KEY
        )
      );

    } catch (e) {

      return null;
    }
  }

  function getToken() {

    return localStorage.getItem(
      TOKEN_KEY
    );
  }

  function saveSession(
    token,
    user
  ) {

    localStorage.setItem(
      TOKEN_KEY,
      token
    );

    localStorage.setItem(
      AUTH_KEY,
      JSON.stringify(user)
    );
  }

  function clearSession() {

    localStorage.removeItem(
      TOKEN_KEY
    );

    localStorage.removeItem(
      AUTH_KEY
    );
  }

  function initials(nombre) {

    return nombre
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map(
        (w) => w[0].toUpperCase()
      )
      .join('');
  }

  /* ---------- elementos de autenticación ---------- */

  const navAuth =
    document.getElementById(
      'navAuth'
    );

  const overlay =
    document.getElementById(
      'registerOverlay'
    );

  const registerClose =
    document.getElementById(
      'registerClose'
    );

  const registerForm =
    document.getElementById(
      'registerForm'
    );

  const registerMsg =
    document.getElementById(
      'registerMsg'
    );

  const registerTitle =
    document.getElementById(
      'registerTitle'
    );

  const registerSub =
    document.getElementById(
      'registerSub'
    );

  const registerSubmitBtn =
    document.getElementById(
      'registerSubmitBtn'
    );

  const switchAuthText =
    document.getElementById(
      'switchAuthText'
    );

  const nombreGroup =
    document.getElementById(
      'nombreGroup'
    );

  const regNombre =
    document.getElementById(
      'regNombre'
    );

  let authMode =
    'register';

  function setAuthMode(mode) {

    authMode = mode;

    registerMsg.textContent = '';

    if (mode === 'register') {

      nombreGroup.hidden = false;

      regNombre.required = true;

      registerTitle.textContent =
        'Creá tu cuenta';

      registerSub.textContent =
        'Guardá tus datos y accedé más rápido la próxima vez.';

      registerSubmitBtn.textContent =
        'Crear cuenta';

      switchAuthText.innerHTML =
        '¿Ya tenés cuenta? <a href="#" id="switchAuthMode">Iniciar sesión</a>';

    } else {

      nombreGroup.hidden = true;

      regNombre.required = false;

      registerTitle.textContent =
        'Iniciá sesión';

      registerSub.textContent =
        'Ingresá con tu email y contraseña.';

      registerSubmitBtn.textContent =
        'Iniciar sesión';

      switchAuthText.innerHTML =
        '¿No tenés cuenta? <a href="#" id="switchAuthMode">Registrate</a>';
    }

    document
      .getElementById(
        'switchAuthMode'
      )
      .addEventListener(
        'click',
        (e) => {

          e.preventDefault();

          setAuthMode(
            authMode === 'register'
              ? 'login'
              : 'register'
          );
        }
      );
  }

  /* El modal sirve para registro y para login: el modo se elige al abrirlo.
     El botón de la home abre en 'login'; el registro sigue a mano con el
     link "¿No tenés cuenta? Registrate" del propio modal. */
  function openAuthModal(mode) {
    overlay.hidden = false;

    setAuthMode(mode);

    const foco = mode === 'login' ? regEmail : regNombre;

    if (foco) foco.focus();
  }

  // Mantengo el nombre viejo para no romper referencias externas
  function openRegisterModal() {
    openAuthModal('register');
  }

  function closeRegisterModal() {

    overlay.hidden = true;

    registerForm.reset();

    registerMsg.textContent = '';

    setAuthMode(
      'register'
    );
  }

  if (registerClose) {
    if (registerClose) registerClose.addEventListener('click', closeRegisterModal);
  }

  if (overlay) {
    if (overlay) overlay.addEventListener('click', (e) => {
      if (e.target === overlay) {
        closeRegisterModal();
      }
    });

    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !overlay.hidden) {
        closeRegisterModal();
      }
    });
  }

  /* ---------- cambiar entre login y registro ---------- */
  const switchAuthModeBtn = document.getElementById('switchAuthMode');
  if (switchAuthModeBtn) {
    if (switchAuthModeBtn) switchAuthModeBtn.addEventListener('click', (e) => {
      e.preventDefault();
      setAuthMode(authMode === 'register' ? 'login' : 'register');
    });
  }

  /* ---------- formulario de autenticación ---------- */

  if (registerForm) {
    if (registerForm) registerForm.addEventListener(
      'submit',
      async (e) => {

      e.preventDefault();

      const email =
        document
          .getElementById(
            'regEmail'
          )
          .value
          .trim();

      const pass =
        document
          .getElementById(
            'regPass'
          )
          .value;

      /* ---------- REGISTRO ---------- */

      if (authMode === 'register') {

        const nombre =
          document
            .getElementById(
              'regNombre'
            )
            .value
            .trim();

        if (
          !nombre ||
          !email ||
          pass.length < 6
        ) {

          registerMsg.textContent =
            'Completá todos los campos (contraseña de al menos 6 caracteres).';

          registerMsg.style.color =
            '#D6336C';

          return;
        }

        registerSubmitBtn.disabled =
          true;

        registerMsg.style.color =
          '#8E9A98';

        registerMsg.textContent =
          'Creando tu cuenta...';

        try {

          const data =
            await registrarUsuario(
              nombre,
              email,
              pass
            );

          saveSession(
            data.token,
            {
              nombre:
                data.nombre,

              email,

              rol:
                data.rol,

              desde:
                new Date().toLocaleDateString(
                  'es-AR',
                  {
                    month: 'long',
                    year: 'numeric'
                  }
                )
            }
          );

          closeRegisterModal();

          renderAuth();

  // Fallback limpio para imágenes con [data-fallback-src] (reemplaza onerror inline)
  document.querySelectorAll('img[data-fallback-src]').forEach(img => {
    img.addEventListener('error', () => {
      const fallback = img.dataset.fallbackSrc;
      if (fallback && img.src !== fallback) {
        img.src = fallback;
      }
    }, { once: true });
  });


          showToast(
            `¡Bienvenido, ${data.nombre.split(' ')[0]}!`
          );

          /*
           * El registro público crea CLIENTE.
           * Por eso vuelve al Index.
           */
          window.location.href = '/';

        } catch (err) {

          registerMsg.style.color =
            '#D6336C';

          registerMsg.textContent =
            err.status === 409 ||
            /registrad/i.test(
              err.message
            )
              ? 'Ese email ya tiene una cuenta. Probá iniciar sesión.'
              : 'No pudimos crear tu cuenta. Intentá de nuevo.';

        } finally {

          registerSubmitBtn.disabled =
            false;
        }

      }

      /* ---------- LOGIN ---------- */

      else {

        if (!email || !pass) {

          registerMsg.textContent =
            'Ingresá tu email y contraseña.';

          registerMsg.style.color =
            '#D6336C';

          return;
        }

        registerSubmitBtn.disabled =
          true;

        registerMsg.style.color =
          '#8E9A98';

        registerMsg.textContent =
          'Ingresando...';

        try {

          const data =
            await loginUsuario(
              email,
              pass
            );

          const previo =
            getUser();

          saveSession(
            data.token,
            {
              nombre:
                data.nombre,

              email,

              rol:
                data.rol,

              desde:
                (
                  previo &&
                  previo.email === email &&
                  previo.desde
                )
                  ? previo.desde
                  : new Date().toLocaleDateString(
                      'es-AR',
                      {
                        month: 'long',
                        year: 'numeric'
                      }
                    )
            }
          );

          closeRegisterModal();

          renderAuth();

          showToast(
            `¡Hola de nuevo, ${data.nombre.split(' ')[0]}!`
          );

          /*
           * La home pública es la puerta de entrada para todos los roles.
           * Si el usuario es admin, desde ahí accede al panel interno
           * mediante un botón específico en la navegación.
           */

          window.location.href =
            '/';

        } catch (err) {

          registerMsg.style.color =
            '#D6336C';

          registerMsg.textContent =
            'Email o contraseña incorrectos.';

        } finally {

          registerSubmitBtn.disabled =
            false;
        }
      }
    }
  );
  } // Fin if (registerForm)

  /* ---------- render de autenticación ---------- */

  function renderAuth() {
    if (!navAuth) return;

    const user =
      getUser();

    if (
      user &&
      getToken()
    ) {

      const esAdmin =
        user.rol === 'ADMIN';

      navAuth.innerHTML = `

        ${
          esAdmin
            ? `
              <a
                href="/admin"
                class="btn-nav-register"
                style="margin-right: 10px;"
              >
                Panel admin
              </a>
            `
            : ''
        }

        <div class="user-chip">

          <button
            class="user-chip-btn"
            id="userChipBtn"
            aria-haspopup="true"
            aria-expanded="false"
          >

            <span class="user-avatar">
              ${initials(user.nombre)}
            </span>

            <span class="user-hello">
              Hola, ${user.nombre.split(' ')[0]}
            </span>

          </button>

          <div
            class="user-menu"
            id="userMenu"
          >

            <div class="user-menu-role">
              ${
                esAdmin
                  ? '🛠️ Administrador'
                  : '👤 Cliente'
              }
            </div>

            ${
              esAdmin
                ? `
                  <a
                    href="/admin"
                    class="user-menu-item"
                  >
                    🛠️ Panel de administración
                  </a>
                `
                : ''
            }

            ${
              user.rol === 'CLIENTE'
                ? `
                  <a
                    href="/perfil"
                    class="user-menu-item"
                  >
                    👤 Mi perfil
                  </a>
                `
                : ''
            }

            <button
              type="button"
              class="user-menu-item user-menu-item--danger"
              id="logoutBtn"
            >
              Cerrar sesión
            </button>

          </div>

        </div>
      `;

      const chipBtn =
        document.getElementById(
          'userChipBtn'
        );

      const menu =
        document.getElementById(
          'userMenu'
        );

      chipBtn.addEventListener(
        'click',
        (e) => {

          e.stopPropagation();

          const open =
            menu.classList.toggle(
              'is-open'
            );

          chipBtn.setAttribute(
            'aria-expanded',
            String(open)
          );
        }
      );

      document
        .getElementById(
          'logoutBtn'
        )
        .addEventListener(
          'click',
          () => {

            clearSession();

            renderAuth();

            showToast(
              'Cerraste sesión correctamente'
            );
          }
        );

    } else {

      navAuth.innerHTML = `

        <button
          class="btn-nav-register"
          id="registerBtn"
        >
          Iniciar sesión
        </button>

      `;

      if (document.getElementById('registerBtn')) {
        document
          .getElementById('registerBtn')
          .addEventListener('click', () => openAuthModal('login'));
      }
    }
  }

  /* ---------- inicializar autenticación ---------- */

  renderAuth();

  // Exportar al objeto global
  window.mzCart.addToCart = addToCart;
  window.mzCart.removeFromCart = removeFromCart;
  window.mzCart.saveCart = saveCart;
  window.mzCart.renderCart = renderCart;
  window.money = money;
  window.escapeHtml = escapeHtml;
  window.escapeAttr = escapeAttr;
  window.showToast = showToast;

})();