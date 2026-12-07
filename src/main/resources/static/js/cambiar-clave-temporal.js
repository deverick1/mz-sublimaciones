/* =========================================================
   MZ Sublimaciones — Cambio obligatorio de clave temporal
   ========================================================= */
(function () {
  'use strict';

  if (typeof document === 'undefined') return;

  document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('claveTemporalForm');
    const nuevaInput = document.getElementById('nuevaPassword');
    const confirmarInput = document.getElementById('confirmarPassword');
    const nuevaErrorEl = document.getElementById('nuevaPasswordError');
    const confirmarErrorEl = document.getElementById('confirmarPasswordError');
    const statusEl = document.getElementById('claveTemporalMsg');
    const submitBtn = document.getElementById('claveTemporalSubmit');
    const salirBtn = document.getElementById('claveTemporalSalir');

    if (!form || !nuevaInput || !confirmarInput) return;

    const dirtyState = new WeakMap();
    const supportsUserInvalid = typeof CSS !== 'undefined' && typeof CSS.supports === 'function' && CSS.supports('selector(:user-invalid)');

    function setStatus(text, isError) {
      if (!statusEl) return;
      statusEl.textContent = text || '';
      statusEl.className = 'temp-password-status' + (text ? (isError ? ' is-error' : ' is-success') : '');
    }

    function linkError(input, shown) {
      const errorId = input.dataset ? input.dataset.error : null;
      if (!errorId) return;
      const ids = (input.getAttribute('aria-describedby') || '')
        .split(/\s+/)
        .filter((id) => id && id !== errorId);
      if (shown) ids.push(errorId);
      if (ids.length > 0) {
        input.setAttribute('aria-describedby', ids.join(' '));
      } else {
        input.removeAttribute('aria-describedby');
      }
    }

    function validarCampo(input) {
      const val = input.value || '';
      let msg = '';
      if (input === nuevaInput) {
        if (!val.trim()) {
          msg = 'Ingresá tu nueva contraseña.';
        } else if (val.length < 8) {
          msg = 'La nueva contraseña debe tener al menos 8 caracteres.';
        }
        if (nuevaErrorEl && msg) nuevaErrorEl.textContent = msg;
      } else if (input === confirmarInput) {
        if (!val.trim()) {
          msg = 'Confirmá tu nueva contraseña.';
        } else if (val !== nuevaInput.value) {
          msg = 'Las contraseñas nuevas no coinciden.';
        }
        if (confirmarErrorEl && msg) confirmarErrorEl.textContent = msg;
      }
      input.setCustomValidity(msg);
      return msg === '';
    }

    function syncAria(input, fromInteraction) {
      validarCampo(input);
      const state = dirtyState.get(input) || { interacted: false, blurred: false };
      if (fromInteraction === 'blur') state.blurred = true;
      if (fromInteraction === 'input') state.interacted = true;
      if (fromInteraction === 'submit') {
        state.interacted = true;
        state.blurred = true;
      }
      dirtyState.set(input, state);

      const shouldShow = state.blurred && !input.validity.valid;
      if (!supportsUserInvalid) {
        input.classList.toggle('user-invalid-fallback', shouldShow);
      } else if (fromInteraction === 'submit' && !input.validity.valid) {
        input.classList.add('user-invalid-fallback');
      } else if (input.validity.valid) {
        input.classList.remove('user-invalid-fallback');
      }
      input.setAttribute('aria-invalid', shouldShow ? 'true' : 'false');
      linkError(input, shouldShow);
    }

    [nuevaInput, confirmarInput].forEach((input) => {
      input.addEventListener('blur', () => syncAria(input, 'blur'));
      input.addEventListener('input', () => {
        setStatus('', false);
        const state = dirtyState.get(input);
        if (state && state.blurred) {
          syncAria(input, 'input');
        }
        if (input === nuevaInput && dirtyState.get(confirmarInput)?.blurred) {
          syncAria(confirmarInput, 'input');
        }
      });
    });

    form.querySelectorAll('[data-toggle-password]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const targetId = btn.getAttribute('data-toggle-password');
        const targetInput = targetId ? document.getElementById(targetId) : null;
        if (!targetInput) return;
        const willShow = targetInput.type === 'password';
        targetInput.type = willShow ? 'text' : 'password';
        btn.setAttribute('aria-pressed', String(willShow));
        btn.textContent = willShow ? 'Ocultar' : 'Mostrar';
      });
    });

    if (salirBtn) {
      salirBtn.addEventListener('click', () => {
        if (typeof window.clearSession === 'function') {
          window.clearSession();
        }
        window.location.assign('/');
      });
    }

    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      setStatus('', false);

      const okNueva = validarCampo(nuevaInput);
      const okConfirm = validarCampo(confirmarInput);
      syncAria(nuevaInput, 'submit');
      syncAria(confirmarInput, 'submit');

      if (!okNueva) {
        nuevaInput.focus();
        return;
      }
      if (!okConfirm) {
        confirmarInput.focus();
        return;
      }

      if (submitBtn) submitBtn.disabled = true;
      setStatus('Guardando nueva contraseña...', false);

      try {
        const fetcher = typeof window.authFetch === 'function' ? window.authFetch : fetch;
        const res = await fetcher('/api/auth/cambiar-clave-temporal', {
          method: 'POST',
          credentials: 'same-origin',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            nuevaPassword: nuevaInput.value,
            confirmarPassword: confirmarInput.value
          })
        });

        let data = null;
        try {
          data = await res.json();
        } catch (err) {
          /* sin cuerpo JSON */
        }

        if (!res.ok) {
          const msg = (data && (data.error || data.message)) || 'No se pudo actualizar la contraseña.';
          setStatus(msg, true);
          if (res.status === 401 && typeof window.clearSession === 'function') {
            window.clearSession();
          }
          return;
        }

        if (data && data.token && typeof window.saveSession === 'function') {
          const prev = typeof window.getUser === 'function' ? window.getUser() : null;
          window.saveSession(data.token, Object.assign({}, prev || {}, {
            nombre: data.nombre || (prev && prev.nombre) || 'Cliente',
            rol: data.rol || (prev && prev.rol) || 'CLIENTE'
          }));
        }

        setStatus('Contraseña actualizada correctamente. Redirigiendo...', false);
        window.location.assign('/');
      } catch (err) {
        setStatus('Error de conexión. Intentá nuevamente.', true);
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });
  });
})();
