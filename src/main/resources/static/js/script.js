/* =========================================================
   MZ Sublimaciones — script
   ========================================================= */

(function () {
  'use strict';

  /* ---------- datos de productos (desde el backend) ---------- */

  const CATEGORY_LABELS = {
    tazas: 'Tazas',
    textil: 'Textil',
    hogar: 'Hogar',
    accesorios: 'Accesorios',
    insumos: 'Insumos',
    prensas: 'Prensas'
  };

  const CATEGORY_COLORS = {
    tazas: '#12A6B0',
    textil: '#D6336C',
    hogar: '#F2A93B',
    accesorios: '#12A6B0',
    insumos: '#D6336C',
    prensas: '#F2A93B'
  };

  const ICONS = {
    mug: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><path d="M10 10h22v18a11 11 0 0 1-22 0z"/><path d="M32 16h4a6 6 0 0 1 0 12h-4"/></svg>',
    shirt: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5" stroke-linejoin="round"><path d="M16 8 8 14v8h5v18h22V22h5v-8l-8-6-8 5z"/></svg>',
    plate: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><circle cx="24" cy="24" r="15"/><circle cx="24" cy="24" r="6"/></svg>',
    keychain: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><circle cx="16" cy="14" r="6"/><path d="M20 18l14 14M28 26l6-6M32 30l6-6" stroke-linecap="round"/></svg>',
    paper: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><rect x="10" y="8" width="20" height="32" rx="2"/><path d="M30 14h8v22a4 4 0 0 1-8 0z"/></svg>',
    press: '<svg viewBox="0 0 48 48" fill="none" stroke="#F4EEE1" stroke-width="2.5"><rect x="8" y="10" width="32" height="8" rx="1.5"/><path d="M24 22v10M18 32h12" stroke-linecap="round"/><rect x="10" y="34" width="28" height="6" rx="1.5"/></svg>'
  };

  const DESIGN_EXAMPLES = [
    {
      id: 'd1',
      label: 'Clásico',
      swatch: '#12A6B0',
      emoji: '🎨'
    },
    {
      id: 'd2',
      label: 'Foto/mascota',
      swatch: '#D6336C',
      emoji: '🐾'
    },
    {
      id: 'd3',
      label: 'Logo empresa',
      swatch: '#F2A93B',
      emoji: '🏷️'
    },
    {
      id: 'd4',
      label: 'Frase/nombre',
      swatch: '#8E9A98',
      emoji: '✍️'
    }
  ];

  /* ---------- constante de contacto ---------- */

  const WHATSAPP_NUMBER = '5493624941616';

  /* ---------- helpers de render ---------- */

  function escapeAttr(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/"/g, '&quot;')
      .replace(/</g, '&lt;');
  }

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

  function normalizeCategory(cat) {
    const value = String(cat || '').trim().toLowerCase();
    const map = {
      tazas: 'tazas',
      taza: 'tazas',
      textil: 'textil',
      remera: 'textil',
      remeras: 'textil',
      hogar: 'hogar',
      platos: 'hogar',
      plato: 'hogar',
      accesorios: 'accesorios',
      llavero: 'accesorios',
      llaveros: 'accesorios',
      insumos: 'insumos',
      papel: 'insumos',
      tinta: 'insumos',
      prensas: 'prensas',
      prensa: 'prensas'
    };

    return map[value] || 'insumos';
  }

  function toProductCardModel(product) {
    const category = normalizeCategory(product.categoria);
    const iconKey = {
      tazas: 'mug',
      textil: 'shirt',
      hogar: 'plate',
      accesorios: 'keychain',
      insumos: 'paper',
      prensas: 'press'
    }[category] || 'paper';

    return {
      id: Number(product.id),
      name: product.nombre || 'Producto sin nombre',
      cat: category,
      icon: iconKey,
      price: Number(product.precio || 0),
      desc: product.descripcion || 'Producto disponible para pedir.',
      photo: product.foto || null
    };
  }

  async function loadCatalogProducts() {
    try {
      const response = await fetch('/api/publico/productos');
      if (!response.ok) {
        throw new Error('No se pudo cargar el catálogo');
      }

      const data = await response.json();
      catalogProducts = Array.isArray(data) ? data.map(toProductCardModel) : [];
      setActiveFilter('todos');
    } catch (error) {
      catalogProducts = [];
      grid.innerHTML = '<p class="empty-state">Todavía no hay productos publicados para la venta.</p>';
    }
  }

  function renderProducts(filter) {
    const list = filter === 'todos'
      ? catalogProducts
      : catalogProducts.filter((p) => p.cat === filter);

    if (list.length === 0) {
      grid.innerHTML =
        '<p class="empty-state">Todavía no hay productos cargados en esta categoría.</p>';
      return;
    }

    grid.innerHTML = list.map((p) => `
      <article class="product-card">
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

          <button
            class="add-btn"
            data-id="${p.id}"
          >
            Ver detalle
          </button>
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

  filterBar.addEventListener('click', (e) => {
    const chip = e.target.closest('.chip');

    if (!chip) return;

    setActiveFilter(chip.dataset.filter);
  });

  if (catStrip) {
    catStrip.addEventListener('click', (e) => {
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

  /* ---------- modal de detalle de producto ---------- */

  const productOverlay = document.getElementById('productOverlay');
  const productClose = document.getElementById('productClose');
  const productDetailVisual = document.getElementById('productDetailVisual');
  const productDetailCat = document.getElementById('productDetailCat');
  const productTitleEl = document.getElementById('productTitle');
  const productDetailDesc = document.getElementById('productDetailDesc');
  const productDetailPrice = document.getElementById('productDetailPrice');
  const designGallery = document.getElementById('designGallery');
  const productForm = document.getElementById('productForm');
  const productFormMsg = document.getElementById('productFormMsg');
  const designUpload = document.getElementById('designUpload');
  const designPreview = document.getElementById('designPreview');
  const designPreviewImg = document.getElementById('designPreviewImg');
  const designPreviewFileName = document.getElementById('designPreviewFileName');
  const designPreviewRemove = document.getElementById('designPreviewRemove');
  const productQty = document.getElementById('productQty');
  const productNotas = document.getElementById('productNotas');

  let currentProduct = null;
  let selectedDesignId = null;
  let uploadedDesignDataUrl = null;
  let uploadedDesignFile = null; // { name, isZip }

  function renderDesignGallery() {
    designGallery.innerHTML = DESIGN_EXAMPLES.map((d) => `
      <button
        type="button"
        class="design-swatch"
        data-design="${d.id}"
        style="background:${d.swatch}"
        title="${d.label}"
      >
        ${d.emoji}
      </button>
    `).join('');
  }

  function resetDesignUpload() {
    uploadedDesignDataUrl = null;
    uploadedDesignFile = null;
    designUpload.value = '';
    designPreview.hidden = true;
    designPreview.classList.remove('is-file');
    designPreviewImg.src = '';
    designPreviewFileName.textContent = '';
  }

  function openProductDetail(id) {
    const product = catalogProducts.find((p) => p.id === id);

    if (!product) return;

    currentProduct = product;
    selectedDesignId = null;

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

    renderDesignGallery();

    productForm.reset();

    productQty.value = 1;

    productFormMsg.textContent = '';

    resetDesignUpload();

    productOverlay.hidden = false;
  }

  function closeProductDetail() {
    productOverlay.hidden = true;
    currentProduct = null;
  }

  productClose.addEventListener(
    'click',
    closeProductDetail
  );

  productOverlay.addEventListener('click', (e) => {
    if (e.target === productOverlay) {
      closeProductDetail();
    }
  });

  document.addEventListener('keydown', (e) => {
    if (
      e.key === 'Escape' &&
      !productOverlay.hidden
    ) {
      closeProductDetail();
    }
  });

  grid.addEventListener('click', (e) => {
    const btn = e.target.closest('.add-btn');

    if (!btn) return;

    openProductDetail(
      Number(btn.dataset.id)
    );
  });

  designGallery.addEventListener('click', (e) => {
    const swatch =
      e.target.closest('.design-swatch');

    if (!swatch) return;

    selectedDesignId =
      swatch.dataset.design;

    designGallery
      .querySelectorAll('.design-swatch')
      .forEach((s) => {
        s.classList.toggle(
          'is-selected',
          s === swatch
        );
      });

    // si había un archivo propio cargado, al elegir un diseño de ejemplo lo descartamos
    resetDesignUpload();
  });

  designUpload.addEventListener('change', () => {
    const file = designUpload.files[0];

    if (!file) return;

    const isZip =
      /\.zip$/i.test(file.name) ||
      file.type === 'application/zip' ||
      file.type === 'application/x-zip-compressed' ||
      file.type === 'application/octet-stream' && /\.zip$/i.test(file.name);

    selectedDesignId = null;

    designGallery
      .querySelectorAll('.design-swatch')
      .forEach((s) => {
        s.classList.remove('is-selected');
      });

    if (isZip) {
      // varios diseños comprimidos: no hay preview visual, mostramos el nombre del archivo
      uploadedDesignDataUrl = null;
      uploadedDesignFile = { name: file.name, isZip: true };

      designPreviewImg.src = '';
      designPreviewFileName.textContent = `🗜️ ${file.name}`;
      designPreview.classList.add('is-file');
      designPreview.hidden = false;

      return;
    }

    const reader = new FileReader();

    reader.onload = () => {
      uploadedDesignDataUrl =
        reader.result;

      uploadedDesignFile = { name: file.name, isZip: false };

      designPreviewImg.src =
        uploadedDesignDataUrl;

      designPreview.classList.remove('is-file');
      designPreview.hidden = false;
    };

    reader.readAsDataURL(file);
  });

  designPreviewRemove.addEventListener(
    'click',
    () => {
      resetDesignUpload();
    }
  );

  productForm.addEventListener(
    'submit',
    (e) => {
      e.preventDefault();

      if (!currentProduct) return;

      const qty = Math.max(
        1,
        Number(productQty.value) || 1
      );

      const notas =
        productNotas.value.trim();

      const diseñoElegido =
        DESIGN_EXAMPLES.find(
          (d) => d.id === selectedDesignId
        );

      let diseñoLabel = '';

      if (diseñoElegido) {
        diseñoLabel = diseñoElegido.label;
      } else if (uploadedDesignFile) {
        diseñoLabel = uploadedDesignFile.isZip
          ? `Archivo subido: ${uploadedDesignFile.name}`
          : 'Diseño propio (imagen)';
      }

      addToCart({
        cartItemId:
          `${currentProduct.id}-${Date.now()}`,

        productId:
          currentProduct.id,

        nombre:
          currentProduct.name,

        precio:
          currentProduct.price,

        icon:
          currentProduct.icon,

        cantidad:
          qty,

        notas,

        diseñoLabel,

        diseñoImg:
          (uploadedDesignFile && !uploadedDesignFile.isZip)
            ? uploadedDesignDataUrl
            : null
      });

      closeProductDetail();

      openCart();

      showToast(
        `${currentProduct.name} agregada al carrito`
      );
    }
  );

  /* ---------- carrito ---------- */

  const cartCountEl =
    document.getElementById('cartCount');

  const cartOverlay =
    document.getElementById('cartOverlay');

  const cartBtn =
    document.getElementById('cartBtn');

  const cartClose =
    document.getElementById('cartClose');

  const cartItemsList =
    document.getElementById('cartItemsList');

  const cartTotalEl =
    document.getElementById('cartTotal');

  const cartCheckoutBtn =
    document.getElementById('cartCheckoutBtn');

  let cartItems = [];

  function addToCart(item) {
    cartItems.push(item);
    renderCart();
  }

  function removeFromCart(cartItemId) {
    cartItems =
      cartItems.filter(
        (i) => i.cartItemId !== cartItemId
      );

    renderCart();
  }

  function cartTotal() {
    return cartItems.reduce(
      (acc, i) => acc + i.cantidad * i.precio,
      0
    );
  }

  function renderCart() {
    const totalCantidad =
      cartItems.reduce(
        (acc, i) => acc + i.cantidad,
        0
      );

    cartCountEl.textContent =
      totalCantidad;

    cartTotalEl.textContent =
      money(cartTotal());

    if (cartItems.length === 0) {
      cartItemsList.innerHTML =
        '<p class="cart-empty">Todavía no agregaste nada al carrito.</p>';

      return;
    }

    cartItemsList.innerHTML =
      cartItems.map((i) => `
        <div class="cart-item">

          ${
            i.diseñoImg
              ? `
                <img
                  class="cart-item-thumb"
                  src="${i.diseñoImg}"
                  alt="Diseño de ${i.nombre}"
                >
              `
              : `
                <div class="cart-item-thumb">
                  ${ICONS[i.icon] || ''}
                </div>
              `
          }

          <div class="cart-item-info">

            <h4>${i.nombre}</h4>

            <p>
              Cantidad: ${i.cantidad}
              · ${money(i.precio)} c/u
            </p>

            ${
              i.diseñoLabel
                ? `<p>Diseño: ${i.diseñoLabel}</p>`
                : ''
            }

            ${
              i.notas
                ? `<p>Nota: ${i.notas}</p>`
                : ''
            }

          </div>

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
    cartOverlay.hidden = false;
  }

  function closeCart() {
    cartOverlay.hidden = true;
  }

  cartBtn.addEventListener(
    'click',
    openCart
  );

  cartClose.addEventListener(
    'click',
    closeCart
  );

  cartOverlay.addEventListener(
    'click',
    (e) => {
      if (e.target === cartOverlay) {
        closeCart();
      }
    }
  );

  document.addEventListener(
    'keydown',
    (e) => {
      if (
        e.key === 'Escape' &&
        !cartOverlay.hidden
      ) {
        closeCart();
      }
    }
  );

  cartItemsList.addEventListener(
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
    orderSummary.innerHTML = `
      <p class="order-summary-label">Tu pedido (${cartItems.length} ${cartItems.length === 1 ? 'producto' : 'productos'})</p>
      <ul class="order-summary-list">
        ${cartItems.map((i) => `
          <li>
            ${i.cantidad} × ${i.nombre} — ${money(i.cantidad * i.precio)}
            ${i.diseñoLabel ? `<span>Diseño: ${i.diseñoLabel}</span>` : ''}
          </li>
        `).join('')}
      </ul>
      <p class="order-summary-total">Total: ${money(cartTotal())}</p>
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

  orderClose.addEventListener('click', closeOrderForm);

  orderOverlay.addEventListener('click', (e) => {
    if (e.target === orderOverlay) {
      closeOrderForm();
    }
  });

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && !orderOverlay.hidden) {
      closeOrderForm();
    }
  });

  orderEntrega.addEventListener('change', () => {
    orderDireccionGroup.hidden = orderEntrega.value !== 'envio';
  });

  cartCheckoutBtn.addEventListener(
    'click',
    openOrderForm
  );

  orderForm.addEventListener('submit', (e) => {
    e.preventDefault();

    const nombre = document.getElementById('orderNombre').value.trim();
    const telefono = document.getElementById('orderTelefono').value.trim();
    const email = document.getElementById('orderEmail').value.trim();
    const entrega = orderEntrega.value;
    const direccion = orderDireccion.value.trim();
    const notas = document.getElementById('orderNotas').value.trim();

    if (!nombre || !telefono) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent = 'Completá al menos tu nombre y teléfono.';
      return;
    }

    if (entrega === 'envio' && !direccion) {
      orderMsg.style.color = '#D6336C';
      orderMsg.textContent = 'Ingresá la dirección de envío.';
      return;
    }

    orderSubmitBtn.disabled = true;

    const lineas = cartItems.map((i) => {
      let linea = `• ${i.cantidad} x ${i.nombre} — ${money(i.cantidad * i.precio)}`;

      if (i.diseñoLabel) linea += ` (Diseño: ${i.diseñoLabel})`;
      if (i.notas) linea += ` [Nota: ${i.notas}]`;

      return linea;
    }).join('\n');

    const mensaje =
      `Hola! Quiero hacer este pedido:\n\n` +
      lineas +
      `\n\nTotal estimado: ${money(cartTotal())}\n\n` +
      `Mis datos:\n` +
      `Nombre: ${nombre}\n` +
      `Teléfono: ${telefono}\n` +
      (email ? `Email: ${email}\n` : '') +
      `Entrega: ${entrega === 'envio' ? 'Envío a domicilio' : 'Retiro en Resistencia'}\n` +
      (entrega === 'envio' ? `Dirección: ${direccion}\n` : '') +
      (notas ? `Notas: ${notas}\n` : '') +
      (
        cartItems.some((i) => i.diseñoLabel && /^Archivo subido/.test(i.diseñoLabel))
          ? `\n(Voy a mandar el/los archivo/s de diseño acá mismo por WhatsApp)`
          : ''
      );

    const whatsappUrl =
      `https://wa.me/${WHATSAPP_NUMBER}?text=${encodeURIComponent(mensaje)}`;

    // TODO backend: acá se puede reemplazar/sumar un POST real a algo como
    // /api/pedidos con { cliente: { nombre, telefono, email, entrega, direccion },
    // items: cartItems, notas, total: cartTotal() } para guardar el pedido en el sistema.

    window.open(whatsappUrl, '_blank', 'noopener');

    orderMsg.style.color = '#12A6B0';
    orderMsg.textContent = '¡Pedido armado! Te llevamos a WhatsApp para confirmarlo.';

    cartItems = [];
    renderCart();

    orderSubmitBtn.disabled = false;

    setTimeout(closeOrderForm, 900);
  });

  renderCart();

  /* ---------- menú móvil ---------- */

  const navToggle =
    document.getElementById('navToggle');

  const mainNav =
    document.getElementById('mainNav');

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

  /* ---------- newsletter ---------- */

  const newsletterForm =
    document.getElementById(
      'newsletterForm'
    );

  const formMsg =
    document.getElementById(
      'formMsg'
    );

  newsletterForm.addEventListener(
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

  /* ---------- año en el footer ---------- */

  document.getElementById(
    'year'
  ).textContent =
    new Date().getFullYear();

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

  registerClose.addEventListener(
    'click',
    closeRegisterModal
  );

  overlay.addEventListener(
    'click',
    (e) => {

      if (e.target === overlay) {
        closeRegisterModal();
      }

    }
  );

  document.addEventListener(
    'keydown',
    (e) => {

      if (
        e.key === 'Escape' &&
        !overlay.hidden
      ) {
        closeRegisterModal();
      }

    }
  );

  /* ---------- cambiar entre login y registro ---------- */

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

  /* ---------- formulario de autenticación ---------- */

  registerForm.addEventListener(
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

  /* ---------- render de autenticación ---------- */

  function renderAuth() {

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

            <a
              href="/perfil"
              class="user-menu-item"
            >
              👤 Mi perfil
            </a>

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
          Registrarse
        </button>

      `;

      document
        .getElementById(
          'registerBtn'
        )
        .addEventListener(
          'click',
          () => openAuthModal('login')
        );
    }
  }

  /* ---------- inicializar autenticación ---------- */

  renderAuth();

})();