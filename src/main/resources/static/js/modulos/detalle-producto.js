/* =========================================================
   MZ Sublimaciones — Modal de detalle de producto y variantes
   ========================================================= */

(function () {
  'use strict';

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
    const catalogProducts = window.catalogProducts || [];
    const product = catalogProducts.find((p) => p.id === id);
    if (!product || !productOverlay) return;

    currentProduct = product;

    const escapeAttr = window.escapeAttr || String;
    const escapeHtml = window.escapeHtml || String;
    const money = window.money || ((n) => '$' + n);
    const productVisual = window.productVisual || (() => '');
    const CATEGORY_LABELS = window.CATEGORY_LABELS || {};
    const CATEGORY_COLORS = window.CATEGORY_COLORS || {};

    if (productDetailVisual) {
      productDetailVisual.innerHTML = productVisual(product);
    }

    if (productDetailCat) {
      productDetailCat.textContent = CATEGORY_LABELS[product.cat] || 'Sublimación';
      productDetailCat.style.background = CATEGORY_COLORS[product.cat] || '#D6336C';
    }

    if (productTitleEl) productTitleEl.textContent = product.name;
    if (productDetailDesc) productDetailDesc.textContent = product.desc;
    if (productDetailPrice) {
      if (product.precioMayorista && product.precioMayorista > 0) {
        productDetailPrice.innerHTML = `${money(product.price)} <small style="display:block; font-size:0.85rem; color:#059669; font-weight:600; margin-top:2px;">Mayorista: ${money(product.precioMayorista)} (desde ${product.cantidadMinimaMayorista || 10} un.)</small>`;
      } else {
        productDetailPrice.textContent = money(product.price);
      }
    }

    const esPersonalizable = product.personalizable || product.basico || product.cat === 'insumo';
    const esRemera = Boolean(product.remera || product.name.toLowerCase().includes('remera'));
    const esTaza = Boolean(!esRemera && (product.taza || product.name.toLowerCase().includes('taza')));

    const variantsContainer = document.getElementById('productVariants');
    const colorSelect = document.getElementById('productColor');
    const talleSelect = document.getElementById('productTalle');
    const colorLabel = document.getElementById('productColorLabel');
    const talleLabel = document.getElementById('productTalleLabel');

    if (variantsContainer) {
      variantsContainer.hidden = false;

      const customVariants = product.fotosPorColor
        ? Object.keys(product.fotosPorColor).filter((k) => k && k.trim())
        : [];

      if (customVariants.length > 0) {
        if (colorLabel) colorLabel.textContent = esRemera ? 'Color' : 'Variante / Color';
        if (colorSelect) {
          colorSelect.innerHTML = customVariants
            .map(
              (v, idx) => `
            <option value="${escapeAttr(v)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(v)}</option>
          `
            )
            .join('');
        }
      } else if (esRemera) {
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
    if (btnSubmit) {
      btnSubmit.textContent = esPersonalizable ? 'Confirmar y diseñar' : 'Agregar al carrito';
    }

    if (productForm) productForm.reset();
    if (productFormMsg) productFormMsg.textContent = '';

    productOverlay.hidden = false;
  }

  function closeProductDetail() {
    if (productOverlay) productOverlay.hidden = true;
    currentProduct = null;
  }

  if (productClose) {
    productClose.addEventListener('click', closeProductDetail);
  }

  if (productOverlay) {
    productOverlay.addEventListener('click', (e) => {
      if (e.target === productOverlay) {
        closeProductDetail();
      }
    });
  }

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && productOverlay && !productOverlay.hidden) {
      closeProductDetail();
    }
  });

  if (productForm) {
    productForm.addEventListener('submit', (e) => {
      e.preventDefault();
      try {
        if (!currentProduct) {
          alert('No hay un producto seleccionado.');
          return;
        }

        const notasValue = productNotas ? productNotas.value.trim() : '';
        const esRemera = Boolean(currentProduct.remera || currentProduct.name.toLowerCase().includes('remera'));
        const esTaza = Boolean(!esRemera && (currentProduct.taza || currentProduct.name.toLowerCase().includes('taza')));

        const elColor = document.getElementById('productColor');
        const elTalle = document.getElementById('productTalle');
        const colorVal = elColor && elColor.value ? elColor.value : esRemera ? 'Blanco' : 'Estándar';
        const talleVal = elTalle && elTalle.value ? elTalle.value : esRemera ? 'M' : 'Estándar';

        const labelVariante = esRemera
          ? `(Color: ${colorVal}, Talle: ${talleVal})`
          : `(Color: ${colorVal}, Tamaño: ${talleVal})`;
        const notasFinales = notasValue ? `${labelVariante}\n${notasValue}`.trim() : labelVariante;

        const rawFotoVariante =
          currentProduct.fotosPorColor && currentProduct.fotosPorColor[colorVal]
            ? currentProduct.fotosPorColor[colorVal]
            : currentProduct.photo;
        const fotoVariante =
          typeof window.sanitizeCartImageRef === 'function'
            ? window.sanitizeCartImageRef(rawFotoVariante)
            : rawFotoVariante;

        const cartItemId = `${currentProduct.id}-${Date.now()}`;
        window.mzCart.addToCart({
          cartItemId: cartItemId,
          productId: currentProduct.id,
          nombre: currentProduct.name,
          precio: currentProduct.price,
          precioMayorista: currentProduct.precioMayorista || null,
          cantidadMinimaMayorista: currentProduct.cantidadMinimaMayorista || 10,
          icon: currentProduct.icon,
          foto: fotoVariante,
          cat: currentProduct.cat,
          remera: esRemera,
          taza: esTaza,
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
          window.mzCart.saveCart();
          window.location.href = `/editor?item=${cartItemId}&cara=FRENTE`;
        } else {
          window.mzCart.saveCart();
          window.location.href = '/carrito';
        }
      } catch (err) {
        alert('Hubo un error al agregar al carrito: ' + err.message);
        console.error(err);
      }
    });
  }

  window.openProductDetail = openProductDetail;
  window.closeProductDetail = closeProductDetail;
})();

