/* =========================================================
   MZ Sublimaciones — Vista /carrito con motor de precios y barra Q_sub (M03)
   ========================================================= */

document.addEventListener('DOMContentLoaded', () => {
  const listContainer = document.getElementById('cartItemsList');
  const sumUnits = document.getElementById('summaryUnits');
  const sumSubtotal = document.getElementById('summarySubtotal');
  const sumTotal = document.getElementById('summaryTotal');
  const sumSavingsRow = document.getElementById('summarySavingsRow');
  const sumSavings = document.getElementById('summarySavings');
  const sumSenaBox = document.getElementById('summarySenaBox');
  const sumSena50 = document.getElementById('summarySena50');
  const sumSaldo50 = document.getElementById('summarySaldo50');

  let renderToken = 0;

  function formatMoney(m) {
    if (window.money) return window.money(m);
    if (m === undefined || m === null) return '$0';
    return '$' + Number(m).toLocaleString('es-AR');
  }

  function escapeAttrFn(value) {
    if (window.escapeAttr) return window.escapeAttr(value);
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/"/g, '&quot;')
      .replace(/</g, '&lt;');
  }

  function escapeHtmlFn(value) {
    if (window.escapeHtml) return window.escapeHtml(value);
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function renderWithQuote(cartItems, serverQuote) {
    if (!listContainer) return;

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
      updateSummary(0, 0, 0, null);
      return;
    }

    let totalQ = 0;
    let totalP = 0;
    let totalAhorroFallback = 0;

    const html = cartItems
      .map((item, idx) => {
        const quotedLine =
          serverQuote && Array.isArray(serverQuote.items) && serverQuote.items[idx]
            ? serverQuote.items[idx]
            : null;

        const isRemera = Boolean(item.remera || (item.nombre && item.nombre.toLowerCase().includes('remera')));
        let previewImg = item.foto || '';
        if (item.unidades && item.unidades.length > 0) {
          previewImg = isRemera
            ? item.unidades[0].previewFrente || item.unidades[0].previewUrlFrente
              || item.unidades[0].previewEspalda || item.unidades[0].previewUrlEspalda || previewImg
            : item.unidades[0].preview || item.unidades[0].previewUrl || previewImg;
        }

        const listFallback = Number(item.precioListaUnitario != null ? item.precioListaUnitario : (item.precio || 0));
        const unitFallback = window.mzCart && typeof window.mzCart.getEffectiveUnitPrice === 'function'
          ? window.mzCart.getEffectiveUnitPrice(item, cartItems)
          : listFallback;
        const unitPrice = quotedLine ? Number(quotedLine.precioUnitarioAplicado) : unitFallback;
        const listPrice = quotedLine ? Number(quotedLine.precioListaUnitario) : listFallback;
        const ahorroLinea = quotedLine
          ? Number(quotedLine.ahorroLinea || 0)
          : Math.max(0, listPrice - unitPrice) * Number(item.cantidad || 0);
        const lineSubtotal = quotedLine ? Number(quotedLine.subtotal) : Number(item.cantidad) * unitPrice;
        const minMay = quotedLine && quotedLine.cantidadMinimaMayorista != null
          ? Number(quotedLine.cantidadMinimaMayorista)
          : (item.cantidadMinimaMayorista != null ? Number(item.cantidadMinimaMayorista) : null);

        totalQ += Number(item.cantidad);
        totalP += lineSubtotal;
        totalAhorroFallback += ahorroLinea;

        let priceLabel = '';
        if (ahorroLinea > 0 && listPrice > unitPrice) {
          const badgeText = minMay ? `Mayorista (${minMay}+ u.)` : 'Mayorista aplicado';
          priceLabel = `
            <p class="cart-item-price cart-item-price--discount">${formatMoney(unitPrice)}
              <span class="badge-mayorista">${escapeHtmlFn(badgeText)}</span>
            </p>
            <small class="cart-item-list-price">${formatMoney(listPrice)} c/u</small>
          `;
        } else {
          priceLabel = `<p class="cart-item-price">${formatMoney(unitPrice)}</p>`;
        }

        const badges = [];
        const unit0 = item.unidades && item.unidades[0] ? item.unidades[0] : null;
        if (unit0 && unit0.archivoClaveFrente) badges.push('<span class="cart-item-badge">FRENTE OK</span>');
        if (unit0 && unit0.archivoClaveEspalda) badges.push('<span class="cart-item-badge">ESPALDA OK</span>');
        if (unit0 && unit0.archivoClave) badges.push('<span class="cart-item-badge">DISEÑO OK</span>');

        if ((quotedLine && quotedLine.disponibleBajoProduccion) || (!quotedLine && item.disponibleBajoProduccion)) {
          badges.push('<span class="cart-item-badge cart-item-badge--produccion">Disponible bajo producción</span>');
        }

        const estampaInfo = (quotedLine && quotedLine.nombreEstampa) || item.nombreEstampa;
        const medidaInfo = item.medidaCm && (!estampaInfo || !String(estampaInfo).includes(String(item.medidaCm)))
          ? `${escapeHtmlFn(item.medidaCm)} cm`
          : null;
        const subParts = [
          item.sinEstampa ? 'Sin estampa' : null,
          item.tecnica && item.tecnica !== 'NONE' ? escapeHtmlFn(item.tecnica) : null,
          estampaInfo ? escapeHtmlFn(estampaInfo) : null,
          medidaInfo,
          item.color ? escapeHtmlFn(item.color) : null,
          item.talle ? escapeHtmlFn(item.talle) : null
        ].filter(Boolean);

        const fallbackIcon = (window.ICONS && window.ICONS[item.icon]) || (window.ICONS && window.ICONS.paper) || '';
        const esItemEditableEnEditor =
          item.tipo !== 'DIGITAL_PACK' &&
          item.tipo !== 'FISICO_LISO' &&
          (item.tipo === 'FISICO_PERSONALIZADO' || item.personalizable === true || item.cat === 'insumo');

        const faltanMay = quotedLine && Number(quotedLine.faltanParaMayorista) > 0 && quotedLine.precioMayoristaBase != null
          ? Number(quotedLine.faltanParaMayorista)
          : 0;
        const articuloMayorista = item.categoriaComercial === 'TAZA' || item.taza
          ? 'la taza'
          : (item.categoriaComercial === 'TEXTIL' || item.remera ? 'la prenda' : 'la unidad');
        const wholesaleHintHtml = faltanMay > 0
          ? `<p class="cart-item-wholesale-hint">Sumá ${faltanMay} ${faltanMay === 1 ? 'unidad' : 'unidades'} más de este producto para mayorista (${formatMoney(quotedLine.precioMayoristaBase)} ${articuloMayorista})</p>`
          : '';

        const caraInicialEdicion = (isRemera && unit0 && !unit0.archivoClaveFrente && unit0.archivoClaveEspalda)
          ? 'ESPALDA'
          : 'FRENTE';

        return `
          <div class="cart-item-card">
            <div class="cart-item-img-wrapper">
              ${previewImg
                ? `<img src="${escapeAttrFn(previewImg)}" class="cart-item-img" alt="${escapeAttrFn(item.nombre || '')}">`
                : `<div class="cart-item-img cart-item-fallback-icon">${fallbackIcon}</div>`
              }
            </div>

            <div class="cart-item-details">
              <h3 class="cart-item-title">${escapeHtmlFn(item.nombre || 'Producto sin nombre')}</h3>
              <p class="cart-item-subtitle">${subParts.join(' &bull; ')}</p>
              <div class="cart-item-badges">${badges.join('')}</div>
              ${wholesaleHintHtml}
              ${esItemEditableEnEditor
                ? `<a href="/editor?item=${encodeURIComponent(item.cartItemId)}&cara=${caraInicialEdicion}" class="cart-item-edit">Editar diseño</a>`
                : ''}
            </div>

            <div class="cart-item-actions">
              <div class="qty-selector">
                <button type="button" class="qty-btn" data-cart-action="dec" data-item-id="${escapeAttrFn(item.cartItemId)}" aria-label="Disminuir cantidad de ${escapeAttrFn(item.nombre || 'producto')}">
                  <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <path d="M5 12h14"/>
                  </svg>
                </button>
                <input type="text" class="qty-input qty-val" value="${escapeAttrFn(item.cantidad)}" readonly aria-label="Cantidad de ${escapeAttrFn(item.nombre || 'producto')}" inputmode="numeric">
                <button type="button" class="qty-btn" data-cart-action="inc" data-item-id="${escapeAttrFn(item.cartItemId)}" aria-label="Aumentar cantidad de ${escapeAttrFn(item.nombre || 'producto')}">
                  <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">
                    <path d="M12 5v14m-7-7h14"/>
                  </svg>
                </button>
              </div>

              <div class="cart-item-price-col">
                ${priceLabel}
                <span class="cart-item-unit-label">por unidad</span>
              </div>

              <button type="button" class="btn-delete-item cart-item-remove" data-cart-action="remove" data-item-id="${escapeAttrFn(item.cartItemId)}" aria-label="Eliminar ${escapeAttrFn(item.nombre || 'prenda')}">
                <svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <polyline points="3 6 5 6 21 6"></polyline>
                  <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path>
                  <line x1="10" y1="11" x2="10" y2="17"></line>
                  <line x1="14" y1="11" x2="14" y2="17"></line>
                </svg>
              </button>
            </div>
          </div>
        `;
      })
      .join('');

    listContainer.innerHTML = html;

    const soloDigital = cartItems.length > 0 && cartItems.every((i) => i && i.tipo === 'DIGITAL_PACK');
    const finalTotal = serverQuote && serverQuote.total != null ? Number(serverQuote.total) : totalP;
    const ahorroTotal = serverQuote && serverQuote.ahorroTotalSublimacion != null
      ? Number(serverQuote.ahorroTotalSublimacion)
      : totalAhorroFallback;
    const sena50 = serverQuote && serverQuote.montoSena50 != null ? Number(serverQuote.montoSena50) : Math.round(finalTotal * 50) / 100;
    const saldo50 = serverQuote && serverQuote.saldoRestanteConSena50 != null ? Number(serverQuote.saldoRestanteConSena50) : finalTotal - sena50;

    updateSummary(
      serverQuote ? Number(serverQuote.cantidadTotalUnidades) : totalQ,
      finalTotal,
      ahorroTotal,
      soloDigital ? null : { sena50, saldo50 }
    );
  }

  function updateSummary(q, total, ahorroTotal, senaInfo) {
    if (sumUnits) sumUnits.textContent = `Subtotal (${q} unidad${q !== 1 ? 'es' : ''})`;
    if (sumSubtotal) sumSubtotal.textContent = formatMoney(total + ahorroTotal);
    if (sumTotal) sumTotal.textContent = formatMoney(total);

    if (sumSavingsRow && sumSavings) {
      if (ahorroTotal > 0) {
        sumSavingsRow.hidden = false;
        sumSavings.textContent = '-' + formatMoney(ahorroTotal);
      } else {
        sumSavingsRow.hidden = true;
      }
    }

    if (sumSenaBox && sumSena50 && sumSaldo50) {
      if (q > 0 && senaInfo) {
        sumSenaBox.hidden = false;
        sumSena50.textContent = formatMoney(senaInfo.sena50);
        sumSaldo50.textContent = formatMoney(senaInfo.saldo50);
      } else {
        sumSenaBox.hidden = true;
      }
    }
  }

  window.renderCartPage = function (cartItems) {
    if (!listContainer) return;
    const items = Array.isArray(cartItems) ? cartItems : [];
    const token = ++renderToken;

    renderWithQuote(items, null);

    if (items.length > 0 && window.mzCart && typeof window.mzCart.cotizarEnServidor === 'function') {
      window.mzCart.cotizarEnServidor(items).then((quote) => {
        if (token === renderToken && quote) {
          renderWithQuote(items, quote);
        }
      });
    }
  };

  window.mzCart.updateQuantity = function (cartItemId, delta) {
    const item = window.mzCart.items.find((i) => i.cartItemId === cartItemId);
    if (!item) return;

    if (delta === -1 && item.cantidad > 1) {
      item.cantidad--;
    } else if (delta === 1) {
      item.cantidad++;
    } else {
      return;
    }

    window.mzCart.ultimaCotizacion = null;
    if (window.EditorFlujo && typeof window.EditorFlujo.sincronizarUnidadesConDisenoCompartido === 'function') {
      window.EditorFlujo.sincronizarUnidadesConDisenoCompartido(item);
    } else if (typeof window.mzCart.syncSharedDesignUnits === 'function') {
      window.mzCart.syncSharedDesignUnits(item);
    }

    window.mzCart.saveCart();
    window.mzCart.renderCart();
  };

  if (listContainer) {
    listContainer.addEventListener('click', (e) => {
      const btn = e.target.closest('[data-cart-action]');
      if (!btn || !window.mzCart) return;
      const action = btn.dataset.cartAction;
      const itemId = btn.dataset.itemId;
      if (!itemId) return;

      if (action === 'dec') {
        window.mzCart.updateQuantity(itemId, -1);
      } else if (action === 'inc') {
        window.mzCart.updateQuantity(itemId, 1);
      } else if (action === 'remove') {
        window.mzCart.removeFromCart(itemId);
      }
    });
  }

  if (window.mzCart && window.mzCart.items) {
    window.renderCartPage(window.mzCart.items);
  }
});
