/* ============================================================
   MZ Sublimaciones — Configuración ADMIN de Transferencia y Pagos
   ============================================================ */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.ConfigPagoAdmin = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  function normalizarWhatsapp(raw) {
    return String(raw || '').replace(/\D/g, '');
  }

  function validarConfiguracionPago(payload) {
    const titular = String((payload && payload.titular) || '').trim();
    if (!titular) {
      return { valido: false, campo: 'titular', mensaje: 'Ingresá el titular de la cuenta.' };
    }

    const banco = String((payload && payload.banco) || '').trim();
    if (!banco) {
      return { valido: false, campo: 'banco', mensaje: 'Ingresá el banco o billetera virtual.' };
    }

    const alias = String((payload && payload.alias) || '').trim();
    if (!alias) {
      return { valido: false, campo: 'alias', mensaje: 'Ingresá el Alias para transferencias.' };
    }

    const cbu = String((payload && payload.cbu) || '').trim();
    if (cbu.length < 6 || cbu.length > 40) {
      return { valido: false, campo: 'cbu', mensaje: 'El CBU / CVU debe tener entre 6 y 40 caracteres.' };
    }

    const waDigitos = normalizarWhatsapp(payload && payload.whatsappComprobante);
    if (waDigitos.length < 8 || waDigitos.length > 20) {
      return {
        valido: false,
        campo: 'whatsappComprobante',
        mensaje: 'El WhatsApp debe contener entre 8 y 20 dígitos (con código de país).'
      };
    }

    const instruccionesExtra = String((payload && payload.instruccionesExtra) || '').trim();
    if (instruccionesExtra.length > 400) {
      return { valido: false, campo: 'instruccionesExtra', mensaje: 'Las instrucciones no deben superar los 400 caracteres.' };
    }

    return {
      valido: true,
      campo: null,
      mensaje: '',
      datosNormalizados: {
        titular,
        banco,
        alias,
        cbu,
        whatsappComprobante: waDigitos,
        instruccionesExtra
      }
    };
  }

  if (typeof document !== 'undefined') {
    const FIELD_INPUT_IDS = {
      titular: 'cfgPagoTitular',
      banco: 'cfgPagoBanco',
      alias: 'cfgPagoAlias',
      cbu: 'cfgPagoCbu',
      whatsappComprobante: 'cfgPagoWhatsapp',
      instruccionesExtra: 'cfgPagoInstrucciones'
    };

    function aplicarDatosAFormulario(cfg) {
      if (!cfg) return;
      const setVal = (id, val) => {
        const el = document.getElementById(id);
        if (el) el.value = val || '';
      };
      setVal('cfgPagoTitular', cfg.titular);
      setVal('cfgPagoBanco', cfg.banco);
      setVal('cfgPagoAlias', cfg.alias);
      setVal('cfgPagoCbu', cfg.cbu);
      setVal('cfgPagoWhatsapp', cfg.whatsappComprobante);
      setVal('cfgPagoInstrucciones', cfg.instruccionesExtra);
    }

    function mostrarEstadoConfig(msg, isError) {
      const errBox = document.getElementById('configPagoError');
      const okBox = document.getElementById('configPagoFeedback');
      if (errBox) {
        errBox.hidden = !isError || !msg;
        errBox.textContent = isError && msg ? msg : '';
        errBox.classList.toggle('show', Boolean(isError && msg));
      }
      if (okBox) {
        okBox.hidden = isError || !msg;
        okBox.textContent = !isError && msg ? msg : '';
        okBox.className = 'tarifas-feedback' + (!isError && msg ? ' is-success' : '');
      }
    }

    async function cargarConfiguracionPago() {
      const card = document.getElementById('configPagoCard');
      const usuario = typeof window.getSesionActual === 'function' ? window.getSesionActual() : null;
      if (!card || !usuario || usuario.rol !== 'ADMIN') {
        if (card) card.hidden = true;
        return null;
      }

      card.hidden = false;
      if (typeof window.apiGet !== 'function') return null;

      try {
        const cfg = await window.apiGet('/api/admin/configuracion-pago');
        aplicarDatosAFormulario(cfg);
        return cfg;
      } catch (err) {
        mostrarEstadoConfig(err.message || 'No se pudo cargar la configuración bancaria.', true);
        return null;
      }
    }

    document.addEventListener('DOMContentLoaded', () => {
      Object.values(FIELD_INPUT_IDS).forEach((id) => {
        const el = document.getElementById(id);
        if (el) {
          el.addEventListener('input', () => el.removeAttribute('aria-invalid'));
        }
      });

      document.getElementById('configPagoForm')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        mostrarEstadoConfig('', false);

        const rawPayload = {
          titular: document.getElementById('cfgPagoTitular')?.value,
          banco: document.getElementById('cfgPagoBanco')?.value,
          alias: document.getElementById('cfgPagoAlias')?.value,
          cbu: document.getElementById('cfgPagoCbu')?.value,
          whatsappComprobante: document.getElementById('cfgPagoWhatsapp')?.value,
          instruccionesExtra: document.getElementById('cfgPagoInstrucciones')?.value
        };

        const check = validarConfiguracionPago(rawPayload);
        if (!check.valido) {
          const invalidEl = check.campo && document.getElementById(FIELD_INPUT_IDS[check.campo]);
          if (invalidEl) {
            invalidEl.setAttribute('aria-invalid', 'true');
            invalidEl.focus();
          }
          mostrarEstadoConfig(check.mensaje, true);
          return;
        }

        const submitBtn = document.getElementById('configPagoSubmitBtn');
        if (submitBtn) submitBtn.disabled = true;

        try {
          const updated = await window.apiPut('/api/admin/configuracion-pago', check.datosNormalizados);
          aplicarDatosAFormulario(updated);
          mostrarEstadoConfig('Datos bancarios guardados. Ya se muestran actualizados en el checkout de la tienda.', false);
        } catch (err) {
          mostrarEstadoConfig(err.message || 'No se pudieron guardar los datos de transferencia.', true);
        } finally {
          if (submitBtn) submitBtn.disabled = false;
        }
      });
    });

    window.cargarConfiguracionPago = cargarConfiguracionPago;
  }

  return {
    normalizarWhatsapp: normalizarWhatsapp,
    validarConfiguracionPago: validarConfiguracionPago
  };
});
