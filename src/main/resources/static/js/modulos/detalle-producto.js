/* =========================================================
   MZ Sublimaciones — Configurador simplificado de producto y paso al Editor / Carrito
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.DetalleProductoTienda = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  function isCatalogCustomizationAllowed(pathname, attrAllow) {
    if (attrAllow === false || attrAllow === 'false') return false;
    if (attrAllow === true || attrAllow === 'true') return true;
    const path = String(pathname || '').trim();
    if (
      path === '/catalogo-basicos' ||
      path === '/catalogo-tazas' ||
      path === '/catalogo-disenos-listos' ||
      path === '/catalogo-general'
    ) {
      return false;
    }
    return true;
  }

  function resolverTallesProducto(product) {
    if (!product || !Array.isArray(product.talles)) return [];
    const vistos = new Set();
    const resultado = [];
    product.talles.forEach((raw) => {
      const limpio = String(raw || '').trim();
      if (!limpio) return;
      const clave = limpio.toLowerCase();
      if (vistos.has(clave)) return;
      vistos.add(clave);
      resultado.push(limpio);
    });
    return resultado;
  }

  function isTextilPersonalizable(product) {
    if (!product) return false;
    if (product.tipo === 'DIGITAL_PACK') return false;
    if (product.tipo === 'FISICO_PERSONALIZADO' && product.categoriaComercial === 'TEXTIL') return true;
    const esRemera = Boolean(product.remera || String(product.name || '').toLowerCase().includes('remera'));
    return Boolean((product.personalizable || product.basico || product.cat === 'insumo') && esRemera);
  }

  function resolverComportamientoModal(product, allowCustomization) {
    const allow = allowCustomization !== false;
    const esDigital = Boolean(product && product.tipo === 'DIGITAL_PACK');
    const esTextilPers = allow && isTextilPersonalizable(product);
    const irAEditor = Boolean(
      allow &&
      !esDigital &&
      product &&
      product.tipo !== 'FISICO_LISO' &&
      (product.tipo === 'FISICO_PERSONALIZADO' || product.personalizable === true || product.cat === 'insumo')
    );
    const mostrarTecnica = esTextilPers;
    const mostrarVariantes = !esDigital;
    const textoBoton = irAEditor ? 'Diseñar prenda en el Editor' : 'Agregar al carrito';
    const tipoCarrito = esDigital ? 'DIGITAL_PACK' : (irAEditor ? product.tipo : 'FISICO_LISO');
    const tecnicaInicial = mostrarTecnica && product
      ? (product.tecnicaDefault === 'DTF' ? 'DTF' : 'SUBLIMACION')
      : 'NONE';
    const sinEstampa = Boolean(
      !allow &&
      !esDigital &&
      product &&
      (product.basico === true || product.taza === true || product.tipo === 'FISICO_LISO')
    );

    return {
      mostrarTecnica,
      mostrarVariantes,
      irAEditor,
      textoBoton,
      tipoCarrito,
      tecnicaInicial,
      sinEstampa
    };
  }

  if (typeof document !== 'undefined') {
    const productOverlay = document.getElementById('productOverlay');
    const productClose = document.getElementById('productClose');
    const productDetailVisual = document.getElementById('productDetailVisual');
    const productDetailCat = document.getElementById('productDetailCat');
    const productTitleEl = document.getElementById('productTitle');
    const productDetailDesc = document.getElementById('productDetailDesc');
    const productDetailPrice = document.getElementById('productDetailPrice');
    const productForm = document.getElementById('productForm');
    const productFormMsg = document.getElementById('productFormMsg');
    const productStockNotice = document.getElementById('productStockNotice');

    const configTecnicaEl = document.getElementById('productConfigTecnica');
    const tecnicaSelect = document.getElementById('productTecnica');
    const tecnicaHintEl = document.getElementById('productTecnicaHint');

    let currentProduct = null;
    let cachedTarifas = null;
    let cachedInsumos = null;

    function permitePersonalizarEnCatalogoActual() {
      const pathname = window.location ? window.location.pathname : '';
      const attrAllow = document.body?.dataset?.allowCustomization;
      return isCatalogCustomizationAllowed(pathname, attrAllow);
    }

    async function ensureConfigDataLoaded() {
      if (typeof fetch !== 'function') return;
      if (cachedTarifas && cachedInsumos) return;

      const requests = [];
      if (!cachedTarifas) {
        requests.push(
          fetch('/api/publico/tarifas')
            .then((r) => (r.ok ? r.json() : []))
            .then((data) => {
              cachedTarifas = Array.isArray(data) ? data : [];
            })
            .catch(() => {
              cachedTarifas = [];
            })
        );
      }
      if (!cachedInsumos) {
        requests.push(
          fetch('/api/publico/insumos-disponibles')
            .then((r) => (r.ok ? r.json() : []))
            .then((data) => {
              cachedInsumos = Array.isArray(data) ? data : [];
            })
            .catch(() => {
              cachedInsumos = [];
            })
        );
      }
      await Promise.all(requests);
    }

    function isDobleCaraTarifa(tarifa) {
      if (!tarifa || !tarifa.nombreEstampa) return false;
      const norm = String(tarifa.nombreEstampa).toLowerCase();
      return norm.includes('frente') && norm.includes('espalda');
    }

    function obtenerTarifaInicialPorTecnica(tecnica) {
      if (!Array.isArray(cachedTarifas)) return null;
      const filtradas = cachedTarifas.filter((t) => t.tecnica === tecnica);
      return filtradas.length > 0 ? filtradas[0] : null;
    }

    function updateTecnicaHint(tecnica) {
      if (!tecnicaHintEl) return;
      tecnicaHintEl.textContent =
        tecnica === 'DTF'
          ? 'Algodón y colores variados. El tamaño de estampa lo elegís en el editor.'
          : 'Telas poliéster/modal claras. En el editor elegís el tamaño de estampa.';
    }

    function actualizarPrecioPorTecnica(product, tecnica, comportamiento) {
      if (!productDetailPrice) return;
      const money = window.money || ((n) => '$' + n);
      const comp = comportamiento || resolverComportamientoModal(product, permitePersonalizarEnCatalogoActual());
      const precioBase = Number(product.price || 0);
      const minMay = product.cantidadMinimaMayorista != null && Number(product.cantidadMinimaMayorista) >= 1
        ? Math.round(Number(product.cantidadMinimaMayorista))
        : null;
      const tieneMayorista = product.tipo !== 'DIGITAL_PACK'
        && product.precioMayorista != null
        && Number(product.precioMayorista) > 0
        && Number(product.precioMayorista) < precioBase
        && minMay != null;
      const mayTexto = tieneMayorista
        ? `Mayorista (desde ${minMay} ${minMay === 1 ? 'unidad' : 'unidades'} de este producto): ${money(product.precioMayorista)} ${comp.mostrarTecnica ? 'la prenda' : 'c/u'}`
        : '';

      if (!comp.mostrarTecnica) {
        productDetailPrice.innerHTML = mayTexto
          ? `${money(precioBase)} <small style="display:block; font-size:0.82rem; color:#059669; font-weight:600; margin-top:2px;">${mayTexto}</small>`
          : money(precioBase);
        return;
      }

      const tarifaInicial = obtenerTarifaInicialPorTecnica(tecnica);
      if (!tarifaInicial) {
        productDetailPrice.innerHTML = mayTexto
          ? `${money(precioBase)} <small style="display:block; font-size:0.82rem; color:#059669; font-weight:600; margin-top:2px;">${mayTexto}</small>`
          : money(precioBase);
        return;
      }

      const adicionalEstampa = Number(tarifaInicial.precioTramo1 || 0);
      const mayLabel = mayTexto ? ` · ${mayTexto}` : '';
      productDetailPrice.innerHTML = `${money(precioBase)} <small style="display:block; font-size:0.82rem; color:#059669; font-weight:600; margin-top:2px;">+ adicional estampa desde ${money(adicionalEstampa)} (según tamaño en editor)${mayLabel}</small>`;
    }

    function populateVariants(product, tecnica, comportamiento) {
      const escapeAttr = window.escapeAttr || String;
      const escapeHtml = window.escapeHtml || String;
      const variantsContainer = document.getElementById('productVariants');
      const talleGroup = document.getElementById('productTalleGroup');
      const colorSelect = document.getElementById('productColor');
      const talleSelect = document.getElementById('productTalle');
      const colorLabel = document.getElementById('productColorLabel');
      const talleLabel = document.getElementById('productTalleLabel');

      if (!variantsContainer) return;

      const comp = comportamiento || resolverComportamientoModal(product, permitePersonalizarEnCatalogoActual());
      if (!comp.mostrarVariantes) {
        variantsContainer.hidden = true;
        if (talleGroup) talleGroup.hidden = true;
        if (talleSelect) talleSelect.replaceChildren();
        if (productStockNotice) productStockNotice.hidden = true;
        return;
      }

      variantsContainer.hidden = false;
      const esTaza = Boolean(product.categoriaComercial === 'TAZA' || product.taza || String(product.name || '').toLowerCase().includes('taza'));
      const esRemera = Boolean(
        !esTaza && (product.categoriaComercial === 'TEXTIL' || product.remera || String(product.name || '').toLowerCase().includes('remera'))
      );

      let variantesBackend = [];
      if (esTaza) {
        variantesBackend = (cachedInsumos || []).filter((i) => i.categoria === 'TAZA');
      } else if (tecnica === 'NONE') {
        variantesBackend = (cachedInsumos || []).filter((i) => i.categoria === 'TEXTIL_SUBLIMACION' || i.categoria === 'TEXTIL_DTF');
      } else {
        const catInsumoBuscada = tecnica === 'DTF' ? 'TEXTIL_DTF' : 'TEXTIL_SUBLIMACION';
        variantesBackend = (cachedInsumos || []).filter((i) => i.categoria === catInsumoBuscada);
      }

      const customVariants = product.fotosPorColor
        ? Object.keys(product.fotosPorColor).filter((k) => k && k.trim())
        : [];
      const tallesConfigurados = resolverTallesProducto(product);

      if (customVariants.length > 0) {
        if (colorLabel) colorLabel.textContent = esRemera ? 'Color' : 'Variante / Color';
        if (colorSelect) {
          colorSelect.innerHTML = customVariants
            .map((v, idx) => `<option value="${escapeAttr(v)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(v)}</option>`)
            .join('');
        }
      } else if (variantesBackend.length > 0 && esRemera) {
        const colores = [...new Set(variantesBackend.map((v) => v.color).filter(Boolean))];
        if (colorLabel) colorLabel.textContent = 'Color';
        if (colorSelect && colores.length > 0) {
          colorSelect.innerHTML = colores
            .map((c, idx) => `<option value="${escapeAttr(c)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(c)}</option>`)
            .join('');
        }
      } else if (esRemera) {
        if (colorLabel) colorLabel.textContent = 'Color';
        if (colorSelect) {
          colorSelect.innerHTML =
            tecnica === 'DTF'
              ? '<option value="Negro" selected>Negro</option><option value="Blanco">Blanco</option><option value="Azul Marino">Azul Marino</option>'
              : '<option value="Blanco" selected>Blanco</option><option value="Negro">Negro</option><option value="Gris Melange">Gris Melange</option>';
        }
      } else if (esTaza) {
        if (colorLabel) colorLabel.textContent = 'Color / Modelo';
        if (colorSelect) {
          colorSelect.innerHTML =
            '<option value="Cerámica Blanca" selected>Cerámica Blanca</option><option value="Taza Mágica">Taza Mágica</option><option value="Asa y Fondo Color">Asa y Fondo Color</option>';
        }
      } else {
        if (colorLabel) colorLabel.textContent = 'Color';
        if (colorSelect) {
          colorSelect.innerHTML = '<option value="Blanco" selected>Blanco</option><option value="Negro">Negro</option>';
        }
      }

      if (tallesConfigurados.length > 0) {
        if (talleGroup) talleGroup.hidden = false;
        if (talleLabel) talleLabel.textContent = 'Talle';
        if (talleSelect) {
          talleSelect.innerHTML = tallesConfigurados
            .map((t, idx) => `<option value="${escapeAttr(t)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(t)}</option>`)
            .join('');
        }
      } else {
        if (talleGroup) talleGroup.hidden = true;
        if (talleSelect) talleSelect.replaceChildren();
      }

      const actualizarVisualYStock = () => {
        if (colorSelect) {
          const colorVal = colorSelect.value;
          if (colorVal && product.fotosPorColor && product.fotosPorColor[colorVal] && productDetailVisual) {
            productDetailVisual.innerHTML = `<img src="${escapeAttr(product.fotosPorColor[colorVal])}" alt="${escapeAttr(product.name)}" style="width:100%;height:100%;object-fit:cover;border-radius:12px;">`;
          } else if (productDetailVisual && typeof window.productVisual === 'function') {
            productDetailVisual.innerHTML = window.productVisual(product);
          }
        }
        if (productStockNotice) {
          if (customVariants.length === 0 && variantesBackend.length > 0 && esRemera) {
            const match = variantesBackend.find(
              (v) => (!colorSelect || v.color === colorSelect.value) && (!talleSelect || !talleSelect.value || v.talle === talleSelect.value)
            );
            productStockNotice.hidden = !(match ? match.disponibleBajoProduccion : product.disponibleBajoProduccion);
          } else {
            productStockNotice.hidden = !product.disponibleBajoProduccion;
          }
        }
      };

      if (colorSelect) colorSelect.onchange = actualizarVisualYStock;
      if (talleSelect) talleSelect.onchange = actualizarVisualYStock;
      actualizarVisualYStock();
    }

    async function openProductDetail(id) {
      const catalogProducts = window.catalogProducts || [];
      const product = catalogProducts.find((p) => p.id === id);
      if (!product || !productOverlay) return;

      currentProduct = product;
      if (productForm) productForm.reset();
      if (productFormMsg) productFormMsg.textContent = '';

      await ensureConfigDataLoaded();

      const productVisual = window.productVisual || (() => '');
      const CATEGORY_LABELS = window.CATEGORY_LABELS || {};
      const CATEGORY_COLORS = window.CATEGORY_COLORS || {};

      if (productDetailVisual) productDetailVisual.innerHTML = productVisual(product);
      if (productDetailCat) {
        productDetailCat.textContent = product.etiqueta || CATEGORY_LABELS[product.cat] || 'Sublimación';
        if (CATEGORY_COLORS[product.cat]) {
          productDetailCat.style.background = CATEGORY_COLORS[product.cat];
        } else {
          productDetailCat.style.removeProperty('background');
        }
      }
      if (productTitleEl) productTitleEl.textContent = product.name;
      if (productDetailDesc) productDetailDesc.textContent = product.desc;

      const allowCustomization = permitePersonalizarEnCatalogoActual();
      const comportamiento = resolverComportamientoModal(product, allowCustomization);

      if (configTecnicaEl) configTecnicaEl.hidden = !comportamiento.mostrarTecnica;

      const tecnicaInicial = comportamiento.tecnicaInicial;
      if (tecnicaSelect && comportamiento.mostrarTecnica) {
        tecnicaSelect.value = tecnicaInicial;
        updateTecnicaHint(tecnicaInicial);
      }

      actualizarPrecioPorTecnica(product, tecnicaInicial, comportamiento);
      populateVariants(product, tecnicaInicial, comportamiento);

      const btnSubmit = document.getElementById('productSubmitBtn');
      if (btnSubmit) {
        btnSubmit.textContent = comportamiento.textoBoton;
      }

      if (typeof window.openNativeDialog === 'function') {
        window.openNativeDialog(productOverlay);
      } else if (typeof productOverlay.showModal === 'function') {
        if (!productOverlay.open) productOverlay.showModal();
      } else {
        productOverlay.setAttribute('open', '');
      }
    }

    function closeProductDetail() {
      if (productOverlay) {
        if (typeof window.closeNativeDialog === 'function') {
          window.closeNativeDialog(productOverlay);
        } else if (typeof productOverlay.close === 'function') {
          if (productOverlay.open) productOverlay.close();
        } else {
          productOverlay.removeAttribute('open');
        }
      }
      currentProduct = null;
    }

    function findMatchedInsumoBaseId(product, tecnica, colorVal, talleVal) {
      if (!Array.isArray(cachedInsumos) || product.tipo === 'DIGITAL_PACK') {
        return product.insumoBaseId || null;
      }
      const esTaza = Boolean(product.categoriaComercial === 'TAZA' || product.taza);
      const cats = esTaza
        ? ['TAZA']
        : (tecnica === 'NONE'
          ? ['TEXTIL_SUBLIMACION', 'TEXTIL_DTF']
          : [tecnica === 'DTF' ? 'TEXTIL_DTF' : 'TEXTIL_SUBLIMACION']);

      const match = cachedInsumos.find(
        (i) => cats.includes(i.categoria) && (!colorVal || i.color === colorVal) && (!talleVal || i.talle === talleVal)
      );
      return match ? Number(match.id) : (product.insumoBaseId || null);
    }

    if (tecnicaSelect) {
      tecnicaSelect.addEventListener('change', () => {
        const tecnica = tecnicaSelect.value === 'DTF' ? 'DTF' : 'SUBLIMACION';
        updateTecnicaHint(tecnica);
        if (currentProduct) {
          const comportamiento = resolverComportamientoModal(currentProduct, permitePersonalizarEnCatalogoActual());
          actualizarPrecioPorTecnica(currentProduct, tecnica, comportamiento);
          populateVariants(currentProduct, tecnica, comportamiento);
        }
      });
    }

    if (productClose) productClose.addEventListener('click', closeProductDetail);
    if (productOverlay) {
      if (typeof window.setupDialogClosedByFallback === 'function') {
        window.setupDialogClosedByFallback(productOverlay);
      }
      productOverlay.addEventListener('close', () => {
        productOverlay.returnValue = '';
        currentProduct = null;
      });
    }

    if (productForm) {
      productForm.addEventListener('submit', (e) => {
        e.preventDefault();
        if (!currentProduct) return;

        const btnSubmit = document.getElementById('productSubmitBtn');
        try {
          if (btnSubmit) btnSubmit.disabled = true;
          if (productFormMsg) productFormMsg.textContent = '';

          const allowCustomization = permitePersonalizarEnCatalogoActual();
          const comportamiento = resolverComportamientoModal(currentProduct, allowCustomization);

          const esTaza = Boolean(currentProduct.categoriaComercial === 'TAZA' || currentProduct.taza || String(currentProduct.name || '').toLowerCase().includes('taza'));
          const esRemera = Boolean(
            !esTaza && (currentProduct.categoriaComercial === 'TEXTIL' || currentProduct.remera || String(currentProduct.name || '').toLowerCase().includes('remera'))
          );

          const elColor = document.getElementById('productColor');
          const talleGroup = document.getElementById('productTalleGroup');
          const elTalle = document.getElementById('productTalle');
          const tieneTalle = Boolean((!talleGroup || !talleGroup.hidden) && elTalle && elTalle.value);
          const colorVal = elColor && elColor.value ? elColor.value : (esRemera ? 'Blanco' : 'Estándar');
          const talleVal = tieneTalle ? elTalle.value : null;
          const tecnica = comportamiento.mostrarTecnica && tecnicaSelect ? tecnicaSelect.value : 'NONE';
          const tarifa = comportamiento.mostrarTecnica ? obtenerTarifaInicialPorTecnica(tecnica) : null;
          const requiereDosCaras = isDobleCaraTarifa(tarifa);

          const labelVariante = !comportamiento.mostrarVariantes
            ? 'Pack Digital'
            : (comportamiento.sinEstampa
              ? (tieneTalle
                ? `Sin estampa · Color: ${colorVal}, Talle: ${talleVal}`
                : `Sin estampa · Color: ${colorVal}`)
              : (tieneTalle
                ? `(Color: ${colorVal}, Talle: ${talleVal})`
                : `(Color: ${colorVal})`));

          const rawFotoVariante =
            currentProduct.fotosPorColor && currentProduct.fotosPorColor[colorVal]
              ? currentProduct.fotosPorColor[colorVal]
              : currentProduct.photo;
          const fotoVariante =
            typeof window.sanitizeCartImageRef === 'function'
              ? window.sanitizeCartImageRef(rawFotoVariante)
              : rawFotoVariante;

          const precioBaseProducto = Number(currentProduct.price || 0);
          const precioInicial = precioBaseProducto + (tarifa ? Number(tarifa.precioTramo1 || 0) : 0);
          const insumoBaseId = findMatchedInsumoBaseId(currentProduct, tecnica, colorVal, talleVal);
          const cartItemId = `${currentProduct.id}-${Date.now()}`;

          const itemPayload = {
            cartItemId: cartItemId,
            productId: currentProduct.id,
            nombre: currentProduct.name,
            precioBase: precioBaseProducto,
            precio: precioInicial,
            precioListaUnitario: precioInicial,
            precioMayorista: currentProduct.precioMayorista || null,
            cantidadMinimaMayorista: currentProduct.cantidadMinimaMayorista != null && Number(currentProduct.cantidadMinimaMayorista) >= 1
              ? Number(currentProduct.cantidadMinimaMayorista)
              : null,
            icon: currentProduct.icon,
            foto: fotoVariante,
            cat: currentProduct.cat,
            tipo: comportamiento.tipoCarrito,
            categoriaComercial: currentProduct.categoriaComercial,
            tecnica: tecnica,
            tarifaEstampadoId: tarifa ? Number(tarifa.id) : null,
            nombreEstampa: tarifa ? tarifa.nombreEstampa : null,
            medidaCm: tarifa ? tarifa.medidaCm : null,
            requiereDosCaras: requiereDosCaras,
            sinEstampa: comportamiento.sinEstampa,
            insumoBaseId: insumoBaseId,
            disponibleBajoProduccion: currentProduct.disponibleBajoProduccion,
            remera: esRemera,
            taza: esTaza,
            cantidad: 1,
            talle: (!comportamiento.mostrarVariantes || !tieneTalle) ? null : talleVal,
            color: !comportamiento.mostrarVariantes ? null : colorVal,
            notas: labelVariante,
            origenUrl: window.location && window.location.pathname ? window.location.pathname : '/catalogo-personalizado',
            unidades: [{ archivoClave: null, archivoNombre: null, notas: '' }]
          };

          if (comportamiento.irAEditor) {
            const borrador = window.EditorFlujo && typeof window.EditorFlujo.crearBorradorEditor === 'function'
              ? window.EditorFlujo.crearBorradorEditor(itemPayload)
              : itemPayload;
            const sanitizedDraft = typeof window.sanitizeCartItemsForStorage === 'function'
              ? window.sanitizeCartItemsForStorage([borrador])[0]
              : borrador;
            sessionStorage.setItem('mz_editor_draft', JSON.stringify(sanitizedDraft));
            closeProductDetail();
            window.location.href = '/editor?mode=draft&cara=FRENTE';
          } else {
            window.mzCart.addToCart(itemPayload);
            closeProductDetail();
            window.mzCart.saveCart();
            window.location.href = '/carrito';
          }
        } catch (err) {
          if (productFormMsg) {
            productFormMsg.style.color = '#D6336C';
            productFormMsg.textContent = err.message || 'No se pudo procesar la selección.';
          }
        } finally {
          if (btnSubmit) btnSubmit.disabled = false;
        }
      });
    }

    window.openProductDetail = openProductDetail;
    window.closeProductDetail = closeProductDetail;
  }

  return {
    isCatalogCustomizationAllowed: isCatalogCustomizationAllowed,
    resolverComportamientoModal: resolverComportamientoModal,
    resolverTallesProducto: resolverTallesProducto
  };
});
