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

  function toNum(value) {
    const num = Number(value);
    return Number.isFinite(num) ? num : NaN;
  }

  function validarTarifaPayload(payload) {
    if (!payload || (payload.tecnica !== 'SUBLIMACION' && payload.tecnica !== 'DTF')) {
      return { valido: false, mensaje: 'La técnica debe ser Sublimación o DTF.' };
    }
    const nombre = String(payload.nombreEstampa || '').trim();
    const medida = String(payload.medidaCm || '').trim();
    if (!nombre) {
      return { valido: false, mensaje: 'Ingresá el nombre de la dimensión o estampa.' };
    }
    if (!medida) {
      return { valido: false, mensaje: 'Ingresá la medida física en centímetros (ej: 21 x 29.7).' };
    }

    const costo = toNum(payload.costoInsumoTotal);
    const t1 = toNum(payload.precioTramo1);
    if (!Number.isFinite(costo) || costo <= 0) {
      return { valido: false, mensaje: 'El costo base de insumo debe ser mayor a cero.' };
    }

    if (payload.tecnica === 'SUBLIMACION') {
      const t2 = toNum(payload.precioTramo2);
      const t3 = toNum(payload.precioTramo3);
      if (!Number.isFinite(t1) || !Number.isFinite(t2) || !Number.isFinite(t3) || t3 <= 0) {
        return { valido: false, mensaje: 'En Sublimación todos los precios por tramo deben ser mayores a cero.' };
      }
      if (t1 < t2 || t2 < t3) {
        return { valido: false, mensaje: 'Los tramos deben respetar: Precio 1-4 u. >= Precio 5-9 u. >= Precio 10+ u.' };
      }
      return { valido: true, mensaje: '' };
    }

    const entran = parseInt(payload.entranPorMetro, 10);
    if (!Number.isInteger(entran) || entran < 1) {
      return { valido: false, mensaje: 'En DTF debés indicar cuántas estampas entran por metro (>= 1).' };
    }
    if (!Number.isFinite(t1) || t1 <= 0) {
      return { valido: false, mensaje: 'El precio final DTF debe ser mayor a cero.' };
    }

    return { valido: true, mensaje: '' };
  }

  function construirPayloadTarifa(campos) {
    const tecnica = campos && campos.tecnica === 'DTF' ? 'DTF' : 'SUBLIMACION';
    const isSub = tecnica === 'SUBLIMACION';
    return {
      tecnica: tecnica,
      nombreEstampa: String((campos && campos.nombreEstampa) || '').trim(),
      medidaCm: String((campos && campos.medidaCm) || '').trim(),
      entranPorMetro: isSub ? null : (parseInt(campos && campos.entranPorMetro, 10) || 1),
      costoInsumoTotal: toNum(campos && campos.costoInsumoTotal),
      precioTramo1: toNum(campos && campos.precioTramo1),
      precioTramo2: isSub ? toNum(campos && campos.precioTramo2) : null,
      precioTramo3: isSub ? toNum(campos && campos.precioTramo3) : null,
      activo: true
    };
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

    function actualizarCamposPorTecnica(tecnica) {
      const subBlock = document.getElementById('tarifaSublimacionFields');
      const dtfBlock = document.getElementById('tarifaDtfFields');
      const labelP1 = document.getElementById('tarifaPrecio1Label');
      const p2El = document.getElementById('tarifaPrecio2');
      const p3El = document.getElementById('tarifaPrecio3');
      const metroEl = document.getElementById('tarifaEntranPorMetro');
      const isDtf = tecnica === 'DTF';

      if (subBlock) subBlock.hidden = isDtf;
      if (dtfBlock) dtfBlock.hidden = !isDtf;
      if (labelP1) labelP1.textContent = isDtf ? 'Precio final DTF ($)' : 'Precio 1-4 u. ($)';
      if (p2El) p2El.required = !isDtf;
      if (p3El) p3El.required = !isDtf;
      if (metroEl) metroEl.required = isDtf;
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
      const errEl = document.getElementById('tarifaFormError');
      if (!dialog || !form) return;

      setupDialogClosedByFallback(dialog);
      form.reset();
      if (errEl) {
        errEl.hidden = true;
        errEl.textContent = '';
      }

      const isEdit = Boolean(tarifa && tarifa.id != null);
      if (titleEl) {
        titleEl.textContent = isEdit
          ? `Editar precios: ${tarifa.nombreEstampa} (${tarifa.medidaCm})`
          : 'Nueva dimensión de estampa';
      }

      const idEl = document.getElementById('tarifaId');
      const tecEl = document.getElementById('tarifaTecnica');
      const nomEl = document.getElementById('tarifaNombre');
      const medEl = document.getElementById('tarifaMedida');
      const cosEl = document.getElementById('tarifaCosto');
      const p1El = document.getElementById('tarifaPrecio1');
      const p2El = document.getElementById('tarifaPrecio2');
      const p3El = document.getElementById('tarifaPrecio3');
      const metroEl = document.getElementById('tarifaEntranPorMetro');

      if (idEl) idEl.value = isEdit ? String(tarifa.id) : '';
      const tecnicaVal = isEdit ? (tarifa.tecnica || 'SUBLIMACION') : 'SUBLIMACION';
      if (tecEl) {
        tecEl.value = tecnicaVal;
        tecEl.disabled = isEdit;
      }
      if (nomEl) nomEl.value = isEdit ? (tarifa.nombreEstampa || '') : '';
      if (medEl) medEl.value = isEdit ? (tarifa.medidaCm || '') : '';
      if (cosEl) cosEl.value = isEdit && tarifa.costoInsumoTotal != null ? String(tarifa.costoInsumoTotal) : '';
      if (p1El) p1El.value = isEdit && tarifa.precioTramo1 != null ? String(tarifa.precioTramo1) : '';
      if (p2El) p2El.value = isEdit && tarifa.precioTramo2 != null ? String(tarifa.precioTramo2) : '';
      if (p3El) p3El.value = isEdit && tarifa.precioTramo3 != null ? String(tarifa.precioTramo3) : '';
      if (metroEl) metroEl.value = isEdit && tarifa.entranPorMetro != null ? String(tarifa.entranPorMetro) : '1';

      actualizarCamposPorTecnica(tecnicaVal);

      if (typeof dialog.showModal === 'function') {
        if (!dialog.open) dialog.showModal();
      } else {
        dialog.setAttribute('open', '');
      }
    }

    function renderTarifas() {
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
        emptyTd.textContent = 'No hay dimensiones registradas para el filtro seleccionado.';
        emptyTr.appendChild(emptyTd);
        tbody.appendChild(emptyTr);
        return;
      }

      filtradas.forEach((t) => {
        const tr = document.createElement('tr');

        const thTitle = document.createElement('th');
        thTitle.scope = 'row';
        const titleWrap = document.createElement('div');
        titleWrap.className = 'tarifa-row-title';

        const nameStrong = document.createElement('strong');
        nameStrong.textContent = t.nombreEstampa || 'Sin nombre';
        const metaSpan = document.createElement('span');
        metaSpan.className = 'tarifa-row-meta';

        const badge = document.createElement('span');
        badge.className = 'tarifa-tech-badge ' + (t.tecnica === 'DTF' ? 'is-dtf' : 'is-sub');
        badge.textContent = t.tecnica || 'SUBLIMACION';

        const medidaTxt = document.createElement('span');
        medidaTxt.textContent = `${t.medidaCm || '—'} cm` + (t.entranPorMetro ? ` · ${t.entranPorMetro}/m` : '');

        metaSpan.append(badge, medidaTxt);
        titleWrap.append(nameStrong, metaSpan);
        thTitle.appendChild(titleWrap);

        const tdCosto = document.createElement('td');
        tdCosto.textContent = formatMoneyLocal(t.costoInsumoTotal);

        const tdP1 = document.createElement('td');
        tdP1.textContent = formatMoneyLocal(t.precioTramo1);

        const tdP2 = document.createElement('td');
        tdP2.textContent = t.tecnica === 'SUBLIMACION' ? formatMoneyLocal(t.precioTramo2) : 'Fijo';

        const tdP3 = document.createElement('td');
        tdP3.textContent = t.tecnica === 'SUBLIMACION' ? formatMoneyLocal(t.precioTramo3) : 'Fijo';

        const tdAction = document.createElement('td');
        const btnEdit = document.createElement('button');
        btnEdit.type = 'button';
        btnEdit.className = 'btn secondary btn-sm tarifa-edit-btn';
        btnEdit.textContent = 'Editar precios';
        btnEdit.addEventListener('click', () => abrirDialogoTarifa(t));
        tdAction.appendChild(btnEdit);

        tr.append(thTitle, tdCosto, tdP1, tdP2, tdP3, tdAction);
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

      document.getElementById('tarifaTecnica')?.addEventListener('change', (e) => {
        actualizarCamposPorTecnica(e.target.value);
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

        const payload = construirPayloadTarifa({
          tecnica: document.getElementById('tarifaTecnica')?.value,
          nombreEstampa: document.getElementById('tarifaNombre')?.value,
          medidaCm: document.getElementById('tarifaMedida')?.value,
          costoInsumoTotal: document.getElementById('tarifaCosto')?.value,
          precioTramo1: document.getElementById('tarifaPrecio1')?.value,
          precioTramo2: document.getElementById('tarifaPrecio2')?.value,
          precioTramo3: document.getElementById('tarifaPrecio3')?.value,
          entranPorMetro: document.getElementById('tarifaEntranPorMetro')?.value
        });

        const check = validarTarifaPayload(payload);
        if (!check.valido) {
          if (errEl) {
            errEl.textContent = check.mensaje;
            errEl.hidden = false;
          }
          return;
        }

        if (errEl) errEl.hidden = true;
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
            `Precios actualizados para "${payload.nombreEstampa}" (${payload.medidaCm} cm). Ya rigen en la tienda y editor.`,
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
    construirPayloadTarifa: construirPayloadTarifa
  };
});
