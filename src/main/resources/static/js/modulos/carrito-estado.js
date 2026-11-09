/* =========================================================
   MZ Sublimaciones — Estado global del carrito, checkout y newsletter
   ========================================================= */

(function () {
  'use strict';

  const cartCountEl = document.getElementById('cartCount');
  const cartOverlay = document.getElementById('cartOverlay');
  const cartBtn = document.getElementById('cartBtn');
  const cartClose = document.getElementById('cartClose');
  const cartItemsList = document.getElementById('cartItemsList');
  const cartTotalEl = document.getElementById('cartTotal');
  const cartCheckoutBtn = document.getElementById('cartCheckoutBtn');

  window.mzCart = window.mzCart || {};

  let cartItems = [];
  try {
    const saved = localStorage.getItem('mz_cart');
    if (saved) cartItems = JSON.parse(saved);
  } catch (e) {
    cartItems = [];
  }

  window.mzCart.items = cartItems;

  function saveCart() {
    cartItems = window.mzCart.items || cartItems;
    window.mzCart.items = cartItems;
    localStorage.setItem('mz_cart', JSON.stringify(cartItems));
  }

  function addToCart(item) {
    item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
      (item.unidades && item.unidades[index]) || { archivoClave: null, archivoNombre: null, notas: '' }
    );
    cartItems.push(item);
    window.mzCart.items = cartItems;
    saveCart();
    renderCart();
  }

  function removeFromCart(cartItemId) {
    cartItems = cartItems.filter((i) => i.cartItemId !== cartItemId);
    window.mzCart.items = cartItems;
    saveCart();
    renderCart();
  }

  function getEffectiveUnitPrice(item, allItems) {
    const minMayorista = Number(item.cantidadMinimaMayorista || 10);
    const mayoristaPrice = item.precioMayorista != null && Number(item.precioMayorista) > 0 ? Number(item.precioMayorista) : null;
    if (!mayoristaPrice) return Number(item.precio || 0);

    const itemsList = allItems || cartItems;
    const totalQty = itemsList
      .filter((ci) => String(ci.productId || ci.id) === String(item.productId || item.id))
      .reduce((sum, ci) => sum + Number(ci.cantidad || 0), 0);

    return totalQty >= minMayorista ? mayoristaPrice : Number(item.precio || 0);
  }

  function cartTotal() {
    return cartItems.reduce((acc, i) => acc + Number(i.cantidad) * getEffectiveUnitPrice(i, cartItems), 0);
  }

  function renderCart() {
    cartItems = window.mzCart.items || cartItems;

    const totalCantidad = cartItems.reduce((acc, i) => acc + i.cantidad, 0);

    if (cartCountEl) {
      cartCountEl.textContent = totalCantidad;
    }

    if (cartTotalEl && typeof window.money === 'function') {
      cartTotalEl.textContent = window.money(cartTotal());
    }

    if (typeof window.renderCartPage === 'function' && document.body.classList.contains('page-carrito')) {
      window.renderCartPage(cartItems);
      return;
    }

    if (!cartItemsList) return;

    if (cartItems.length === 0) {
      cartItemsList.innerHTML = '<p class="cart-empty">Todavía no agregaste nada al carrito.</p>';
      return;
    }

    const escapeAttr = window.escapeAttr || String;
    const escapeHtml = window.escapeHtml || String;
    const money = window.money || ((n) => '$' + n);
    const ICONS = window.ICONS || {};

    cartItemsList.innerHTML = cartItems
      .map(
        (i) => {
          const effPrice = getEffectiveUnitPrice(i, cartItems);
          const isMay = i.precioMayorista && effPrice === Number(i.precioMayorista);
          return `
        <div class="cart-item">
          <div class="cart-item-thumb">
            ${i.foto ? `<img src="${escapeAttr(i.foto)}" alt="" style="width:100%;height:100%;object-fit:cover;border-radius:8px;">` : ICONS[i.icon] || ''}
          </div>
          <div class="cart-item-info">
            <h4>${escapeHtml(i.nombre)}</h4>
            <p>${money(effPrice)} c/u ${isMay ? '<span style="font-size:0.75rem; color:#059669; font-weight:700;">(Mayorista)</span>' : ''}</p>
            ${i.notas ? `<p>Nota: ${escapeHtml(i.notas)}</p>` : ''}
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
          <button
            type="button"
            class="cart-item-remove"
            data-cart-id="${i.cartItemId}"
          >
            Quitar
          </button>
        </div>
      `;
        }
      )
      .join('');
  }

  function openCart() {
    if (cartOverlay) {
      cartOverlay.hidden = false;
    } else {
      window.location.href = '/carrito';
    }
  }

  function closeCart() {
    if (cartOverlay) {
      cartOverlay.hidden = true;
    }
  }

  if (cartBtn) {
    cartBtn.addEventListener('click', () => {
      if (cartBtn.tagName !== 'A') {
        openCart();
      }
    });
  }

  if (cartClose) {
    cartClose.addEventListener('click', closeCart);
  }

  if (cartOverlay) {
    cartOverlay.addEventListener('click', (e) => {
      if (e.target === cartOverlay) closeCart();
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !cartOverlay.hidden) closeCart();
    });
  }

  /* ---------- formulario de datos del cliente / checkout ---------- */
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

    const escapeHtml = window.escapeHtml || String;
    const money = window.money || ((n) => '$' + n);

    const contarDisenos = (item) =>
      (item.unidades || []).filter((unit) =>
        Boolean(unit.archivoClave || unit.archivoClaveFrente || unit.archivoClaveEspalda || unit.archivo)
      ).length;

    orderSummary.innerHTML = `
      <p class="order-summary-label">
        Tu pedido (${cartItems.length} ${cartItems.length === 1 ? 'producto' : 'productos'})
      </p>
      <ul class="order-summary-list">
        ${cartItems
          .map((item) => {
            const cantidadDisenos = contarDisenos(item);
            const effPrice = getEffectiveUnitPrice(item, cartItems);
            const isMay = item.precioMayorista && effPrice === Number(item.precioMayorista);
            return `
              <li>
                <div>
                  <strong>${item.cantidad} × ${escapeHtml(item.nombre)}</strong>
                  — ${money(item.cantidad * effPrice)}
                  ${isMay ? '<span style="font-size:0.75rem; color:#059669; font-weight:700; margin-left:6px; background:#ecfdf5; padding:2px 6px; border-radius:4px;">(Precio Mayorista)</span>' : '<span style="font-size:0.75rem; color:#6b7280; margin-left:6px;">(Precio Minorista)</span>'}
                </div>
                ${cantidadDisenos > 0 ? `<small> · ${cantidadDisenos} unidad(es) con diseño</small>` : ''}
              </li>
            `;
          })
          .join('')}
      </ul>
      <p class="order-summary-total">
        Total: ${money(cartTotal())}
      </p>
    `;
  }

  function openOrderForm() {
    if (cartItems.length === 0) {
      if (typeof window.showToast === 'function') window.showToast('Tu carrito está vacío.');
      return;
    }

    renderOrderSummary();
    if (orderForm) orderForm.reset();
    if (orderMsg) orderMsg.textContent = '';
    if (orderDireccionGroup) orderDireccionGroup.hidden = true;

    closeCart();
    if (orderOverlay) orderOverlay.hidden = false;
  }

  function closeOrderForm() {
    if (orderOverlay) orderOverlay.hidden = true;
  }

  if (orderClose) {
    orderClose.addEventListener('click', closeOrderForm);
  }

  if (orderOverlay) {
    orderOverlay.addEventListener('click', (e) => {
      if (e.target === orderOverlay) closeOrderForm();
    });
  }

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && orderOverlay && !orderOverlay.hidden) {
      closeOrderForm();
    }
  });

  if (orderEntrega) {
    orderEntrega.addEventListener('change', () => {
      if (orderDireccionGroup) {
        orderDireccionGroup.hidden = orderEntrega.value !== 'envio';
      }
    });
  }

  if (cartCheckoutBtn) {
    cartCheckoutBtn.addEventListener('click', openOrderForm);
  }

  if (orderForm) {
    orderForm.addEventListener('submit', async (e) => {
      e.preventDefault();

      const nombre = document.getElementById('orderNombre')?.value.trim() || '';
      const telefono = document.getElementById('orderTelefono')?.value.trim() || '';
      const email = document.getElementById('orderEmail')?.value.trim() || '';
      const entrega = orderEntrega?.value || '';
      const direccion = orderDireccion?.value.trim() || '';
      const notas = document.getElementById('orderNotas')?.value.trim() || '';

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

      if (!['envio', 'retiro'].includes(entrega)) {
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = 'Elegí una forma de entrega válida.';
        return;
      }

      if (!cartItems.length) {
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = 'Tu carrito está vacío.';
        return;
      }

      if (
        cartItems.some(
          (item) =>
            !Number.isInteger(Number(item.productId)) ||
            Number(item.productId) <= 0 ||
            !Number.isInteger(Number(item.cantidad)) ||
            Number(item.cantidad) < 1
        )
      ) {
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = 'Hay un producto o una cantidad inválida en el carrito.';
        return;
      }

      orderSubmitBtn.disabled = true;
      orderMsg.style.color = '#8E9A98';
      orderMsg.textContent = 'Registrando tu pedido y preparando el pago...';

      try {
        const items = cartItems.map((item) => {
          const unidadesOriginales = Array.isArray(item.unidades) ? item.unidades : [];
          const unidades = Array.from({ length: Number(item.cantidad) }, (_, index) => {
            const unit = unidadesOriginales[index] || {};
            const disenos = [];
            const esRemera = Boolean(item.remera || String(item.nombre || '').toLowerCase().includes('remera'));

            if (esRemera) {
              if (unit.archivoClaveFrente) {
                disenos.push({
                  archivoClave: unit.archivoClaveFrente,
                  archivoNombre: unit.archivoNombreFrente || '',
                  notas: ''
                });
              }
              if (unit.archivoClaveEspalda) {
                disenos.push({
                  archivoClave: unit.archivoClaveEspalda,
                  archivoNombre: unit.archivoNombreEspalda || '',
                  notas: ''
                });
              }
            } else {
              const clave = unit.archivoClave || unit.archivo?.clave || null;
              const archivoNombre = unit.archivoNombre || unit.archivo?.nombre || '';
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
          });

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
            Accept: 'application/json'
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
          throw new Error('El servidor devolvió una respuesta inválida.');
        }

        if (!response.ok) {
          throw new Error(pedido?.error || pedido?.message || 'No se pudo registrar el pedido.');
        }

        if (typeof pedido?.initPoint !== 'string' || !/^https:\/\/\S+$/i.test(pedido.initPoint)) {
          throw new Error(
            'El pedido pudo haberse registrado, pero no se recibió un enlace de pago válido. Verificá el pedido antes de volver a enviarlo.'
          );
        }

        orderMsg.style.color = '#12A6B0';
        orderMsg.textContent = `Pedido #${pedido.pedidoId} registrado. Redirigiendo a Mercado Pago...`;
        window.location.assign(pedido.initPoint);
      } catch (error) {
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = error.message || 'No se pudo procesar el pedido. Intentá nuevamente.';
        console.error('Error durante el checkout:', error);
      } finally {
        orderSubmitBtn.disabled = false;
      }
    });
  }

  /* ---------- newsletter ---------- */
  const newsletterForm = document.getElementById('newsletterForm');
  const formMsg = document.getElementById('formMsg');

  if (newsletterForm) {
    newsletterForm.addEventListener('submit', (e) => {
      e.preventDefault();
      const email = document.getElementById('newsletterEmail');

      if (!email || !email.checkValidity()) {
        if (formMsg) {
          formMsg.textContent = 'Ingresá un email válido.';
          formMsg.style.color = '#D6336C';
        }
        return;
      }

      if (formMsg) {
        formMsg.textContent = '¡Listo! Te vamos a escribir con las novedades.';
        formMsg.style.color = '#12A6B0';
      }
      newsletterForm.reset();
    });
  }

  window.mzCart.saveCart = saveCart;
  window.mzCart.addToCart = addToCart;
  window.mzCart.removeFromCart = removeFromCart;
  window.mzCart.renderCart = renderCart;

  renderCart();
})();

