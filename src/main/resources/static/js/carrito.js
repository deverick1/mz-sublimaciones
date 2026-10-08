document.addEventListener('DOMContentLoaded', () => {

  const listContainer = document.getElementById('cartItemsList');
  const sumUnits = document.getElementById('summaryUnits');
  const sumSubtotal = document.getElementById('summarySubtotal');
  const sumTotal = document.getElementById('summaryTotal');

  // Función global para que script.js llame cuando el carrito cambia
  window.renderCartPage = function(cartItems) {
    if (!listContainer) return;

    let totalQ = 0;
    let totalP = 0;

    if (cartItems.length === 0) {
      listContainer.innerHTML = '<p style="text-align:center; padding: 2rem;">Tu carrito está vacío.</p>';
      updateSummary(0, 0);
      return;
    }

    const html = cartItems.map(item => {
      const isRemera = item.nombre.toLowerCase().includes('remera');
      
      // Intentar obtener la preview de la primera unidad
      let previewImg = item.foto || '';
      if (item.unidades && item.unidades.length > 0) {
        if (isRemera) {
            previewImg = item.unidades[0].previewFrente || item.unidades[0].previewEspalda || previewImg;
        } else {
            previewImg = item.unidades[0].preview || previewImg;
        }
      }

      totalQ += item.cantidad;
      const priceForThis = item.cantidad * item.precio;
      totalP += priceForThis;

      // Calcular descuento sugerido falso (para UI igual al screenshot)
      let priceLabel = `<p class="cart-item-price">${window.money(item.precio)}</p>`;
      if (item.cantidad >= 10) {
         priceLabel += `<div class="cart-item-discount-badge">Desde 10 un.:<br>${window.money(item.precio * 0.9)} c/u</div>`;
      }

      return `
        <div class="cart-item-card">
          <div class="cart-item-img-wrapper">
            <img src="${window.escapeAttr(previewImg)}" class="cart-item-img" alt="${window.escapeAttr(item.nombre)}">
          </div>

          <div class="cart-item-details">
            <h3 class="cart-item-title">${window.escapeHtml(item.nombre)}</h3>
            <p class="cart-item-subtitle">${item.color || 'BLANCO'} &bull; TALLE ${item.talle || 'L'}</p>
            <div class="cart-item-badges">
              ${isRemera && item.unidades[0] && item.unidades[0].previewFrente ? '<span class="cart-item-badge">FRENTE: IMAGEN</span>' : ''}
              ${isRemera && item.unidades[0] && item.unidades[0].previewEspalda ? '<span class="cart-item-badge">ESPALDA: IMAGEN</span>' : ''}
              ${!isRemera && item.unidades[0] && item.unidades[0].preview ? '<span class="cart-item-badge">IMAGEN: SÍ</span>' : ''}
            </div>
          </div>

          <div class="cart-item-actions">
            <div class="qty-selector">
              <button class="qty-btn" onclick="mzCart.updateQuantity('${item.cartItemId}', -1)">-</button>
              <input type="text" class="qty-input" value="${item.cantidad}" readonly>
              <button class="qty-btn" onclick="mzCart.updateQuantity('${item.cartItemId}', 1)">+</button>
            </div>
            
            <div class="cart-item-price-col">
              ${priceLabel}
            </div>

            <button class="btn-delete-item" onclick="mzCart.removeFromCart('${item.cartItemId}')" aria-label="Eliminar">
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
  };

  function updateSummary(q, p) {
    if(sumUnits) sumUnits.textContent = `Subtotal (${q} unidad${q !== 1 ? 'es' : ''})`;
    if(sumSubtotal) sumSubtotal.textContent = window.money(p);
    if(sumTotal) sumTotal.textContent = window.money(p);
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

  // Renderizar al cargar si los items ya están
  if (window.mzCart && window.mzCart.items) {
    window.renderCartPage(window.mzCart.items);
  }

});
