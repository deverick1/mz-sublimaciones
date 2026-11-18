document.addEventListener('DOMContentLoaded', () => {

  const listContainer = document.getElementById('cartItemsList');
  const sumUnits = document.getElementById('summaryUnits');
  const sumSubtotal = document.getElementById('summarySubtotal');
  const sumTotal = document.getElementById('summaryTotal');

  // Función global para que script.js llame cuando el carrito cambia
  window.renderCartPage = function(cartItems) {
    if (!listContainer) return;

    try {
      // Fallback functions in case script.js failed to load or export them
      const money = window.money || function(m) {
        if (m === undefined || m === null) return "$0";
        return "$" + Number(m).toLocaleString('es-AR');
      };
      const escapeAttr = window.escapeAttr || function(value) {
        return String(value == null ? '' : value).replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;');
      };
      const escapeHtml = window.escapeHtml || function(value) {
        return String(value == null ? '' : value).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
      };

      let totalQ = 0;
      let totalP = 0;

      if (cartItems.length === 0) {
        listContainer.innerHTML = `
          <div class="cart-empty">
            <span class="cart-empty-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="9" cy="21" r="1"/>
                <circle cx="19" cy="21" r="1"/>
                <path d="M2.5 3h2l2.4 12.2a2 2 0 0 0 2 1.6h9.2a2 2 0 0 0 2-1.6L22 7H5.3"/>
              </svg>
            </span>
            <h2 class="cart-empty-title">Tu carrito está vacío</h2>
            <a href="/tienda" class="btn-add-more">Volver a la tienda</a>
          </div>
        `;
        updateSummary(0, 0);
        return;
      }

      const html = cartItems.map(item => {
        const isRemera = Boolean(item.remera || (item.nombre && item.nombre.toLowerCase().includes('remera')));
        
        // Intentar obtener la preview de la primera unidad
        let previewImg = item.foto || '';
        if (item.unidades && item.unidades.length > 0) {
          if (isRemera) {
              previewImg = item.unidades[0].previewFrente || item.unidades[0].previewEspalda || previewImg;
          } else {
              previewImg = item.unidades[0].preview || previewImg;
          }
        }

        const minMayorista = Number(item.cantidadMinimaMayorista || 10);
        const mayoristaPrice = item.precioMayorista != null && Number(item.precioMayorista) > 0 ? Number(item.precioMayorista) : null;

        // Sumar cantidad total de este producto en el carrito
        const totalProdQty = cartItems
          .filter(ci => String(ci.productId || ci.id) === String(item.productId || item.id))
          .reduce((sum, ci) => sum + Number(ci.cantidad || 0), 0);

        const esMayorista = Boolean(mayoristaPrice && totalProdQty >= minMayorista);
        const unitPrice = esMayorista ? mayoristaPrice : Number(item.precio || 0);
        const priceForThis = item.cantidad * unitPrice;

        totalQ += item.cantidad;
        totalP += priceForThis;

        // [WEB-01] Algoritmo real de precios Mayorista / Minorista
        let priceLabel = '';
        if (esMayorista) {
          priceLabel = `
            <p class="cart-item-price" style="color: #059669; font-weight: 700;">${money(unitPrice)} <span class="badge-mayorista" style="display:inline-block; font-size:0.72rem; background:#ecfdf5; color:#059669; border:1px solid #a7f3d0; padding:2px 6px; border-radius:4px; font-weight:700; margin-left:4px;">Mayorista aplicado</span></p>
            <small style="text-decoration: line-through; color: #8E9A98;">${money(item.precio)} c/u</small>
          `;
        } else if (mayoristaPrice) {
          const faltan = minMayorista - totalProdQty;
          priceLabel = `
            <p class="cart-item-price">${money(item.precio)}</p>
            <div class="cart-item-discount-badge" style="font-size:0.75rem; color:#4b5563; line-height:1.3;">
              Mayorista: ${money(mayoristaPrice)} c/u<br>
              <span style="color:#2563eb; font-weight:600;">(Faltan ${faltan} un. para Mayorista)</span>
            </div>
          `;
        } else {
          priceLabel = `<p class="cart-item-price">${money(item.precio)}</p>`;
        }

        const fallbackIcon = (window.ICONS && window.ICONS[item.icon]) || (window.ICONS && window.ICONS.paper) || '';

        return `
          <div class="cart-item-card">
            <div class="cart-item-img-wrapper">
              ${previewImg
                ? `<img src="${escapeAttr(previewImg)}" class="cart-item-img" alt="${escapeAttr(item.nombre || '')}">`
                : `<div class="cart-item-img" style="display:flex;align-items:center;justify-content:center;background:#1f2937;border-radius:8px;padding:10px;">${fallbackIcon}</div>`
              }
            </div>

            <div class="cart-item-details">
              <h3 class="cart-item-title">${escapeHtml(item.nombre || 'Producto sin nombre')}</h3>
              <p class="cart-item-subtitle">${[
                item.color ? escapeHtml(item.color) : (isRemera ? 'BLANCO' : 'BLANCA'),
                item.talle ? (isRemera ? `TALLE ${escapeHtml(item.talle)}` : escapeHtml(item.talle)) : (isRemera ? 'TALLE M' : null)
              ].filter(Boolean).join(' &bull; ')}</p>
              <div class="cart-item-badges">
                ${isRemera && item.unidades[0] && item.unidades[0].previewFrente ? '<span class="cart-item-badge">FRENTE: IMAGEN</span>' : ''}
                ${isRemera && item.unidades[0] && item.unidades[0].previewEspalda ? '<span class="cart-item-badge">ESPALDA: IMAGEN</span>' : ''}
                ${!isRemera && item.unidades[0] && item.unidades[0].preview ? '<span class="cart-item-badge">IMAGEN: SÍ</span>' : ''}
              </div>
              ${(item.cat === 'insumo' || item.personalizable || item.basico) ? `<a href="/editor?item=${item.cartItemId}&cara=FRENTE" class="cart-item-edit">Editar diseño</a>` : ''}
            </div>

            <div class="cart-item-actions">
              <div class="qty-selector">
                <button type="button" class="qty-btn" onclick="mzCart.updateQuantity('${item.cartItemId}', -1)" aria-label="Disminuir cantidad">
                  <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <path d="M5 12h14"/>
                  </svg>
                </button>
                <input type="text" class="qty-input" value="${item.cantidad}" readonly>
                <button type="button" class="qty-btn" onclick="mzCart.updateQuantity('${item.cartItemId}', 1)" aria-label="Aumentar cantidad">
                  <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <path d="M12 5v14m-7-7h14"/>
                  </svg>
                </button>
              </div>
              
              <div class="cart-item-price-col">
                ${priceLabel}
                <span class="cart-item-unit-label">por unidad</span>
              </div>

              <button type="button" class="btn-delete-item" onclick="mzCart.removeFromCart('${item.cartItemId}')" aria-label="Eliminar prenda">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <polyline points="3 6 5 6 21 6"></polyline>
                  <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path>
                  <line x1="10" y1="11" x2="10" y2="17"></line>
                  <line x1="14" y1="11" x2="14" y2="17"></line>
                </svg>
              </button>
            </div>
          </div>
        `;
      }).join('');

      listContainer.innerHTML = html;
      updateSummary(totalQ, totalP);
    } catch (e) {
      alert('Error rendering cart: ' + e.message);
      console.error(e);
      listContainer.innerHTML = '<p style="text-align:center; padding: 2rem; color: red;">Error al cargar el carrito.</p>';
    }
  };

  function updateSummary(q, p) {
    const formatMoney = window.money || function(m) {
      if (m === undefined || m === null) return "$0";
      return "$" + Number(m).toLocaleString('es-AR');
    };
    if(sumUnits) sumUnits.textContent = `Subtotal (${q} unidad${q !== 1 ? 'es' : ''})`;
    if(sumSubtotal) sumSubtotal.textContent = formatMoney(p);
    if(sumTotal) sumTotal.textContent = formatMoney(p);
  }

  // Helper local para usar directamente los botones +/-
  window.mzCart.updateQuantity = function(cartItemId, delta) {
    const item = window.mzCart.items.find((i) => i.cartItemId === cartItemId);
    if (!item) return;

    if (delta === -1 && item.cantidad > 1) {
      item.cantidad--;
    } else if (delta === 1) {
      item.cantidad++;
    }
    
    // Resize array de unidades
    item.unidades = Array.from({ length: item.cantidad }, (_, index) =>
        item.unidades[index] || { archivoClave: null, archivoNombre: null, notas: '' }
    );

    window.mzCart.saveCart();
    window.mzCart.renderCart();
  };

  // Renderizar al cargar
  if (window.mzCart && window.mzCart.items) {
    window.renderCartPage(window.mzCart.items);
  } else {
    try {
        const savedCart = localStorage.getItem('mz_cart');
        if (savedCart) {
            window.renderCartPage(JSON.parse(savedCart));
        }
    } catch(e) {}
  }

});
