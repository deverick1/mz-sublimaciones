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

  function clonarUnidadesFallbackSinPreviews(item) {
    const cantidad = Math.max(1, parseInt(item.cantidad, 10) || 1);
    const base = (item.unidades && item.unidades[0]) || { archivoClave: null, archivoNombre: null, notas: '' };
    return Array.from({ length: cantidad }, (_, index) => {
      if (index === 0) return Object.assign({}, base);
      const clone = Object.assign({}, base);
      delete clone.preview;
      delete clone.previewFrente;
      delete clone.previewEspalda;
      return clone;
    });
  }

  function syncSharedDesignUnits(item) {
    if (window.EditorFlujo && typeof window.EditorFlujo.sincronizarUnidadesConDisenoCompartido === 'function') {
      return window.EditorFlujo.sincronizarUnidadesConDisenoCompartido(item);
    }
    item.unidades = clonarUnidadesFallbackSinPreviews(item);
    return item.unidades;
  }

  function addToCart(item) {
    syncSharedDesignUnits(item);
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
        tecnica: i.tecnica || null,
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
      (i) => i.tipo === 'FISICO_PERSONALIZADO'
        && (i.categoriaComercial === 'TEXTIL' || i.categoriaComercial === 'TAZA')
        && !i.sinEstampa
        && i.tarifaEstampadoId == null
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
    if (!item || typeof item !== 'object') return 0;
    const unitTotalLista = Number(
      item.precioListaUnitario != null ? item.precioListaUnitario : (item.precio || 0)
    );
    if (item.tipo === 'DIGITAL_PACK') {
      return unitTotalLista;
    }

    const precioBase = Number(item.precioBase != null ? item.precioBase : unitTotalLista);
    const adicionalEstampa = Math.max(0, unitTotalLista - precioBase);
    const mayoristaPrice =
      item.precioMayorista != null && Number(item.precioMayorista) > 0
        ? Number(item.precioMayorista)
        : null;
    const minMayorista =
      item.cantidadMinimaMayorista != null && Number(item.cantidadMinimaMayorista) >= 1
        ? Number(item.cantidadMinimaMayorista)
        : null;

    if (!mayoristaPrice || !minMayorista || !(mayoristaPrice < precioBase)) {
      return unitTotalLista;
    }

    const itemsList = allItems || cartItems;
    const targetId = String(item.productId || item.id);
    const totalQty = itemsList
      .filter((ci) => ci && String(ci.productId || ci.id) === targetId)
      .reduce((sum, ci) => sum + Number(ci.cantidad || 0), 0);

    return totalQty >= minMayorista ? (mayoristaPrice + adicionalEstampa) : unitTotalLista;
  }

  function cartTotal() {
    const serverQuote = window.mzCart && window.mzCart.ultimaCotizacion;
    if (serverQuote && Array.isArray(serverQuote.items) && serverQuote.items.length === cartItems.length && serverQuote.total != null) {
      return Number(serverQuote.total);
    }
    return cartItems.reduce((acc, i) => acc + Number(i.cantidad) * getEffectiveUnitPrice(i, cartItems), 0);
  }

  function formatCartAriaLabel(totalCantidad) {
    const count = Math.max(0, Number(totalCantidad) || 0);
    return count === 1 ? 'Carrito, 1 artículo' : `Carrito, ${count} artículos`;
  }

  function renderCart() {
    cartItems = window.mzCart.items || cartItems;

    const totalCantidad = cartItems.reduce((acc, i) => acc + i.cantidad, 0);

    if (cartCountEl) {
      cartCountEl.textContent = totalCantidad;
    }

    if (cartBtn) {
      cartBtn.setAttribute('aria-label', formatCartAriaLabel(totalCantidad));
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
          const listPrice = Number(i.precioListaUnitario != null ? i.precioListaUnitario : (i.precio || 0));
          const effPrice = getEffectiveUnitPrice(i, cartItems);
          const isMay = effPrice < listPrice;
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
  const orderEntregaGroup = document.getElementById('orderEntregaGroup');
  const orderEntrega = document.getElementById('orderEntrega');
  const orderDigitalNotice = document.getElementById('orderDigitalNotice');
  const orderDigitalNoticeText = document.getElementById('orderDigitalNoticeText');
  const orderDireccionGroup = document.getElementById('orderDireccionGroup');
  const orderDireccion = document.getElementById('orderDireccion');
  const orderSubmitBtn = document.getElementById('orderSubmitBtn');
  const btnCopiarAlias = document.getElementById('btnCopiarAlias');
  const mpLoginNotice = document.getElementById('mpLoginNotice');
  const bankDetailsTitle = document.getElementById('bankDetailsTitle');

  function isSoloDigitalCart(items) {
    const list = Array.isArray(items) ? items : cartItems;
    return list.length > 0 && list.every((i) => i && i.tipo === 'DIGITAL_PACK');
  }

  function hasDigitalCartItem(items) {
    const list = Array.isArray(items) ? items : cartItems;
    return list.some((i) => i && i.tipo === 'DIGITAL_PACK');
  }

  let configuracionPagoPublica = {
    titular: 'MZ Sublimaciones (Alexis Marangoni)',
    alias: 'MZ.SUBLIMACIONES.MP',
    cbu: '0000003100010002000300',
    banco: 'Mercado Pago / Banco del Chaco',
    whatsappComprobante: '5493624941616',
    instruccionesExtra: 'Al confirmar te damos el enlace directo para enviar el comprobante por WhatsApp.'
  };

  function aplicarConfiguracionPagoEnModal(cfg) {
    if (!cfg || typeof cfg !== 'object') return;
    configuracionPagoPublica = Object.assign({}, configuracionPagoPublica, cfg);
    const setTxt = (id, val) => {
      const el = document.getElementById(id);
      if (el && val) el.textContent = val;
    };
    setTxt('bankAliasValue', configuracionPagoPublica.alias);
    setTxt('bankCbuValue', configuracionPagoPublica.cbu);
    setTxt('bankTitularValue', configuracionPagoPublica.titular);
    setTxt('bankBancoValue', configuracionPagoPublica.banco);
    setTxt('bankInstructionsValue', configuracionPagoPublica.instruccionesExtra);
  }

  async function cargarConfiguracionPagoPublica() {
    if (typeof fetch !== 'function') return configuracionPagoPublica;
    try {
      const res = await fetch('/api/publico/configuracion-pago', { headers: { Accept: 'application/json' } });
      if (!res.ok) return configuracionPagoPublica;
      const data = await res.json();
      aplicarConfiguracionPagoEnModal(data);
    } catch (ignored) {
      /* mantener fallback local */
    }
    return configuracionPagoPublica;
  }

  function setupCheckoutClosedByFallback(dialogEl) {
    if (!dialogEl || dialogEl.dataset.closedByInit) return;
    dialogEl.dataset.closedByInit = '1';
    if (typeof HTMLDialogElement !== 'undefined' && !('closedBy' in HTMLDialogElement.prototype)) {
      const outside = (e) => {
        const r = dialogEl.getBoundingClientRect();
        return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
      };
      let pressedOutside = false;
      dialogEl.addEventListener('pointerdown', (e) => { pressedOutside = outside(e); });
      dialogEl.addEventListener('pointerup', (e) => {
        if (pressedOutside && outside(e) && dialogEl.open) {
          closeOrderForm();
        }
      });
    }
  }

  function renderOrderSummary() {
    if (!orderSummary) return;

    const escapeHtml = window.escapeHtml || String;
    const money = window.money || ((n) => '$' + n);
    const serverQuote = window.mzCart && window.mzCart.ultimaCotizacion;

    orderSummary.innerHTML = `
      <div class="order-summary-top">
        <span class="order-summary-label">Tu pedido (${cartItems.length} ${cartItems.length === 1 ? 'ítem' : 'ítems'})</span>
        <strong class="order-summary-total">${money(cartTotal())}</strong>
      </div>
      <ul class="order-summary-list">
        ${cartItems
          .map((item, idx) => {
            const quoted = serverQuote && Array.isArray(serverQuote.items) ? serverQuote.items[idx] : null;
            const lineSubtotal = quoted ? Number(quoted.subtotal) : Number(item.cantidad) * getEffectiveUnitPrice(item, cartItems);
            return `
              <li>
                <span>${item.cantidad} × ${escapeHtml(item.nombre)}${item.medidaCm ? ` <small>(${escapeHtml(item.medidaCm)} cm)</small>` : ''}</span>
                <strong>${money(lineSubtotal)}</strong>
              </li>
            `;
          })
          .join('')}
      </ul>
    `;
  }

  function updateCheckoutPaymentUi() {
    const soloDigital = isSoloDigitalCart(cartItems);
    const metodoPago = document.querySelector('input[name="orderMetodoPago"]:checked')?.value || 'mercadopago';
    const optCobroSenia = document.getElementById('optCobroSenia');
    const radioSenia = document.querySelector('input[name="orderTipoCobro"][value="senia"]');
    const radioTotal = document.querySelector('input[name="orderTipoCobro"][value="total"]');

    if (optCobroSenia) optCobroSenia.hidden = soloDigital;
    if (radioSenia) {
      radioSenia.disabled = soloDigital;
      if (soloDigital) radioSenia.checked = false;
    }
    if (soloDigital && radioTotal) {
      radioTotal.checked = true;
    }

    const tipoCobro = soloDigital
      ? 'total'
      : (document.querySelector('input[name="orderTipoCobro"]:checked')?.value || 'senia');
    const total = cartTotal();
    const serverQuote = window.mzCart && window.mzCart.ultimaCotizacion;
    const senia = serverQuote && serverQuote.montoSena50 != null
      ? Number(serverQuote.montoSena50)
      : Math.round(total * 50) / 100;
    const money = window.money || ((n) => '$' + n);
    const token = typeof window.getToken === 'function' ? window.getToken() : null;
    const user = typeof window.getUser === 'function' ? window.getUser() : null;

    const mpOpcionesGroup = document.getElementById('mpOpcionesGroup');
    const transferenciaInfoGroup = document.getElementById('transferenciaInfoGroup');
    const mpMontoSenia = document.getElementById('mpMontoSenia');
    const mpMontoTotal = document.getElementById('mpMontoTotal');

    if (mpMontoSenia) mpMontoSenia.textContent = money(senia);
    if (mpMontoTotal) mpMontoTotal.textContent = money(total);
    if (bankDetailsTitle) {
      bankDetailsTitle.textContent = soloDigital
        ? 'Datos para transferir (100% Total)'
        : 'Datos para transferir (50% o 100%)';
    }

    if (mpOpcionesGroup) mpOpcionesGroup.hidden = (metodoPago !== 'mercadopago');
    if (transferenciaInfoGroup) transferenciaInfoGroup.hidden = (metodoPago !== 'transferencia');
    if (mpLoginNotice) {
      mpLoginNotice.hidden = metodoPago !== 'mercadopago' || Boolean(token || user);
    }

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
        orderSubmitBtn.textContent = `Confirmar por Transferencia (${money(total)})`;
      } else {
        orderSubmitBtn.textContent = tipoCobro === 'senia'
          ? `Pagar 50% de Seña (${money(senia)})`
          : `Pagar 100% Total (${money(total)})`;
      }
    }
  }

  function openOrderForm() {
    if (cartItems.length === 0) {
      if (typeof window.showToast === 'function') window.showToast('Tu carrito está vacío.');
      return;
    }

    setupCheckoutClosedByFallback(orderOverlay);
    cargarConfiguracionPagoPublica();
    renderOrderSummary();
    if (orderForm) {
      orderForm.reset();
      orderForm.querySelectorAll('[aria-invalid]').forEach((el) => el.removeAttribute('aria-invalid'));
    }
    if (orderMsg) {
      orderMsg.replaceChildren();
    }
    if (orderSubmitBtn) {
      orderSubmitBtn.hidden = false;
      orderSubmitBtn.disabled = false;
    }
    if (orderDireccionGroup) orderDireccionGroup.hidden = true;
    const soloDigital = isSoloDigitalCart(cartItems);
    const tieneDigital = hasDigitalCartItem(cartItems);
    if (orderEntregaGroup) {
      orderEntregaGroup.hidden = soloDigital;
    }
    if (orderEntrega) {
      orderEntrega.required = !soloDigital;
      const digitalOpt = orderEntrega.querySelector('option[value="digital"]');
      if (digitalOpt) digitalOpt.hidden = true;
      orderEntrega.value = soloDigital ? 'digital' : 'retiro';
    }
    if (orderDigitalNotice) {
      orderDigitalNotice.hidden = !tieneDigital;
      if (orderDigitalNoticeText) {
        orderDigitalNoticeText.innerHTML = soloDigital
          ? 'Tu compra es un producto digital y no requiere envío físico. Una vez acreditado el 100% del pago, podrás descargar tu pack PDF en <strong>Mi Perfil → Mis Descargas</strong>.'
          : 'Tu carrito incluye un pack PDF digital: elegí la forma de entrega para los productos físicos. El pack digital se habilitará en <strong>Mi Perfil → Mis Descargas</strong> al completar el 100% del pago.';
      }
    }

    const user = typeof window.getUser === 'function' ? window.getUser() : null;
    if (user) {
      const nombreInput = document.getElementById('orderNombre');
      const telefonoInput = document.getElementById('orderTelefono');
      if (nombreInput) {
        const nombreCompleto = [user.nombre, user.apellido].filter(Boolean).join(' ').trim();
        nombreInput.value = nombreCompleto || user.nombre || '';
      }
      if (telefonoInput && user.telefono) {
        telefonoInput.value = user.telefono;
      }
    }

    updateCheckoutPaymentUi();

    closeCart();
    if (orderOverlay) {
      if (typeof orderOverlay.showModal === 'function') {
        if (!orderOverlay.open) orderOverlay.showModal();
      } else {
        orderOverlay.hidden = false;
      }
    }
  }

  function closeOrderForm() {
    if (orderOverlay) {
      if (typeof orderOverlay.close === 'function' && orderOverlay.open) {
        orderOverlay.close();
      } else {
        orderOverlay.hidden = true;
      }
    }
  }

  if (orderClose) {
    orderClose.addEventListener('click', closeOrderForm);
  }

  let reopenCheckoutAfterAuth = false;
  const checkoutLoginBtn = document.getElementById('checkoutLoginBtn');
  if (checkoutLoginBtn) {
    checkoutLoginBtn.addEventListener('click', () => {
      reopenCheckoutAfterAuth = true;
      closeOrderForm();
      if (typeof window.openAuthModal === 'function') {
        window.openAuthModal('login');
      } else if (window.location) {
        window.location.href = '/';
      }
    });
  }

  if (typeof window !== 'undefined' && typeof window.addEventListener === 'function') {
    window.addEventListener('mz:auth-changed', (e) => {
      updateCheckoutPaymentUi();
      if (reopenCheckoutAfterAuth && e && e.detail && e.detail.authenticated) {
        reopenCheckoutAfterAuth = false;
        openOrderForm();
      }
    });

    window.addEventListener('mz:auth-modal-closed', (e) => {
      if (!e || !e.detail || !e.detail.authenticated) {
        reopenCheckoutAfterAuth = false;
      }
    });
  }

  if (btnCopiarAlias) {
    btnCopiarAlias.addEventListener('click', async () => {
      const alias = document.getElementById('bankAliasValue')?.textContent.trim() || 'MZ.SUBLIMACIONES.MP';
      try {
        if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
          await navigator.clipboard.writeText(alias);
        }
        btnCopiarAlias.textContent = '¡Alias copiado!';
        window.setTimeout(() => { btnCopiarAlias.textContent = 'Copiar Alias'; }, 2000);
      } catch (ignored) {
        btnCopiarAlias.textContent = alias;
      }
    });
  }

  ['orderNombre', 'orderTelefono', 'orderDireccion'].forEach((fieldId) => {
    const el = document.getElementById(fieldId);
    if (el) {
      el.addEventListener('input', () => el.removeAttribute('aria-invalid'));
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
    const toFiniteNum = (val) => (val != null && Number.isFinite(Number(val)) ? Number(val) : null);

    const agregarArchivo = (cara, storageKey, nombreOriginal, meta = {}) => {
      if (typeof storageKey !== 'string' || !storageKey.startsWith('private/disenos-clientes/')) {
        return;
      }
      if (vistos.has(storageKey)) {
        return;
      }
      vistos.add(storageKey);
      const geom = meta.geometria && typeof meta.geometria === 'object' ? meta.geometria : {};
      const dpiFallback = toFiniteNum(meta.dpi);
      archivos.push({
        cara,
        storageKey,
        nombreOriginal: nombreOriginal || storageKey.split('/').pop() || 'diseno',
        contentType: meta.contentType || null,
        tamanoBytes: toFiniteNum(meta.tamanoBytes),
        posXPct: toFiniteNum(geom.posXPct),
        posYPct: toFiniteNum(geom.posYPct),
        anguloGrados: toFiniteNum(geom.anguloGrados),
        anchoCm: toFiniteNum(geom.anchoCm),
        altoCm: toFiniteNum(geom.altoCm),
        dpiCalculado: geom.dpiCalculado != null && Number.isFinite(Number(geom.dpiCalculado))
          ? Math.round(Number(geom.dpiCalculado))
          : (dpiFallback != null ? Math.round(dpiFallback) : null),
        previewStorageKey: meta.previewStorageKey || null
      });
    };

    lista.forEach((unit) => {
      if (!unit || typeof unit !== 'object') return;
      if (unit.archivoClaveFrente) {
        agregarArchivo('FRENTE', unit.archivoClaveFrente, unit.archivoNombreFrente, {
          contentType: unit.contentTypeFrente,
          tamanoBytes: unit.tamanoBytesFrente,
          geometria: unit.geometriaFrente,
          dpi: unit.dpiFrente,
          previewStorageKey: unit.previewStorageKeyFrente
        });
      }
      if (unit.archivoClaveEspalda) {
        agregarArchivo('ESPALDA', unit.archivoClaveEspalda, unit.archivoNombreEspalda, {
          contentType: unit.contentTypeEspalda,
          tamanoBytes: unit.tamanoBytesEspalda,
          geometria: unit.geometriaEspalda,
          dpi: unit.dpiEspalda,
          previewStorageKey: unit.previewStorageKeyEspalda
        });
      }
      const claveSimple = unit.archivoClave || (unit.archivo && unit.archivo.clave) || null;
      if (claveSimple) {
        agregarArchivo(unit.cara || 'UNICA', claveSimple, unit.archivoNombre || (unit.archivo && unit.archivo.nombre), {
          contentType: unit.contentType,
          tamanoBytes: unit.tamanoBytes,
          geometria: unit.geometria,
          dpi: unit.dpi,
          previewStorageKey: unit.previewStorageKey
        });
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
          tecnica: item.tecnica || null,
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

      const nombreInput = document.getElementById('orderNombre');
      const telefonoInput = document.getElementById('orderTelefono');
      const user = typeof window.getUser === 'function' ? window.getUser() : null;
      const nombre = nombreInput?.value.trim() || '';
      const telefono = telefonoInput?.value.trim() || '';
      const soloDigital = isSoloDigitalCart(cartItems);
      const email = user?.email || '';
      const entrega = soloDigital ? 'digital' : (orderEntrega?.value || '');
      const direccion = soloDigital ? '' : (orderDireccion?.value.trim() || '');
      const notas = '';
      const metodoPago = document.querySelector('input[name="orderMetodoPago"]:checked')?.value || 'mercadopago';
      const tipoCobro = soloDigital
        ? 'total'
        : (document.querySelector('input[name="orderTipoCobro"]:checked')?.value || 'senia');

      if (!nombre) {
        if (nombreInput) {
          nombreInput.setAttribute('aria-invalid', 'true');
          nombreInput.focus();
        }
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = 'Ingresá tu nombre y apellido.';
        return;
      }

      if (!telefono) {
        if (telefonoInput) {
          telefonoInput.setAttribute('aria-invalid', 'true');
          telefonoInput.focus();
        }
        orderMsg.style.color = '#D6336C';
        orderMsg.textContent = 'Ingresá tu número de WhatsApp para coordinar el pedido.';
        return;
      }

      if (!soloDigital) {
        if (entrega === 'envio' && !direccion) {
          if (orderDireccion) {
            orderDireccion.setAttribute('aria-invalid', 'true');
            orderDireccion.focus();
          }
          orderMsg.style.color = '#D6336C';
          orderMsg.textContent = 'Ingresá la dirección de envío.';
          return;
        }

        if (!['envio', 'retiro'].includes(entrega)) {
          orderMsg.style.color = '#D6336C';
          orderMsg.textContent = 'Elegí una forma de entrega válida.';
          return;
        }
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
                  notas: '',
                  previewStorageKey: unit.previewStorageKeyFrente || null
                });
              }
              if (unit.archivoClaveEspalda) {
                disenos.push({
                  archivoClave: unit.archivoClaveEspalda,
                  archivoNombre: unit.archivoNombreEspalda || '',
                  notas: '',
                  previewStorageKey: unit.previewStorageKeyEspalda || null
                });
              }
            } else {
              const clave = unit.archivoClave || unit.archivo?.clave || null;
              const archivoNombre = unit.archivoNombre || unit.archivo?.nombre || '';
              if (clave) {
                disenos.push({
                  archivoClave: clave,
                  archivoNombre,
                  notas: '',
                  previewStorageKey: unit.previewStorageKey || null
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
          const waNum = String(configuracionPagoPublica.whatsappComprobante || '5493624941616').replace(/\D/g, '') || '5493624941616';
          const waMsg = encodeURIComponent(
            `¡Hola MZ Sublimaciones! Acabo de registrar el pedido #${pedido.pedidoId} por transferencia bancaria y te envío el comprobante de pago.`
          );
          const waLink = `https://wa.me/${waNum}?text=${waMsg}`;

          const mensajeEstadoTransferencia = soloDigital
            ? 'Tu pedido quedó en estado <strong>Pendiente de pago</strong>. Realizá la transferencia por el 100% y envianos tu comprobante; al acreditarse podrás descargar tu pack PDF desde <strong>Mi Perfil → Mis Descargas</strong>.'
            : 'Tu pedido quedó en estado <strong>Pendiente de pago</strong>. Realizá la transferencia y envianos tu comprobante para iniciar la producción.';

          orderMsg.style.color = '#059669';
          orderMsg.innerHTML = `
            <div style="background:#ecfdf5; border:1px solid #10b981; border-radius:8px; padding:14px; margin-top:8px; text-align:left;">
              <p style="margin:0 0 6px; font-weight:700; color:#065f46; font-size:1rem;">🎉 ¡Pedido #${pedido.pedidoId} registrado con éxito!</p>
              <p style="margin:0 0 8px; font-size:0.875rem; color:#047857;">${mensajeEstadoTransferencia}</p>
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

  window.mzCart.saveCart = saveCart;
  window.mzCart.syncSharedDesignUnits = syncSharedDesignUnits;
  window.mzCart.getEffectiveUnitPrice = getEffectiveUnitPrice;
  window.mzCart.addToCart = addToCart;
  window.mzCart.removeFromCart = removeFromCart;
  window.mzCart.renderCart = renderCart;
  window.mzCart.buildCotizacionRequest = buildCotizacionRequest;
  window.mzCart.cotizarEnServidor = cotizarEnServidor;
  window.mzCart.extraerArchivosV3Item = extraerArchivosV3Item;

  renderCart();
})();

