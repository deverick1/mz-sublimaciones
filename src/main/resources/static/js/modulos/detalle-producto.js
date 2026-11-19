/* =========================================================
   MZ Sublimaciones — Configurador guiado de producto y personalización (M03)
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
  const productStockNotice = document.getElementById('productStockNotice');

  const configTecnicaEl = document.getElementById('productConfigTecnica');
  const tecnicaSelect = document.getElementById('productTecnica');
  const tecnicaHintEl = document.getElementById('productTecnicaHint');
  const configTarifaEl = document.getElementById('productConfigTarifa');
  const tarifaSelect = document.getElementById('productTarifa');
  const tarifaHintEl = document.getElementById('productTarifaHint');
  const configArchivosEl = document.getElementById('productConfigArchivos');
  const singleFileGroup = document.getElementById('productFileSingleGroup');
  const doubleFileGroup = document.getElementById('productFileDoubleGroup');
  const fileUnicaInput = document.getElementById('productFileUnica');
  const fileFrenteInput = document.getElementById('productFileFrente');
  const fileEspaldaInput = document.getElementById('productFileEspalda');

  let currentProduct = null;
  let cachedTarifas = null;
  let cachedInsumos = null;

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

  function isTextilPersonalizable(product) {
    if (!product) return false;
    if (product.tipo === 'DIGITAL_PACK') return false;
    if (product.tipo === 'FISICO_PERSONALIZADO' && product.categoriaComercial === 'TEXTIL') return true;
    const esRemera = Boolean(product.remera || String(product.name || '').toLowerCase().includes('remera'));
    return Boolean((product.personalizable || product.basico || product.cat === 'insumo') && esRemera);
  }

  function isDobleCaraTarifa(tarifa) {
    if (!tarifa || !tarifa.nombreEstampa) return false;
    const norm = String(tarifa.nombreEstampa).toLowerCase();
    return norm.includes('frente') && norm.includes('espalda');
  }

  function getSelectedTarifa() {
    if (!tarifaSelect || !Array.isArray(cachedTarifas)) return null;
    const selectedId = Number(tarifaSelect.value);
    return cachedTarifas.find((t) => Number(t.id) === selectedId) || null;
  }

  function updateTecnicaHint(tecnica) {
    if (!tecnicaHintEl) return;
    tecnicaHintEl.textContent =
      tecnica === 'DTF'
        ? 'Algodón y colores variados. Precio fijo por tamaño sin mínimo de unidades.'
        : 'Telas poliéster/modal blancas o claras. ¡Suma unidades para tramos 5-9 y 10+!';
  }

  function refreshTarifasPorTecnica(tecnica) {
    if (!tarifaSelect) return;
    const escapeAttr = window.escapeAttr || String;
    const escapeHtml = window.escapeHtml || String;
    const money = window.money || ((n) => '$' + n);

    const filtradas = (cachedTarifas || []).filter((t) => t.tecnica === tecnica);
    if (filtradas.length === 0) {
      tarifaSelect.innerHTML = '<option value="">Sin tarifas configuradas</option>';
      updateTarifaUi(null);
      return;
    }

    tarifaSelect.innerHTML = filtradas
      .map(
        (t, idx) =>
          `<option value="${escapeAttr(t.id)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(t.nombreEstampa)} (${escapeHtml(t.medidaCm)}) — ${money(t.precioTramo1)}</option>`
      )
      .join('');

    updateTarifaUi(filtradas[0]);
  }

  function updateTarifaUi(tarifa) {
    const money = window.money || ((n) => '$' + n);
    const doble = isDobleCaraTarifa(tarifa);

    if (singleFileGroup) singleFileGroup.hidden = doble;
    if (doubleFileGroup) doubleFileGroup.hidden = !doble;

    if (tarifa && productDetailPrice) {
      if (tarifa.tecnica === 'SUBLIMACION' && tarifa.precioTramo2 && tarifa.precioTramo3) {
        productDetailPrice.innerHTML = `${money(tarifa.precioTramo1)} <small style="display:block; font-size:0.82rem; color:#059669; font-weight:600; margin-top:2px;">5-9 u.: ${money(tarifa.precioTramo2)} · 10+ u.: ${money(tarifa.precioTramo3)} (mezclando prendas Sublimación)</small>`;
      } else {
        productDetailPrice.textContent = money(tarifa.precioTramo1);
      }
    }

    if (tarifaHintEl) {
      if (!tarifa) {
        tarifaHintEl.textContent = '';
      } else if (doble) {
        tarifaHintEl.textContent = 'Esta opción requiere 2 diseños por prenda: Archivo Frente y Archivo Espalda.';
      } else if (tarifa.entranPorMetro) {
        tarifaHintEl.textContent = `Rinde ${tarifa.entranPorMetro} estampa(s) por metro de rollo DTF.`;
      } else {
        tarifaHintEl.textContent = `Medida de estampa: ${tarifa.medidaCm}. Acumula con otras prendas de Sublimación en el carrito.`;
      }
    }
  }

  function populateVariants(product, tecnica) {
    const escapeAttr = window.escapeAttr || String;
    const escapeHtml = window.escapeHtml || String;
    const variantsContainer = document.getElementById('productVariants');
    const colorSelect = document.getElementById('productColor');
    const talleSelect = document.getElementById('productTalle');
    const colorLabel = document.getElementById('productColorLabel');
    const talleLabel = document.getElementById('productTalleLabel');

    if (!variantsContainer) return;

    if (product.tipo === 'DIGITAL_PACK') {
      variantsContainer.hidden = true;
      if (productStockNotice) productStockNotice.hidden = true;
      return;
    }

    variantsContainer.hidden = false;
    const esRemera = Boolean(
      product.categoriaComercial === 'TEXTIL' || product.remera || String(product.name || '').toLowerCase().includes('remera')
    );
    const esTaza = Boolean(!esRemera && (product.categoriaComercial === 'TAZA' || product.taza || String(product.name || '').toLowerCase().includes('taza')));

    const catInsumoBuscada = esTaza ? 'TAZA' : (tecnica === 'DTF' ? 'TEXTIL_DTF' : 'TEXTIL_SUBLIMACION');
    const variantesBackend = (cachedInsumos || []).filter((i) => i.categoria === catInsumoBuscada);

    const customVariants = product.fotosPorColor
      ? Object.keys(product.fotosPorColor).filter((k) => k && k.trim())
      : [];

    if (variantesBackend.length > 0 && esRemera) {
      const colores = [...new Set(variantesBackend.map((v) => v.color).filter(Boolean))];
      const talles = [...new Set(variantesBackend.map((v) => v.talle).filter(Boolean))];
      if (colorLabel) colorLabel.textContent = 'Color';
      if (colorSelect && colores.length > 0) {
        colorSelect.innerHTML = colores
          .map((c, idx) => `<option value="${escapeAttr(c)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(c)}</option>`)
          .join('');
      }
      if (talleLabel) talleLabel.textContent = 'Talle';
      if (talleSelect && talles.length > 0) {
        talleSelect.innerHTML = talles
          .map((t, idx) => `<option value="${escapeAttr(t)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(t)}</option>`)
          .join('');
      }
      const actualizarAvisoStockVariante = () => {
        const match = variantesBackend.find(
          (v) => (!colorSelect || v.color === colorSelect.value) && (!talleSelect || v.talle === talleSelect.value)
        );
        if (productStockNotice) {
          productStockNotice.hidden = !(match ? match.disponibleBajoProduccion : product.disponibleBajoProduccion);
        }
      };
      if (colorSelect) colorSelect.onchange = actualizarAvisoStockVariante;
      if (talleSelect) talleSelect.onchange = actualizarAvisoStockVariante;
      actualizarAvisoStockVariante();
      return;
    }

    if (customVariants.length > 0) {
      if (colorLabel) colorLabel.textContent = esRemera ? 'Color' : 'Variante / Color';
      if (colorSelect) {
        colorSelect.innerHTML = customVariants
          .map((v, idx) => `<option value="${escapeAttr(v)}" ${idx === 0 ? 'selected' : ''}>${escapeHtml(v)}</option>`)
          .join('');
      }
    } else if (esRemera) {
      if (colorLabel) colorLabel.textContent = 'Color';
      if (colorSelect) {
        colorSelect.innerHTML =
          tecnica === 'DTF'
            ? '<option value="Negro" selected>Negro</option><option value="Blanco">Blanco</option><option value="Azul Marino">Azul Marino</option>'
            : '<option value="Blanco" selected>Blanco</option><option value="Gris Melange">Gris Melange</option><option value="Crema">Crema</option>';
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

    if (esRemera) {
      if (talleLabel) talleLabel.textContent = 'Talle';
      if (talleSelect) {
        talleSelect.innerHTML =
          '<option value="S">S</option><option value="M" selected>M</option><option value="L">L</option><option value="XL">XL</option><option value="XXL">XXL</option>';
      }
    } else if (esTaza) {
      if (talleLabel) talleLabel.textContent = 'Tamaño';
      if (talleSelect) {
        talleSelect.innerHTML = '<option value="Estándar (11 oz)" selected>Estándar (11 oz)</option><option value="Grande (15 oz)">Grande (15 oz)</option>';
      }
    } else {
      if (talleLabel) talleLabel.textContent = 'Tamaño';
      if (talleSelect) {
        talleSelect.innerHTML = '<option value="Estándar" selected>Estándar</option><option value="Grande">Grande</option>';
      }
    }

    if (colorSelect) {
      colorSelect.onchange = () => {
        const colorVal = colorSelect.value;
        if (colorVal && product.fotosPorColor && product.fotosPorColor[colorVal] && productDetailVisual) {
          productDetailVisual.innerHTML = `<img src="${escapeAttr(product.fotosPorColor[colorVal])}" alt="${escapeAttr(product.name)}" style="width:100%;height:100%;object-fit:cover;border-radius:12px;">`;
        } else if (productDetailVisual && typeof window.productVisual === 'function') {
          productDetailVisual.innerHTML = window.productVisual(product);
        }
      };
    }

    if (productStockNotice) {
      productStockNotice.hidden = !product.disponibleBajoProduccion;
    }
  }

  async function openProductDetail(id) {
    const catalogProducts = window.catalogProducts || [];
    const product = catalogProducts.find((p) => p.id === id);
    if (!product || !productOverlay) return;

    currentProduct = product;
    if (productForm) productForm.reset();
    if (productFormMsg) productFormMsg.textContent = '';

    await ensureConfigDataLoaded();

    const money = window.money || ((n) => '$' + n);
    const productVisual = window.productVisual || (() => '');
    const CATEGORY_LABELS = window.CATEGORY_LABELS || {};
    const CATEGORY_COLORS = window.CATEGORY_COLORS || {};

    if (productDetailVisual) productDetailVisual.innerHTML = productVisual(product);
    if (productDetailCat) {
      productDetailCat.textContent = CATEGORY_LABELS[product.cat] || 'Sublimación';
      productDetailCat.style.background = CATEGORY_COLORS[product.cat] || '#D6336C';
    }
    if (productTitleEl) productTitleEl.textContent = product.name;
    if (productDetailDesc) productDetailDesc.textContent = product.desc;
    if (productDetailPrice) productDetailPrice.textContent = money(product.price);

    const esPersonalizableTextil = isTextilPersonalizable(product);
    const esDigital = product.tipo === 'DIGITAL_PACK';

    if (configTecnicaEl) configTecnicaEl.hidden = !esPersonalizableTextil;
    if (configTarifaEl) configTarifaEl.hidden = !esPersonalizableTextil;
    if (configArchivosEl) configArchivosEl.hidden = !esPersonalizableTextil;

    const notasGroup = document.getElementById('productNotasGroup');
    if (notasGroup) notasGroup.hidden = esDigital;

    let tecnicaInicial = product.tecnicaDefault === 'DTF' ? 'DTF' : 'SUBLIMACION';
    if (tecnicaSelect && esPersonalizableTextil) {
      tecnicaSelect.value = tecnicaInicial;
      updateTecnicaHint(tecnicaInicial);
      refreshTarifasPorTecnica(tecnicaInicial);
    }

    populateVariants(product, tecnicaInicial);

    const btnSubmit = document.getElementById('productSubmitBtn');
    if (btnSubmit) {
      btnSubmit.textContent = esPersonalizableTextil ? 'Confirmar y agregar' : 'Agregar al carrito';
    }

    productOverlay.hidden = false;
  }

  function closeProductDetail() {
    if (productOverlay) productOverlay.hidden = true;
    currentProduct = null;
  }

  function findMatchedInsumoBaseId(product, tecnica, colorVal, talleVal) {
    if (!Array.isArray(cachedInsumos) || product.tipo === 'DIGITAL_PACK') {
      return product.insumoBaseId || null;
    }
    const esTaza = Boolean(product.categoriaComercial === 'TAZA' || product.taza);
    const cat = esTaza ? 'TAZA' : (tecnica === 'DTF' ? 'TEXTIL_DTF' : 'TEXTIL_SUBLIMACION');
    const match = cachedInsumos.find(
      (i) => i.categoria === cat && (!colorVal || i.color === colorVal) && (!talleVal || i.talle === talleVal)
    );
    return match ? Number(match.id) : (product.insumoBaseId || null);
  }

  async function subirArchivoSimple(file, cara) {
    const fd = new FormData();
    fd.append('file', file);
    const res = await fetch(`/api/publico/disenos/upload?cara=${encodeURIComponent(cara)}`, {
      method: 'POST',
      body: fd
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'No se pudo subir el diseño.');
    return data;
  }

  async function subirArchivosDobleCara(frenteFile, espaldaFile) {
    const fd = new FormData();
    fd.append('frente', frenteFile);
    fd.append('espalda', espaldaFile);
    const res = await fetch('/api/publico/disenos/upload-doble-cara', {
      method: 'POST',
      body: fd
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'No se pudieron subir ambos diseños.');
    return data;
  }

  if (tecnicaSelect) {
    tecnicaSelect.addEventListener('change', () => {
      const tecnica = tecnicaSelect.value === 'DTF' ? 'DTF' : 'SUBLIMACION';
      updateTecnicaHint(tecnica);
      refreshTarifasPorTecnica(tecnica);
      if (currentProduct) {
        populateVariants(currentProduct, tecnica);
      }
    });
  }

  if (tarifaSelect) {
    tarifaSelect.addEventListener('change', () => {
      updateTarifaUi(getSelectedTarifa());
    });
  }

  if (productClose) productClose.addEventListener('click', closeProductDetail);
  if (productOverlay) {
    productOverlay.addEventListener('click', (e) => {
      if (e.target === productOverlay) closeProductDetail();
    });
  }
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && productOverlay && !productOverlay.hidden) {
      closeProductDetail();
    }
  });

  if (productForm) {
    productForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      if (!currentProduct) return;

      const btnSubmit = document.getElementById('productSubmitBtn');
      try {
        if (btnSubmit) btnSubmit.disabled = true;
        if (productFormMsg) productFormMsg.textContent = '';

        const esPersonalizableTextil = isTextilPersonalizable(currentProduct);
        const esRemera = Boolean(
          currentProduct.categoriaComercial === 'TEXTIL' || currentProduct.remera || String(currentProduct.name || '').toLowerCase().includes('remera')
        );
        const esTaza = Boolean(!esRemera && (currentProduct.categoriaComercial === 'TAZA' || currentProduct.taza));

        const elColor = document.getElementById('productColor');
        const elTalle = document.getElementById('productTalle');
        const colorVal = elColor && elColor.value ? elColor.value : (esRemera ? 'Blanco' : 'Estándar');
        const talleVal = elTalle && elTalle.value ? elTalle.value : (esRemera ? 'M' : 'Estándar');
        const tecnica = esPersonalizableTextil && tecnicaSelect ? tecnicaSelect.value : 'NONE';
        const tarifa = esPersonalizableTextil ? getSelectedTarifa() : null;
        const requiereDosCaras = isDobleCaraTarifa(tarifa);

        let unitDesign = { archivoClave: null, archivoNombre: null, notas: '' };
        let subioArchivosDirectos = false;

        if (esPersonalizableTextil) {
          if (requiereDosCaras) {
            const fFrente = fileFrenteInput && fileFrenteInput.files ? fileFrenteInput.files[0] : null;
            const fEspalda = fileEspaldaInput && fileEspaldaInput.files ? fileEspaldaInput.files[0] : null;
            if ((fFrente && !fEspalda) || (!fFrente && fEspalda)) {
              if (productFormMsg) {
                productFormMsg.style.color = '#D6336C';
                productFormMsg.textContent = 'Para Frente + espalda debés adjuntar ambos archivos (FRENTE y ESPALDA).';
              }
              return;
            }
            if (fFrente && fEspalda) {
              if (productFormMsg) {
                productFormMsg.style.color = '#0E5A6B';
                productFormMsg.textContent = 'Subiendo diseños Frente y Espalda...';
              }
              const subidos = await subirArchivosDobleCara(fFrente, fEspalda);
              unitDesign.archivoClaveFrente = subidos.frente.storageKey;
              unitDesign.archivoNombreFrente = subidos.frente.nombreOriginal;
              unitDesign.archivoClaveEspalda = subidos.espalda.storageKey;
              unitDesign.archivoNombreEspalda = subidos.espalda.nombreOriginal;
              subioArchivosDirectos = true;
            }
          } else {
            const fUnica = fileUnicaInput && fileUnicaInput.files ? fileUnicaInput.files[0] : null;
            if (fUnica) {
              if (productFormMsg) {
                productFormMsg.style.color = '#0E5A6B';
                productFormMsg.textContent = 'Subiendo archivo de diseño...';
              }
              const subido = await subirArchivoSimple(fUnica, 'UNICA');
              unitDesign.archivoClave = subido.storageKey;
              unitDesign.archivoNombre = subido.nombreOriginal;
              unitDesign.cara = 'UNICA';
              subioArchivosDirectos = true;
            }
          }
        }

        const notasValue = productNotas ? productNotas.value.trim() : '';
        const labelVariante =
          currentProduct.tipo === 'DIGITAL_PACK'
            ? 'Pack Digital'
            : esRemera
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

        const precioInicial = tarifa ? Number(tarifa.precioTramo1) : Number(currentProduct.price || 0);
        const insumoBaseId = findMatchedInsumoBaseId(currentProduct, tecnica, colorVal, talleVal);
        const cartItemId = `${currentProduct.id}-${Date.now()}`;

        window.mzCart.addToCart({
          cartItemId: cartItemId,
          productId: currentProduct.id,
          nombre: currentProduct.name,
          precio: precioInicial,
          precioListaUnitario: precioInicial,
          precioMayorista: currentProduct.precioMayorista || null,
          cantidadMinimaMayorista: currentProduct.cantidadMinimaMayorista || 10,
          icon: currentProduct.icon,
          foto: fotoVariante,
          cat: currentProduct.cat,
          tipo: currentProduct.tipo,
          categoriaComercial: currentProduct.categoriaComercial,
          tecnica: tecnica,
          tarifaEstampadoId: tarifa ? Number(tarifa.id) : null,
          nombreEstampa: tarifa ? tarifa.nombreEstampa : null,
          medidaCm: tarifa ? tarifa.medidaCm : null,
          requiereDosCaras: requiereDosCaras,
          insumoBaseId: insumoBaseId,
          disponibleBajoProduccion: currentProduct.disponibleBajoProduccion,
          remera: esRemera,
          taza: esTaza,
          cantidad: 1,
          talle: currentProduct.tipo === 'DIGITAL_PACK' ? null : talleVal,
          color: currentProduct.tipo === 'DIGITAL_PACK' ? null : colorVal,
          notas: notasFinales,
          unidades: [unitDesign]
        });

        const irAEditor = !subioArchivosDirectos && (currentProduct.cat === 'insumo' || currentProduct.personalizable || currentProduct.basico) && currentProduct.tipo !== 'DIGITAL_PACK';
        closeProductDetail();
        window.mzCart.saveCart();

        if (irAEditor) {
          window.location.href = `/editor?item=${cartItemId}&cara=FRENTE`;
        } else {
          window.location.href = '/carrito';
        }
      } catch (err) {
        if (productFormMsg) {
          productFormMsg.style.color = '#D6336C';
          productFormMsg.textContent = err.message || 'No se pudo agregar al carrito.';
        } else {
          alert('Hubo un error al agregar al carrito: ' + err.message);
        }
      } finally {
        if (btnSubmit) btnSubmit.disabled = false;
      }
    });
  }

  window.openProductDetail = openProductDetail;
  window.closeProductDetail = closeProductDetail;
})();
