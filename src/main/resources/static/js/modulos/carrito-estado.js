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
    if (typeof window.saveCartToStorage === 'function') {
      cartItems = window.saveCartToStorage(cartItems);
    } else {
      localStorage.setItem('mz_cart', JSON.stringify(cartItems));
    }
    window.mzCart.items = cartItems;
  }

  function addToCart(item) {
    item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
      (item.unidades && item.unidades[index]) || { archivoClave: null, archivoNombre: null, notas: '' }
    );
    window.mzCart.ultimaCotizacion = null;
    cartItems.push(item);
    window.mzCart.items = cartItems;
    saveCart();
    renderCart();
  }

  function removeFromCart(cartItemId) {
    window.mzCart.ultimaCotizacion = null;
    cartItems = cartItems.filter((i) => i.cartItemId !== cartItemId);
    window.mzCart.items = cartItems;
    saveCart();
    renderCart();
  }

  function buildCotizacionRequest(items) {
    const valid = (Array.isArray(items) ? items : []).filter(
      (i) => i && Number.isInteger(Number(i.productId)) && Number(i.productId) > 0 && Number(i.cantidad) >= 1
    );
    if (valid.length === 0) return null;

    return {
      items: valid.map((i) => ({
        productoId: Number(i.productId),
        tarifaEstampadoId: i.tarifaEstampadoId != null ? Number(i.tarifaEstampadoId) : null,
        insumoBaseId: i.insumoBaseId != null ? Number(i.insumoBaseId) : null,
        tecnica: i.tecnica && i.tecnica !== 'NONE' ? i.tecnica : null,
        cantidad: Number(i.cantidad),
        talle: i.talle || null,
        color: i.color || null
      }))
    };
  }

  async function cotizarEnServidor(items) {
    if (typeof fetch !== 'function') return null;
    const list = Array.isArray(items) ? items : cartItems;
    if (list.length === 0) {
      window.mzCart.ultimaCotizacion = null;
      return null;
    }

    const req = buildCotizacionRequest(list);
    if (!req) return null;

    // Evitar 400 en carritos puramente legados sin tarifaEstampadoId seleccionada aún
    const tienePersonalizadoSinTarifa = list.some(
      (i) => i.tipo === 'FISICO_PERSONALIZADO' && i.categoriaComercial === 'TEXTIL' && i.tarifaEstampadoId == null
    );
    if (tienePersonalizadoSinTarifa) return null;

    try {
      const res = await fetch('/api/publico/carrito/cotizar', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify(req)
      });
      if (!res.ok) return null;
      const quote = await res.json();
      window.mzCart.ultimaCotizacion = quote;
      if (cartTotalEl && quote && quote.total != null && typeof window.money === 'function') {
        cartTotalEl.textContent = window.money(quote.total);
      }
      return quote;
    } catch (ignored) {
      return null;
    }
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
    const serverQuote = window.mzCart && window.mzCart.ultimaCotizacion;
    if (serverQuote && Array.isArray(serverQuote.items) && serverQuote.items.length === cartItems.length && serverQuote.total != null) {
      return Number(serverQuote.total);
    }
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

  function updateCheckoutPaymentUi() {
    const metodoPago = document.querySelector('input[name="orderMetodoPago"]:checked')?.value || 'mercadopago';
    const tipoCobro = document.querySelector('input[name="orderTipoCobro"]:checked')?.value || 'senia';
    const total = cartTotal();
    const serverQuote = window.mzCart && window.mzCart.ultimaCotizacion;
    const senia = serverQuote && serverQuote.montoSena50 != null
      ? Number(serverQuote.montoSena50)
      : Math.round(total * 50) / 100;
    const money = window.money || ((n) => '$' + n);

    const mpOpcionesGroup = document.getElementById('mpOpcionesGroup');
    const transferenciaInfoGroup = document.getElementById('transferenciaInfoGroup');
    const mpMontoSenia = document.getElementById('mpMontoSenia');
    const mpMontoTotal = document.getElementById('mpMontoTotal');

    if (mpMontoSenia) mpMontoSenia.textContent = money(senia);
    if (mpMontoTotal) mpMontoTotal.textContent = money(total);

    if (mpOpcionesGroup) mpOpcionesGroup.hidden = (metodoPago !== 'mercadopago');
    if (transferenciaInfoGroup) transferenciaInfoGroup.hidden = (metodoPago !== 'transferencia');

    document.querySelectorAll('.payment-option').forEach((el) => {
      const input = el.querySelector('input[name="orderMetodoPago"]');
      if (input) el.classList.toggle('active', input.value === metodoPago);
    });

    document.querySelectorAll('.payment-suboption').forEach((el) => {
      const input = el.querySelector('input[name="orderTipoCobro"]');
      if (input) el.classList.toggle('active', input.value === tipoCobro);
    });

    if (orderSubmitBtn) {
      if (metodoPago === 'transferencia') {
        orderSubmitBtn.textContent = 'Confirmar pedido por Transferencia';
      } else {
        if (tipoCobro === 'senia') {
          orderSubmitBtn.textContent = `Pagar 50% de Seña (${money(senia)})`;
        } else {
          orderSubmitBtn.textContent = `Pagar 100% Total (${money(total)})`;
        }
      }
    }
  }

  function openOrderForm() {
    if (cartItems.length === 0) {
      if (typeof window.showToast === 'function') window.showToast('Tu carrito está vacío.');
      return;
    }

    renderOrderSummary();
    if (orderForm) orderForm.reset();
    if (orderMsg) {
      orderMsg.textContent = '';
      orderMsg.innerHTML = '';
    }
    if (orderSubmitBtn) {
      orderSubmitBtn.hidden = false;
      orderSubmitBtn.disabled = false;
    }
    if (orderDireccionGroup) orderDireccionGroup.hidden = true;
    const soloDigital = cartItems.length > 0 && cartItems.every((i) => i.tipo === 'DIGITAL_PACK');
    if (orderEntrega) {
      orderEntrega.value = soloDigital && orderEntrega.querySelector('option[value="digital"]') ? 'digital' : 'retiro';
    }

    // [WEB-02] Autocompletar datos del cliente desde la sesión activa
    const user = typeof window.getUser === 'function' ? window.getUser() : null;
    if (user) {
      const nombreInput = document.getElementById('orderNombre');
      const telefonoInput = document.getElementById('orderTelefono');
      const emailInput = document.getElementById('orderEmail');
      if (nombreInput) {
        const nombreCompleto = [user.nombre, user.apellido].filter(Boolean).join(' ').trim();
        nombreInput.value = nombreCompleto || user.nombre || '';
      }
      if (telefonoInput && user.telefono) {
        telefonoInput.value = user.telefono;
      }
      if (emailInput && user.email) {
        emailInput.value = user.email;
      }
    }

    updateCheckoutPaymentUi();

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

  document.querySelectorAll('input[name="orderMetodoPago"]').forEach((r) => {
    r.addEventListener('change', updateCheckoutPaymentUi);
  });

  document.querySelectorAll('input[name="orderTipoCobro"]').forEach((r) => {
    r.addEventListener('change', updateCheckoutPaymentUi);
  });

  if (cartCheckoutBtn) {
    cartCheckoutBtn.addEventListener('click', openOrderForm);
  }

  function extraerArchivosV3Item(unidades) {
    const lista = Array.isArray(unidades) ? unidades : [];
    const vistos = new Set();
    const archivos = [];

    const agregarArchivo = (cara, storageKey, nombreOriginal) => {
      if (typeof storageKey !== 'string' || !storageKey.startsWith('private/disenos-clientes/')) {
        return;
      }
      if (vistos.has(storageKey)) {
        return;
      }
      vistos.add(storageKey);
      archivos.push({
        cara,
        storageKey,
        nombreOriginal: nombreOriginal || storageKey.split('/').pop() || 'diseno',
        contentType: null,
        tamanoBytes: null
      });
    };

    lista.forEach((unit) => {
      if (!unit || typeof unit !== 'object') return;
      if (unit.archivoClaveFrente) {
        agregarArchivo('FRENTE', unit.archivoClaveFrente, unit.archivoNombreFrente);
      }
      if (unit.archivoClaveEspalda) {
        agregarArchivo('ESPALDA', unit.archivoClaveEspalda, unit.archivoNombreEspalda);
      }
      const claveSimple = unit.archivoClave || (unit.archivo && unit.archivo.clave) || null;
      if (claveSimple) {
        agregarArchivo(unit.cara || 'UNICA', claveSimple, unit.archivoNombre || (unit.archivo && unit.archivo.nombre));
      }
    });

    return archivos;
  }

  function buildCheckoutProPayload(entrega, direccion, notas, tipoCobro) {
    const formaEntrega = entrega === 'envio' ? 'ENVIO' : entrega === 'digital' ? 'DIGITAL' : 'RETIRO';
    const tipoPago = tipoCobro === 'total' ? 'TOTAL_100' : 'SENA_50';

    return {
      tipoPago,
      formaEntrega,
      direccionEntrega: entrega === 'envio' ? direccion : null,
      notas: notas || null,
      items: cartItems.map((item) => {
        const unidades = Array.isArray(item.unidades) ? item.unidades : [];
        const notasUnit = unidades.map((u) => (u && u.notas ? u.notas.trim() : '')).filter(Boolean).join(' | ');
        return {
          productoId: Number(item.productId),
          tarifaEstampadoId: item.tarifaEstampadoId != null ? Number(item.tarifaEstampadoId) : null,
          insumoBaseId: item.insumoBaseId != null ? Number(item.insumoBaseId) : null,
          tecnica: item.tecnica && item.tecnica !== 'NONE' ? item.tecnica : null,
          cantidad: Number(item.cantidad),
          talle: item.talle || null,
          color: item.color || null,
          notasDiseno: item.notas || notasUnit || null,
          archivos: extraerArchivosV3Item(unidades)
        };
      })
    };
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
      const metodoPago = document.querySelector('input[name="orderMetodoPago"]:checked')?.value || 'mercadopago';
      const tipoCobro = document.querySelector('input[name="orderTipoCobro"]:checked')?.value || 'senia';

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

      if (!['envio', 'retiro', 'digital'].includes(entrega)) {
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
      orderMsg.textContent = metodoPago === 'transferencia'
        ? 'Registrando tu pedido...'
        : 'Registrando tu pedido y preparando Checkout Pro...';

      try {
        if (metodoPago === 'mercadopago') {
          const checkoutPayload = buildCheckoutProPayload(entrega, direccion, notas, tipoCobro);
          const token = typeof window.getToken === 'function' ? window.getToken() : null;
          const headers = {
            'Content-Type': 'application/json',
            Accept: 'application/json'
          };
          if (token) {
            headers.Authorization = `Bearer ${token}`;
          }

          const mpRes = await fetch('/api/publico/checkout/mercadopago', {
            method: 'POST',
            headers,
            body: JSON.stringify(checkoutPayload)
          });

          const mpData = await mpRes.json().catch(() => ({}));
          if (mpRes.status === 401) {
            throw new Error('Iniciá sesión con tu cuenta antes de finalizar el pago con Mercado Pago.');
          }
          if (!mpRes.ok) {
            throw new Error(mpData?.error || mpData?.message || 'No se pudo iniciar Checkout Pro de Mercado Pago.');
          }
          if (typeof mpData?.initPoint !== 'string' || !/^https?:\/\/\S+$/i.test(mpData.initPoint)) {
            throw new Error('No se recibió un enlace válido de Mercado Pago Checkout Pro.');
          }

          orderMsg.style.color = '#12A6B0';
          orderMsg.textContent = `Pedido ${mpData.codigo || '#' + mpData.pedidoId} registrado. Redirigiendo a Mercado Pago...`;
          window.location.assign(mpData.initPoint);
          return;
        }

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
            metodoPago,
            tipoCobro,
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

        if (metodoPago === 'transferencia') {
          // [WEB-04] Transferencia bancaria exitosa
          cartItems = [];
          window.mzCart.items = cartItems;
          saveCart();
          renderCart();

          const escapeHtml = window.escapeHtml || String;
          const waMsg = encodeURIComponent(
            `¡Hola MZ Sublimaciones! Acabo de registrar el pedido #${pedido.pedidoId} por transferencia bancaria y te envío el comprobante de pago.`
          );
          const waLink = `https://wa.me/5493624941616?text=${waMsg}`;

          orderMsg.style.color = '#059669';
          orderMsg.innerHTML = `
            <div style="background:#ecfdf5; border:1px solid #10b981; border-radius:8px; padding:14px; margin-top:8px; text-align:left;">
              <p style="margin:0 0 6px; font-weight:700; color:#065f46; font-size:1rem;">🎉 ¡Pedido #${pedido.pedidoId} registrado con éxito!</p>
              <p style="margin:0 0 8px; font-size:0.875rem; color:#047857;">Tu pedido quedó en estado <strong>Pendiente de pago</strong>. Realizá la transferencia y envianos tu comprobante para iniciar la producción.</p>
              <div style="font-size:0.82rem; background:#fff; padding:10px; border-radius:6px; border:1px dashed #6ee7b7; margin-bottom:12px; color:#1e293b; line-height:1.4;">
                <strong>Datos de transferencia:</strong><br>
                ${escapeHtml(pedido.instruccionesTransferencia || 'CBU: 0000003100010002000300 | Alias: MZ.SUBLIMACIONES.MP | Titular: Alexis Marangoni')}
              </div>
              <a href="${waLink}" target="_blank" rel="noopener noreferrer" class="btn btn-primary" style="display:block; text-decoration:none; text-align:center; padding:10px 16px; border-radius:6px; font-weight:600; background:#25D366; color:#fff;">
                💬 Enviar comprobante por WhatsApp
              </a>
            </div>
          `;
          if (orderSubmitBtn) orderSubmitBtn.hidden = true;
          return;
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
  window.mzCart.buildCotizacionRequest = buildCotizacionRequest;
  window.mzCart.cotizarEnServidor = cotizarEnServidor;

  renderCart();
})();

