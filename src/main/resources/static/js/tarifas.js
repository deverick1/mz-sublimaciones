/* ============================================================
   MZ Sublimaciones — Gestión de Tarifas / Dimensiones (ADMIN)
   ============================================================ */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.TarifasAdmin = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const MAX_PRECIO_BAJADA_PLANCHA = 10000000;

  function toNum(value) {
    const num = Number(value);
    return Number.isFinite(num) ? num : NaN;
  }

  function validarPrecioBajadaPlancha(value) {
    if (value == null || String(value).trim() === '') {
      return { valido: false, mensaje: 'Ingresá el precio de la bajada de plancha.' };
    }
    const num = toNum(value);
    if (!Number.isFinite(num) || num < 0) {
      return { valido: false, mensaje: 'El precio de la bajada de plancha debe ser mayor o igual a $0.' };
    }
    if (num > MAX_PRECIO_BAJADA_PLANCHA) {
      return { valido: false, mensaje: 'El precio de la bajada de plancha no puede superar $10.000.000.' };
    }
    return { valido: true, valor: Math.round((num + Number.EPSILON) * 100) / 100, mensaje: '' };
  }

  function validarTarifaPayload(payload) {
    if (!payload || (payload.tecnica !== 'SUBLIMACION' && payload.tecnica !== 'DTF')) {
      return { valido: false, mensaje: 'La técnica debe ser Sublimación o DTF.', campo: 'tarifaTecnica' };
    }
    if (payload.categoriaProducto !== 'TEXTIL' && payload.categoriaProducto !== 'TAZA') {
      return { valido: false, mensaje: 'La categoría debe ser Textil o Taza.', campo: 'tarifaCategoriaProducto' };
    }
    if (payload.categoriaProducto === 'TAZA' && payload.tecnica === 'DTF') {
      return { valido: false, mensaje: 'Las tarifas para tazas solo pueden usar Sublimación.', campo: 'tarifaTecnica' };
    }
    const medida = String(payload.medidaCm || '').trim();
    if (!medida) {
      return { valido: false, mensaje: 'Ingresá la medida física en centímetros (ej: 21 x 29.7).', campo: 'tarifaMedida' };
    }
    const nombre = String(payload.nombreEstampa || '').trim();
    if (!nombre) {
      return { valido: false, mensaje: 'Ingresá el nombre de la dimensión o estampa.', campo: 'tarifaNombre' };
    }
    const precio = toNum(payload.precioTramo1);
    if (!Number.isFinite(precio) || precio <= 0) {
      return { valido: false, mensaje: 'El precio debe ser mayor a cero.', campo: 'tarifaPrecio1' };
    }

    return { valido: true, mensaje: '', campo: null };
  }

  function construirPayloadTarifa(campos) {
    const tecnica = campos && campos.tecnica === 'DTF' ? 'DTF' : 'SUBLIMACION';
    return {
      tecnica: tecnica,
      categoriaProducto: campos && campos.categoriaProducto === 'TAZA' ? 'TAZA' : 'TEXTIL',
      nombreEstampa: String((campos && campos.nombreEstampa) || '').trim(),
      medidaCm: String((campos && campos.medidaCm) || '').trim(),
      precioTramo1: toNum(campos && campos.precioTramo1),
      activo: true
    };
  }

  function formatearTecnicaTarifa(tecnica) {
    return tecnica === 'DTF' ? 'DTF' : 'Sublimación';
  }

  function formatearCategoriaTarifa(categoriaProducto) {
    return categoriaProducto === 'TAZA' ? 'Taza' : 'Textil';
  }

  function formatearMedidaTarifa(medidaCm) {
    const rawMedida = String(medidaCm || '').trim();
    if (!rawMedida) return '';
    return /cm$/i.test(rawMedida) ? rawMedida : `${rawMedida} cm`;
  }

  function construirConfirmacionEliminarTarifa(tarifa) {
    const nombre = String((tarifa && tarifa.nombreEstampa) || 'Sin nombre').trim() || 'Sin nombre';
    const tecnicaLabel = formatearTecnicaTarifa(tarifa && tarifa.tecnica);
    const categoriaLabel = formatearCategoriaTarifa(tarifa && tarifa.categoriaProducto);
    const medidaLabel = formatearMedidaTarifa(tarifa && tarifa.medidaCm);
    const partes = [tecnicaLabel, categoriaLabel];
    if (medidaLabel) partes.push(medidaLabel);
    const detalle = partes.join(' · ');

    return {
      titulo: 'Eliminar tarifa',
      mensaje: `¿Eliminar la tarifa "${nombre}" (${detalle})? Dejará de estar disponible en el catálogo, el editor y la calculadora. Los pedidos ya registrados no se verán afectados.`,
      textoCancelar: 'Cancelar',
      textoConfirmar: 'Eliminar tarifa',
      peligro: true
    };
  }

  function construirEtiquetaAccionTarifa(accion, tarifa) {
    const nombre = String((tarifa && tarifa.nombreEstampa) || 'Sin nombre').trim() || 'Sin nombre';
    const tecnicaLabel = formatearTecnicaTarifa(tarifa && tarifa.tecnica);
    const categoriaLabel = formatearCategoriaTarifa(tarifa && tarifa.categoriaProducto);
    return `${accion} ${nombre} (${tecnicaLabel}, ${categoriaLabel})`;
  }

  if (typeof document !== 'undefined') {
    let filtroTecnica = 'TODAS';

    function formatMoneyLocal(val) {
      if (val == null || Number.isNaN(Number(val))) return '—';
      return typeof window.fmtMoney === 'function' ? window.fmtMoney(val) : `$${Number(val).toLocaleString('es-AR')}`;
    }

    function mostrarFeedbackTarifas(texto, isError) {
      const box = document.getElementById('tarifasFeedback');
      if (!box) return;
      if (!texto) {
        box.hidden = true;
        box.textContent = '';
        box.className = 'tarifas-feedback';
        return;
      }
      box.textContent = texto;
      box.className = 'tarifas-feedback ' + (isError ? 'is-error' : 'is-success');
      box.hidden = false;
    }

    const FORM_FIELD_IDS = ['tarifaTecnica', 'tarifaCategoriaProducto', 'tarifaMedida', 'tarifaNombre', 'tarifaPrecio1'];

    function limpiarErroresFormularioTarifa() {
      const errEl = document.getElementById('tarifaFormError');
      if (errEl) {
        errEl.hidden = true;
        errEl.textContent = '';
      }
      FORM_FIELD_IDS.forEach((id) => {
        document.getElementById(id)?.removeAttribute('aria-invalid');
      });
    }

    function setupDialogClosedByFallback(dialogEl) {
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
            dialogEl.close();
          }
        });
      }
    }

    function abrirDialogoTarifa(tarifa) {
      const dialog = document.getElementById('tarifaDialog');
      const form = document.getElementById('tarifaForm');
      const titleEl = document.getElementById('tarifaDialogTitle');
      if (!dialog || !form) return;

      setupDialogClosedByFallback(dialog);
      form.reset();
      limpiarErroresFormularioTarifa();

      const isEdit = Boolean(tarifa && tarifa.id != null);
      if (titleEl) {
        titleEl.textContent = isEdit
          ? `Editar tarifa: ${tarifa.nombreEstampa} (${tarifa.medidaCm})`
          : 'Nueva dimensión de estampa';
      }

      const idEl = document.getElementById('tarifaId');
      const tecEl = document.getElementById('tarifaTecnica');
      const categoriaEl = document.getElementById('tarifaCategoriaProducto');
      const medEl = document.getElementById('tarifaMedida');
      const nomEl = document.getElementById('tarifaNombre');
      const p1El = document.getElementById('tarifaPrecio1');

      if (idEl) idEl.value = isEdit ? String(tarifa.id) : '';
      const tecnicaVal = isEdit ? (tarifa.tecnica || 'SUBLIMACION') : 'SUBLIMACION';
      if (tecEl) {
        tecEl.value = tecnicaVal;
        tecEl.disabled = isEdit;
      }
      if (categoriaEl) {
        categoriaEl.value = isEdit && tarifa.categoriaProducto === 'TAZA' ? 'TAZA' : 'TEXTIL';
        categoriaEl.disabled = isEdit;
      }
      if (medEl) medEl.value = isEdit ? (tarifa.medidaCm || '') : '';
      if (nomEl) nomEl.value = isEdit ? (tarifa.nombreEstampa || '') : '';
      if (p1El) p1El.value = isEdit && tarifa.precioTramo1 != null ? String(tarifa.precioTramo1) : '';

      if (typeof dialog.showModal === 'function') {
        if (!dialog.open) dialog.showModal();
      } else {
        dialog.setAttribute('open', '');
      }
    }

    function sincronizarInputBajadaPlancha() {
      const input = document.getElementById('tarifaBajadaPlancha');
      if (!input) return;
      if (document.activeElement === input) return;
      if (window.precioBajadaPlanchaGlobal != null && Number.isFinite(Number(window.precioBajadaPlanchaGlobal))) {
        input.value = String(window.precioBajadaPlanchaGlobal);
      }
    }

    async function eliminarTarifa(tarifa, triggerBtn, rowIndex) {
      if (!tarifa || tarifa.id == null) return;
      if (typeof window.confirmarAccionAdmin !== 'function') return;

      const confirmado = await window.confirmarAccionAdmin(construirConfirmacionEliminarTarifa(tarifa));
      if (!confirmado) return;
      if (typeof window.apiDelete !== 'function') return;

      const row = triggerBtn && typeof triggerBtn.closest === 'function' ? triggerBtn.closest('tr') : null;
      const rowButtons = row ? Array.from(row.querySelectorAll('button')) : (triggerBtn ? [triggerBtn] : []);
      rowButtons.forEach((btn) => { btn.disabled = true; });

      const nombre = String(tarifa.nombreEstampa || 'Sin nombre').trim() || 'Sin nombre';

      try {
        await window.apiDelete(`/api/admin/tarifas/${encodeURIComponent(tarifa.id)}`);
        if (typeof window.cargarTarifas === 'function') {
          await window.cargarTarifas();
        }
        if (typeof window.cargarCalculadoraAdmin === 'function') {
          await window.cargarCalculadoraAdmin();
        }
        renderTarifas();

        const tbody = document.getElementById('tarifasTableBody');
        const remainingDeleteBtns = tbody ? Array.from(tbody.querySelectorAll('.tarifa-delete-btn')) : [];
        if (remainingDeleteBtns.length > 0) {
          const safeIndex = Math.max(0, Math.min(Number(rowIndex) || 0, remainingDeleteBtns.length - 1));
          remainingDeleteBtns[safeIndex]?.focus();
        } else {
          document.getElementById('openAddTarifaBtn')?.focus();
        }

        mostrarFeedbackTarifas(`Tarifa "${nombre}" eliminada correctamente.`, false);
      } catch (err) {
        rowButtons.forEach((btn) => {
          if (btn.isConnected) btn.disabled = false;
        });
        mostrarFeedbackTarifas((err && err.message) || 'No se pudo eliminar la tarifa.', true);
      }
    }

    function renderTarifas() {
      sincronizarInputBajadaPlancha();
      const tbody = document.getElementById('tarifasTableBody');
      if (!tbody) return;
      const lista = Array.isArray(window.tarifasData) ? window.tarifasData : [];
      const filtradas = filtroTecnica === 'TODAS'
        ? lista
        : lista.filter((t) => t && t.tecnica === filtroTecnica);

      tbody.replaceChildren();
      if (filtradas.length === 0) {
        const emptyTr = document.createElement('tr');
        const emptyTd = document.createElement('td');
        emptyTd.colSpan = 6;
        emptyTd.className = 'tarifas-empty-cell';
        emptyTd.textContent = 'No hay dimensiones registradas para el filtro seleccionado.';
        emptyTr.appendChild(emptyTd);
        tbody.appendChild(emptyTr);
        return;
      }

      filtradas.forEach((t, idx) => {
        const tr = document.createElement('tr');

        const thNombre = document.createElement('th');
        thNombre.scope = 'row';
        thNombre.className = 'tarifa-name-cell';
        thNombre.textContent = t.nombreEstampa || 'Sin nombre';

        const tdTecnica = document.createElement('td');
        const badge = document.createElement('span');
        const isDtf = t.tecnica === 'DTF';
        badge.className = 'tarifa-tech-badge ' + (isDtf ? 'is-dtf' : 'is-sub');
        badge.textContent = isDtf ? 'DTF' : 'Sublimación';
        tdTecnica.appendChild(badge);

        const tdCategoria = document.createElement('td');
        tdCategoria.textContent = formatearCategoriaTarifa(t.categoriaProducto);

        const tdMedida = document.createElement('td');
        tdMedida.className = 'tarifa-medida-cell';
        const medidaFormateada = formatearMedidaTarifa(t.medidaCm);
        tdMedida.textContent = medidaFormateada || '—';

        const tdPrecio = document.createElement('td');
        tdPrecio.className = 'tarifa-price-cell mono';
        tdPrecio.textContent = formatMoneyLocal(t.precioTramo1);

        const tdAction = document.createElement('td');
        tdAction.className = 'tarifa-action-cell';
        const actionsGroup = document.createElement('div');
        actionsGroup.className = 'tarifa-actions-group';

        const btnEdit = document.createElement('button');
        btnEdit.type = 'button';
        btnEdit.className = 'btn secondary btn-sm tarifa-edit-btn';
        btnEdit.textContent = 'Editar';
        btnEdit.setAttribute('aria-label', construirEtiquetaAccionTarifa('Editar', t));
        btnEdit.addEventListener('click', () => abrirDialogoTarifa(t));

        const btnDelete = document.createElement('button');
        btnDelete.type = 'button';
        btnDelete.className = 'btn danger btn-sm tarifa-delete-btn';
        btnDelete.textContent = 'Eliminar';
        btnDelete.setAttribute('aria-label', construirEtiquetaAccionTarifa('Eliminar', t));
        btnDelete.addEventListener('click', () => eliminarTarifa(t, btnDelete, idx));

        actionsGroup.append(btnEdit, btnDelete);
        tdAction.appendChild(actionsGroup);

        tr.append(thNombre, tdTecnica, tdCategoria, tdMedida, tdPrecio, tdAction);
        tbody.appendChild(tr);
      });
    }

    document.addEventListener('DOMContentLoaded', () => {
      document.getElementById('tarifasFilterPills')?.querySelectorAll('.pill').forEach((btn) => {
        btn.addEventListener('click', () => {
          document.querySelectorAll('#tarifasFilterPills .pill').forEach((p) => {
            const active = p === btn;
            p.classList.toggle('active', active);
            p.setAttribute('aria-pressed', String(active));
          });
          filtroTecnica = btn.dataset.tecnica || 'TODAS';
          renderTarifas();
        });
      });

      document.getElementById('openAddTarifaBtn')?.addEventListener('click', () => {
        abrirDialogoTarifa(null);
      });

      const bajadaInput = document.getElementById('tarifaBajadaPlancha');
      bajadaInput?.addEventListener('input', () => {
        bajadaInput.removeAttribute('aria-invalid');
      });

      document.getElementById('bajadaPlanchaForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const input = document.getElementById('tarifaBajadaPlancha');
        const saveBtn = document.getElementById('saveBajadaPlanchaBtn');
        const check = validarPrecioBajadaPlancha(input?.value);

        if (!check.valido) {
          if (input) {
            input.setAttribute('aria-invalid', 'true');
            input.focus();
          }
          mostrarFeedbackTarifas(check.mensaje, true);
          return;
        }

        if (input) input.removeAttribute('aria-invalid');
        if (saveBtn) saveBtn.disabled = true;

        try {
          if (typeof window.apiPut === 'function') {
            const res = await window.apiPut('/api/admin/tarifas/bajada-plancha', {
              precioBajadaPlancha: check.valor
            });
            const nuevoValor = res && res.precioBajadaPlancha != null
              ? Number(res.precioBajadaPlancha)
              : check.valor;
            window.precioBajadaPlanchaGlobal = nuevoValor;
            if (input) input.value = String(nuevoValor);
          }
          if (typeof window.cargarCalculadoraAdmin === 'function') {
            await window.cargarCalculadoraAdmin();
          }
          mostrarFeedbackTarifas(
            `Precio global de bajada de plancha actualizado a ${formatMoneyLocal(window.precioBajadaPlanchaGlobal)} (Sublimación y DTF).`,
            false
          );
        } catch (err) {
          mostrarFeedbackTarifas(err.message || 'No se pudo actualizar el precio de la bajada de plancha.', true);
        } finally {
          if (saveBtn) saveBtn.disabled = false;
        }
      });

      FORM_FIELD_IDS.forEach((id) => {
        const fieldEl = document.getElementById(id);
        if (!fieldEl) return;
        const clearInvalid = () => {
          fieldEl.removeAttribute('aria-invalid');
          const errEl = document.getElementById('tarifaFormError');
          if (errEl && !errEl.hidden) {
            errEl.hidden = true;
            errEl.textContent = '';
          }
        };
        fieldEl.addEventListener('input', clearInvalid);
        fieldEl.addEventListener('change', clearInvalid);
      });

      const cerrarDialogo = () => {
        const dialog = document.getElementById('tarifaDialog');
        if (dialog && dialog.open && typeof dialog.close === 'function') {
          dialog.close();
        } else if (dialog) {
          dialog.removeAttribute('open');
        }
      };

      document.getElementById('tarifaDialogClose')?.addEventListener('click', cerrarDialogo);
      document.getElementById('tarifaCancelBtn')?.addEventListener('click', cerrarDialogo);

      document.getElementById('tarifaForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const errEl = document.getElementById('tarifaFormError');
        const submitBtn = document.getElementById('tarifaSubmitBtn');
        const idVal = document.getElementById('tarifaId')?.value.trim();

        limpiarErroresFormularioTarifa();

        const payload = construirPayloadTarifa({
          tecnica: document.getElementById('tarifaTecnica')?.value,
          categoriaProducto: document.getElementById('tarifaCategoriaProducto')?.value,
          medidaCm: document.getElementById('tarifaMedida')?.value,
          nombreEstampa: document.getElementById('tarifaNombre')?.value,
          precioTramo1: document.getElementById('tarifaPrecio1')?.value
        });

        const check = validarTarifaPayload(payload);
        if (!check.valido) {
          if (errEl) {
            errEl.textContent = check.mensaje;
            errEl.hidden = false;
          }
          const invalidField = check.campo ? document.getElementById(check.campo) : null;
          if (invalidField) {
            invalidField.setAttribute('aria-invalid', 'true');
            invalidField.focus();
          }
          return;
        }

        if (submitBtn) submitBtn.disabled = true;

        try {
          if (idVal && typeof window.apiPut === 'function') {
            await window.apiPut(`/api/admin/tarifas/${encodeURIComponent(idVal)}`, payload);
          } else if (typeof window.apiPost === 'function') {
            await window.apiPost('/api/admin/tarifas', payload);
          }
          if (typeof window.cargarTarifas === 'function') {
            await window.cargarTarifas();
          }
          if (typeof window.cargarCalculadoraAdmin === 'function') {
            await window.cargarCalculadoraAdmin();
          }
          renderTarifas();
          cerrarDialogo();
          mostrarFeedbackTarifas(
            `Tarifa guardada para "${payload.nombreEstampa}" (${payload.medidaCm} cm). Ya rige en la tienda y editor.`,
            false
          );
        } catch (err) {
          if (errEl) {
            errEl.textContent = err.message || 'No se pudieron guardar los cambios.';
            errEl.hidden = false;
          }
        } finally {
          if (submitBtn) submitBtn.disabled = false;
        }
      });
    });

    window.renderTarifas = renderTarifas;
  }

  return {
    validarTarifaPayload: validarTarifaPayload,
    construirPayloadTarifa: construirPayloadTarifa,
    validarPrecioBajadaPlancha: validarPrecioBajadaPlancha,
    construirConfirmacionEliminarTarifa: construirConfirmacionEliminarTarifa,
    construirEtiquetaAccionTarifa: construirEtiquetaAccionTarifa
  };
});
