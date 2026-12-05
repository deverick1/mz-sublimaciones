/* ============================================================
   MZ Sublimaciones — Gestión de Packs PDFs (Diseños Listos - ADMIN)
   ============================================================ */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.PacksPdfAdmin = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const EXTENSIONES_PACK_PERMITIDAS = Object.freeze([
    '.tar.gz',
    '.tgz',
    '.gz',
    '.7z',
    '.rar',
    '.zip',
    '.pdf'
  ]);

  function esArchivoPackValido(nombreArchivo) {
    const clean = String(nombreArchivo || '').trim().toLowerCase();
    if (!clean) {
      return { valido: false, extension: '', etiquetaFormato: '' };
    }
    const ext = EXTENSIONES_PACK_PERMITIDAS.find((item) => clean.endsWith(item)) || '';
    if (!ext) {
      return { valido: false, extension: '', etiquetaFormato: '' };
    }
    const etiquetaFormato = ext === '.tar.gz' || ext === '.tgz' || ext === '.gz'
      ? 'GZ'
      : ext.replace(/^\./, '').toUpperCase();
    return { valido: true, extension: ext, etiquetaFormato: etiquetaFormato };
  }

  function formatearTamanoArchivo(bytes) {
    const val = Number(bytes || 0);
    if (!Number.isFinite(val) || val <= 0) return '—';
    if (val < 1024) return `${val} B`;
    if (val < 1024 * 1024) return `${(val / 1024).toFixed(1)} KB`;
    return `${(val / (1024 * 1024)).toFixed(2)} MB`;
  }

  function filtrarPacksPdfAdmin(packs, filtros) {
    const lista = Array.isArray(packs) ? packs : [];
    const opts = filtros || {};
    const q = String(opts.query || '').trim().toLowerCase();
    const estado = String(opts.estado || 'TODOS').trim().toUpperCase();

    return lista.filter((item) => {
      if (!item || item.activo === false) return false;

      if (estado === 'PUBLICADOS' && item.publicado !== true) return false;
      if (estado === 'BORRADORES' && item.publicado === true) return false;

      if (q) {
        const nombre = String(item.nombre || '').toLowerCase();
        const desc = String(item.descripcion || '').toLowerCase();
        const archivo = String(item.archivoDigitalNombre || '').toLowerCase();
        if (!nombre.includes(q) && !desc.includes(q) && !archivo.includes(q)) {
          return false;
        }
      }

      return true;
    });
  }

  function validarFormularioPack(datos) {
    const d = datos || {};
    const nombre = String(d.nombre || '').trim();
    const descripcion = String(d.descripcion || '').trim();
    const precio = Number(d.precioFijo);
    const esEdicion = Boolean(d.esEdicion);
    const tieneFotoNueva = Boolean(d.tieneFotoNueva);
    const tieneFotoExistente = Boolean(d.tieneFotoExistente);
    const nombreArchivoNuevo = String(d.nombreArchivoNuevo || '').trim();
    const tieneArchivoExistente = Boolean(d.tieneArchivoExistente);

    if (!nombre) {
      return {
        valido: false,
        campoId: 'packNombre',
        mensaje: 'Ingresá el nombre del Pack PDF.'
      };
    }

    if (!descripcion) {
      return {
        valido: false,
        campoId: 'packDescripcion',
        mensaje: 'Ingresá una descripción del contenido del pack.'
      };
    }

    if (!Number.isFinite(precio) || precio <= 0) {
      return {
        valido: false,
        campoId: 'packPrecio',
        mensaje: 'Ingresá un precio válido mayor a cero.'
      };
    }

    if (!tieneFotoNueva && (!esEdicion || !tieneFotoExistente)) {
      return {
        valido: false,
        campoId: 'packFoto',
        mensaje: 'Cargá una foto de muestra (PNG, JPG o WEBP) para el catálogo.'
      };
    }

    if (nombreArchivoNuevo) {
      const check = esArchivoPackValido(nombreArchivoNuevo);
      if (!check.valido) {
        return {
          valido: false,
          campoId: 'packArchivo',
          mensaje: 'Solo se admiten archivos .pdf, .zip, .rar, .7z o .gz/.tar.gz.'
        };
      }
    } else if (!esEdicion || !tieneArchivoExistente) {
      return {
        valido: false,
        campoId: 'packArchivo',
        mensaje: 'Seleccioná el archivo descargable (.pdf, .zip, .rar, .7z o .tar.gz).'
      };
    }

    return { valido: true, campoId: null, mensaje: '' };
  }

  if (typeof document !== 'undefined') {
    let filtroEstadoPacks = 'TODOS';
    let packEditId = null;
    let packEditSnapshot = null;
    let packDrawerActualId = null;

    function escapeHtml(str) {
      if (!str) return '';
      return String(str).replace(/[&<>"']/g, (m) => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      })[m]);
    }

    function escapeAttr(str) {
      return escapeHtml(str);
    }

    function getListaActual() {
      return Array.isArray(window.packsPdfData)
        ? window.packsPdfData
        : (typeof packsPdfData !== 'undefined' ? packsPdfData : []);
    }

    function actualizarKpisPacks(lista) {
      const activos = (Array.isArray(lista) ? lista : []).filter((p) => p && p.activo !== false);
      const publicados = activos.filter((p) => p.publicado === true).length;
      const borradores = activos.length - publicados;

      const totalEl = document.getElementById('packsTotal');
      const pubEl = document.getElementById('packsPublicados');
      const borEl = document.getElementById('packsBorradores');
      const badgeEl = document.getElementById('navBadgePacks');

      if (totalEl) totalEl.textContent = String(activos.length);
      if (pubEl) pubEl.textContent = String(publicados);
      if (borEl) borEl.textContent = String(borradores);
      if (badgeEl) {
        if (activos.length > 0) {
          badgeEl.textContent = String(activos.length);
          badgeEl.hidden = false;
        } else {
          badgeEl.hidden = true;
        }
      }
    }

    function renderPacksPdf() {
      const grid = document.getElementById('packsGrid');
      const listaActual = getListaActual();
      actualizarKpisPacks(listaActual);
      if (!grid) return;

      const q = document.getElementById('packsSearch')?.value || '';
      const filtrados = filtrarPacksPdfAdmin(listaActual, {
        query: q,
        estado: filtroEstadoPacks
      });

      grid.replaceChildren();

      if (filtrados.length === 0) {
        const emptyEl = document.createElement('div');
        emptyEl.className = 'variantes-empty';
        const hayFiltroActivo = Boolean(q.trim()) || filtroEstadoPacks !== 'TODOS';
        emptyEl.textContent = hayFiltroActivo
          ? 'No se encontraron Packs PDFs que coincidan con el filtro.'
          : 'Todavía no hay Packs PDFs cargados. Usá "+ Agregar Pack PDF" para crear el primero en Diseños listos.';
        grid.appendChild(emptyEl);
        return;
      }

      const itemsWrap = document.createElement('div');
      itemsWrap.className = 'stock-items';

      filtrados.forEach((p) => {
        const formato = esArchivoPackValido(p.archivoDigitalNombre);
        const badgeFormato = formato.valido ? formato.etiquetaFormato : 'DIGITAL';
        const publicado = p.publicado === true;
        const archivoResumen = p.tieneArchivoDigital
          ? `${p.archivoDigitalNombre || 'Pack adjunto'} (${formatearTamanoArchivo(p.archivoDigitalTamanoBytes)})`
          : 'Sin archivo adjunto';

        const card = document.createElement('button');
        card.type = 'button';
        card.className = 'stock-card clickable pack-card';
        card.innerHTML = `
          ${p.imagenPortadaUrl
            ? `<span class="pack-card-cover"><img src="${escapeAttr(p.imagenPortadaUrl)}" alt="Muestra de ${escapeAttr(p.nombre)}"></span>`
            : `<span class="pack-card-cover pack-card-cover--empty"><i data-lucide="file-archive" aria-hidden="true"></i></span>`
          }
          <span class="top-row">
            <span>
              <span class="name">${escapeHtml(p.nombre)}</span>
              <span class="unit">${escapeHtml(badgeFormato)} · ${escapeHtml(formatearTamanoArchivo(p.archivoDigitalTamanoBytes))}</span>
            </span>
            <span class="pack-status-pill ${publicado ? 'is-published' : 'is-draft'}">${publicado ? 'Publicado' : 'Borrador'}</span>
          </span>
          <span class="pack-card-desc">${escapeHtml(p.descripcion || 'Sin descripción.')}</span>
          <span class="stock-card-tags">
            <span class="stock-tag-badge stock-tag-badge--etiqueta">Diseños listos</span>
            <span class="stock-tag-badge pack-format-badge">${escapeHtml(badgeFormato)}</span>
          </span>
          <span class="pack-file-chip" title="${escapeAttr(archivoResumen)}">
            <i data-lucide="paperclip" aria-hidden="true"></i>
            <span>${escapeHtml(archivoResumen)}</span>
          </span>
          <span class="price-row"><span>Precio</span><b>${fmtMoney(p.precioFijo || 0)}</b></span>
        `;
        card.addEventListener('click', () => openPackPdfDrawer(p.id));
        itemsWrap.appendChild(card);
      });

      grid.appendChild(itemsWrap);
      if (typeof window.mzRenderIcons === 'function') window.mzRenderIcons();
    }

    const packDrawer = document.getElementById('packPdfDrawer');
    const packDrawerOverlay = document.getElementById('packPdfDrawerOverlay');

    function openPackPdfDrawer(id) {
      const lista = getListaActual();
      const pack = lista.find((x) => Number(x.id) === Number(id));
      if (!pack) return;

      packDrawerActualId = pack.id;
      const formato = esArchivoPackValido(pack.archivoDigitalNombre);
      const badgeFormato = formato.valido ? formato.etiquetaFormato : 'Digital';

      const nombreEl = document.getElementById('packPdfDrawerNombre');
      const formatoEl = document.getElementById('packPdfDrawerFormato');
      const precioEl = document.getElementById('packPdfDrawerPrecio');
      const badgeEl = document.getElementById('packPdfDrawerEstadoBadge');
      const fotoWrap = document.getElementById('packPdfDrawerFotoWrap');
      const fotoImg = document.getElementById('packPdfDrawerFoto');
      const fotoEmpty = document.getElementById('packPdfDrawerFotoEmpty');
      const detalleEl = document.getElementById('packPdfDrawerDetalle');
      const toggleEl = document.getElementById('packPdfPublicarToggle');

      if (nombreEl) nombreEl.textContent = pack.nombre || 'Pack PDF';
      if (formatoEl) formatoEl.textContent = `Pack ${badgeFormato} · Catálogo Diseños listos`;
      if (precioEl) precioEl.textContent = fmtMoney(pack.precioFijo || 0);
      if (badgeEl) {
        badgeEl.textContent = pack.publicado ? 'Publicado' : 'Borrador';
        badgeEl.className = `status ${pack.publicado ? 's-entregado' : 's-pendiente'}`;
      }

      if (pack.imagenPortadaUrl && fotoWrap && fotoImg) {
        fotoImg.src = pack.imagenPortadaUrl;
        fotoWrap.style.display = 'flex';
        if (fotoEmpty) fotoEmpty.style.display = 'none';
        fotoImg.onclick = () => openLightbox(pack.imagenPortadaUrl);
      } else {
        if (fotoWrap) fotoWrap.style.display = 'none';
        if (fotoEmpty) fotoEmpty.style.display = 'block';
      }

      if (detalleEl) {
        detalleEl.innerHTML =
          detailRow('Catálogo destino', 'Diseños listos') +
          detailRow('Descripción', escapeHtml(pack.descripcion || 'Sin descripción')) +
          detailRow('Archivo', pack.tieneArchivoDigital ? escapeHtml(pack.archivoDigitalNombre || 'Adjunto') : 'Sin archivo adjunto') +
          detailRow('Formato', escapeHtml(badgeFormato)) +
          detailRow('Tamaño', escapeHtml(formatearTamanoArchivo(pack.archivoDigitalTamanoBytes)));
      }

      if (toggleEl) {
        toggleEl.checked = pack.publicado === true;
        toggleEl.onchange = async () => {
          const quierePublicar = toggleEl.checked;
          if (quierePublicar && !pack.tieneArchivoDigital) {
            toggleEl.checked = false;
            window.mostrarAvisoAdmin?.('No podés publicar este pack sin subir primero un archivo PDF o comprimido válido.', 'error');
            return;
          }
          try {
            await apiPut(`/api/admin/packs-digitales/${pack.id}`, {
              nombre: pack.nombre,
              descripcion: pack.descripcion,
              precioFijo: pack.precioFijo,
              costoFijo: pack.costoFijo ?? 0,
              publicado: quierePublicar
            });
            await window.cargarPacksPdf();
            renderPacksPdf();
            openPackPdfDrawer(pack.id);
          } catch (err) {
            toggleEl.checked = !quierePublicar;
            window.mostrarAvisoAdmin?.(err.message || 'No se pudo actualizar el estado de publicación del pack.', 'error');
          }
        };
      }

      if (typeof window.openAdminDrawer === 'function') {
        window.openAdminDrawer(packDrawer, packDrawerOverlay);
      } else {
        packDrawer?.classList.add('open');
        packDrawerOverlay?.classList.add('open');
      }
    }

    function closePackPdfDrawer() {
      if (typeof window.closeAdminDrawer === 'function') {
        window.closeAdminDrawer(packDrawer, packDrawerOverlay);
      } else {
        packDrawer?.classList.remove('open');
        packDrawerOverlay?.classList.remove('open');
      }
    }

    const addPackOverlay = document.getElementById('addPackPdfOverlay');

    function limpiarErroresModalPack() {
      const errorBox = document.getElementById('packPdfFormError');
      if (errorBox) {
        errorBox.textContent = '';
        errorBox.hidden = true;
      }
      document.querySelectorAll('#addPackPdfForm [aria-invalid="true"]').forEach((el) => {
        el.removeAttribute('aria-invalid');
      });
    }

    function mostrarErrorModalPack(mensaje, focusTarget) {
      const errorBox = document.getElementById('packPdfFormError');
      if (errorBox) {
        errorBox.textContent = mensaje;
        errorBox.hidden = false;
      }
      if (focusTarget) {
        focusTarget.setAttribute('aria-invalid', 'true');
        focusTarget.focus();
      }
    }

    function resetPackPdfForm() {
      document.getElementById('addPackPdfForm')?.reset();
      limpiarErroresModalPack();
      const wrap = document.getElementById('packFotoPreviewWrap');
      const img = document.getElementById('packFotoPreview');
      const fotoInput = document.getElementById('packFoto');
      const archivoInput = document.getElementById('packArchivo');
      const archivoInfo = document.getElementById('packArchivoActualInfo');
      const checkPub = document.getElementById('packPublicar');

      if (wrap) wrap.style.display = 'none';
      if (img) img.src = '';
      if (fotoInput) fotoInput.value = '';
      if (archivoInput) archivoInput.value = '';
      if (archivoInfo) {
        archivoInfo.textContent = '';
        archivoInfo.hidden = true;
      }
      if (checkPub) checkPub.checked = true;
      packEditSnapshot = null;
    }

    function fillPackPdfForm(pack) {
      packEditSnapshot = pack;
      const nombreEl = document.getElementById('packNombre');
      const descEl = document.getElementById('packDescripcion');
      const precioEl = document.getElementById('packPrecio');
      const checkPub = document.getElementById('packPublicar');
      const wrap = document.getElementById('packFotoPreviewWrap');
      const img = document.getElementById('packFotoPreview');
      const archivoInfo = document.getElementById('packArchivoActualInfo');

      if (nombreEl) nombreEl.value = pack.nombre || '';
      if (descEl) descEl.value = pack.descripcion || '';
      if (precioEl) precioEl.value = pack.precioFijo ?? '';
      if (checkPub) checkPub.checked = pack.publicado === true;

      if (pack.imagenPortadaUrl && wrap && img) {
        img.src = pack.imagenPortadaUrl;
        wrap.style.display = 'inline-block';
      } else if (wrap) {
        wrap.style.display = 'none';
      }

      if (archivoInfo) {
        if (pack.tieneArchivoDigital) {
          archivoInfo.textContent = `Archivo actual: ${pack.archivoDigitalNombre} (${formatearTamanoArchivo(pack.archivoDigitalTamanoBytes)}). Seleccioná otro solo si querés reemplazarlo.`;
          archivoInfo.hidden = false;
        } else {
          archivoInfo.textContent = '';
          archivoInfo.hidden = true;
        }
      }
    }

    function openAddPackPdfModal(idToEdit) {
      const titulo = document.getElementById('addPackPdfTitle');
      const submitBtn = document.getElementById('addPackPdfSubmitBtn');

      if (idToEdit) {
        const lista = getListaActual();
        const pack = lista.find((x) => Number(x.id) === Number(idToEdit));
        if (!pack) return;
        packEditId = pack.id;
        resetPackPdfForm();
        fillPackPdfForm(pack);
        if (titulo) titulo.textContent = 'Editar Pack PDF';
        if (submitBtn) submitBtn.textContent = 'Guardar cambios';
      } else {
        packEditId = null;
        resetPackPdfForm();
        if (titulo) titulo.textContent = 'Agregar Pack PDF';
        if (submitBtn) submitBtn.textContent = 'Guardar Pack PDF';
      }

      if (typeof window.openAdminDialog === 'function') {
        window.openAdminDialog(addPackOverlay);
      } else {
        addPackOverlay?.showModal?.();
      }
      if (typeof window.mzRenderIcons === 'function') window.mzRenderIcons();
      document.getElementById('packNombre')?.focus();
    }

    function closeAddPackPdfModal() {
      if (typeof window.closeAdminDialog === 'function') {
        window.closeAdminDialog(addPackOverlay);
      } else {
        addPackOverlay?.close?.();
      }
      packEditId = null;
      packEditSnapshot = null;
    }

    document.getElementById('packsSearch')?.addEventListener('input', renderPacksPdf);

    document.getElementById('packsEstadoFilters')?.addEventListener('click', (e) => {
      const btn = e.target.closest('.pill[data-pack-estado]');
      if (!btn) return;
      filtroEstadoPacks = btn.dataset.packEstado || 'TODOS';
      document.querySelectorAll('#packsEstadoFilters .pill').forEach((p) => {
        const active = p === btn;
        p.classList.toggle('active', active);
        p.setAttribute('aria-pressed', String(active));
      });
      renderPacksPdf();
    });

    document.getElementById('openAddPackPdfBtn')?.addEventListener('click', () => openAddPackPdfModal());
    document.getElementById('addPackPdfClose')?.addEventListener('click', closeAddPackPdfModal);
    addPackOverlay?.addEventListener('close', () => {
      addPackOverlay.returnValue = '';
      packEditId = null;
      packEditSnapshot = null;
    });
    document.getElementById('packPdfDrawerClose')?.addEventListener('click', closePackPdfDrawer);
    packDrawerOverlay?.addEventListener('click', closePackPdfDrawer);

    document.getElementById('packPdfDrawerEditar')?.addEventListener('click', () => {
      if (!packDrawerActualId) return;
      openAddPackPdfModal(packDrawerActualId);
    });

    document.getElementById('packPdfDrawerEliminar')?.addEventListener('click', async () => {
      if (!packDrawerActualId) return;
      const lista = getListaActual();
      const pack = lista.find((x) => Number(x.id) === Number(packDrawerActualId));
      const ok = await window.confirmarAccionAdmin({
        titulo: 'Eliminar Pack PDF',
        mensaje: `¿Eliminar "${pack ? pack.nombre : 'este pack'}" de Packs PDFs?`,
        textoConfirmar: 'Eliminar pack',
        peligro: true
      });
      if (!ok) return;

      try {
        await apiDelete(`/api/admin/packs-digitales/${packDrawerActualId}`);
        closePackPdfDrawer();
        await window.cargarPacksPdf();
        renderPacksPdf();
      } catch (err) {
        window.mostrarAvisoAdmin?.(err.message || 'No se pudo eliminar el Pack PDF.', 'error');
      }
    });

    ['packNombre', 'packDescripcion', 'packPrecio'].forEach((id) => {
      document.getElementById(id)?.addEventListener('input', (e) => {
        e.target.removeAttribute('aria-invalid');
        limpiarErroresModalPack();
      });
    });

    document.getElementById('packFoto')?.addEventListener('change', (e) => {
      e.target.removeAttribute('aria-invalid');
      limpiarErroresModalPack();
    });

    document.getElementById('packArchivo')?.addEventListener('change', (e) => {
      const input = e.target;
      input.removeAttribute('aria-invalid');
      limpiarErroresModalPack();
      const file = input.files?.[0];
      if (!file) return;
      const check = esArchivoPackValido(file.name);
      if (!check.valido) {
        mostrarErrorModalPack(
          'Formato no permitido. Solo podés subir un archivo .pdf, .zip, .rar, .7z o .gz/.tar.gz.',
          input
        );
        input.value = '';
      }
    });

    document.getElementById('addPackPdfForm')?.addEventListener('submit', async (e) => {
      e.preventDefault();
      limpiarErroresModalPack();

      const nombreEl = document.getElementById('packNombre');
      const descEl = document.getElementById('packDescripcion');
      const precioEl = document.getElementById('packPrecio');
      const fotoInput = document.getElementById('packFoto');
      const archivoInput = document.getElementById('packArchivo');
      const submitBtn = document.getElementById('addPackPdfSubmitBtn');

      const nombre = nombreEl?.value.trim() || '';
      const descripcion = descEl?.value.trim() || '';
      const precioVal = precioEl?.value;
      const precioFijo = precioVal !== '' ? Number(precioVal) : NaN;
      const publicarEnTienda = document.getElementById('packPublicar')?.checked === true;
      const fotoFile = fotoInput?.files?.[0] || null;
      const archivoFile = archivoInput?.files?.[0] || null;
      const esEdicion = Boolean(packEditId);

      const validacion = validarFormularioPack({
        nombre,
        descripcion,
        precioFijo,
        esEdicion,
        tieneFotoNueva: Boolean(fotoFile),
        tieneFotoExistente: Boolean(packEditSnapshot?.imagenPortadaUrl),
        nombreArchivoNuevo: archivoFile ? archivoFile.name : '',
        tieneArchivoExistente: Boolean(packEditSnapshot?.tieneArchivoDigital)
      });

      if (!validacion.valido) {
        mostrarErrorModalPack(validacion.mensaje, document.getElementById(validacion.campoId));
        return;
      }

      if (submitBtn) submitBtn.disabled = true;
      let createdPackId = null;

      try {
        let targetId = packEditId;
        const costoBase = packEditSnapshot?.costoFijo ?? 0;

        if (!esEdicion) {
          const creado = await apiPost('/api/admin/packs-digitales', {
            nombre,
            descripcion,
            precioFijo,
            costoFijo: 0,
            publicado: false
          });
          targetId = creado.id;
          createdPackId = creado.id;
        }

        if (archivoFile) {
          const fdArchivo = new FormData();
          fdArchivo.append('file', archivoFile);
          await window.apiPostFormData(`/api/admin/packs-digitales/${targetId}/archivo`, fdArchivo);
        }

        if (fotoFile) {
          const fdFoto = new FormData();
          fdFoto.append('file', fotoFile);
          await window.apiPostFormData(`/api/admin/packs-digitales/${targetId}/portada`, fdFoto);
        }

        if (esEdicion || publicarEnTienda) {
          await apiPut(`/api/admin/packs-digitales/${targetId}`, {
            nombre,
            descripcion,
            precioFijo,
            costoFijo: costoBase,
            publicado: publicarEnTienda
          });
        }

        await window.cargarPacksPdf();
        renderPacksPdf();

        const toast = document.getElementById('packPdfToast');
        if (toast) {
          toast.textContent = esEdicion
            ? `${nombre}: pack actualizado en Diseños listos.`
            : `${nombre}: pack guardado${publicarEnTienda ? ' y publicado en Diseños listos' : ' como borrador'}.`;
          toast.classList.add('show');
          setTimeout(() => toast.classList.remove('show'), 3200);
        }

        if (esEdicion && packDrawer?.classList.contains('open')) {
          openPackPdfDrawer(targetId);
        }

        resetPackPdfForm();
        setTimeout(closeAddPackPdfModal, 700);
      } catch (err) {
        if (createdPackId) {
          try { await apiDelete(`/api/admin/packs-digitales/${createdPackId}`); } catch (ignore) {}
        }
        mostrarErrorModalPack(
          err?.message || 'No se pudo guardar el Pack PDF. Verificá los archivos e intentá de nuevo.',
          null
        );
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });

    window.renderPacksPdf = renderPacksPdf;
    window.openPackPdfDrawer = openPackPdfDrawer;
    window.closePackPdfDrawer = closePackPdfDrawer;
    window.openAddPackPdfModal = openAddPackPdfModal;
    window.closeAddPackPdfModal = closeAddPackPdfModal;

    renderPacksPdf();
  }

  return {
    EXTENSIONES_PACK_PERMITIDAS: EXTENSIONES_PACK_PERMITIDAS,
    esArchivoPackValido: esArchivoPackValido,
    formatearTamanoArchivo: formatearTamanoArchivo,
    filtrarPacksPdfAdmin: filtrarPacksPdfAdmin,
    validarFormularioPack: validarFormularioPack
  };
});
