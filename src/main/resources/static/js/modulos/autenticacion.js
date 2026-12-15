/* =========================================================
   MZ Sublimaciones — Modal de autenticación (Login / Registro)
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.AutenticacionTienda = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  function resolverConfigModoAuth(mode) {
    if (mode === 'login') {
      return {
        mode: 'login',
        ocultarNombreGroup: true,
        nombreRequired: false,
        title: 'Iniciá sesión',
        subtitle: 'Ingresá con tu email y contraseña.',
        submitLabel: 'Iniciar sesión',
        switchPrompt: '¿No tenés cuenta?',
        switchButtonLabel: 'Registrate',
        passwordAutocomplete: 'current-password'
      };
    }
    return {
      mode: 'register',
      ocultarNombreGroup: false,
      nombreRequired: true,
      title: 'Creá tu cuenta',
      subtitle: 'Guardá tus datos y accedé más rápido la próxima vez.',
      submitLabel: 'Crear cuenta',
      switchPrompt: '¿Ya tenés cuenta?',
      switchButtonLabel: 'Iniciar sesión',
      passwordAutocomplete: 'new-password'
    };
  }

  const ADMIN_PANEL_PATH = '/admin';
  const TEMP_PASSWORD_PATH = '/clave-temporal';

  function esRolAdministrador(rol) {
    const cleanRole = String(rol || '').trim().toUpperCase();
    return cleanRole === 'ADMIN' || cleanRole === 'ROLE_ADMIN';
  }

  function resolverAccionPostAuth(pathname, rol) {
    const clean = String(pathname || '').trim();
    if (esRolAdministrador(rol)) {
      return clean === ADMIN_PANEL_PATH ? 'stay' : 'redirect-admin';
    }
    if (clean === '/perfil') return 'reload';
    return 'stay';
  }

  function resolverDestinoPostAuth(pathname, rol, debeCambiarClave) {
    if (Boolean(debeCambiarClave)) {
      return { action: 'redirect', url: TEMP_PASSWORD_PATH };
    }
    const action = resolverAccionPostAuth(pathname, rol);
    if (action === 'redirect-admin') {
      return { action: 'redirect', url: ADMIN_PANEL_PATH };
    }
    return { action, url: null };
  }

  if (typeof document !== 'undefined') {
    const registerBtn = document.getElementById('registerBtn');
    const overlay = document.getElementById('registerOverlay');
    const registerClose = document.getElementById('registerClose');
    const registerForm = document.getElementById('registerForm');
    const registerMsg = document.getElementById('registerMsg');
    const registerTitle = document.getElementById('registerTitle');
    const registerSub = document.getElementById('registerSub');
    const registerSubmitBtn = document.getElementById('registerSubmitBtn');
    const switchAuthPrompt = document.getElementById('switchAuthPrompt');
    const switchAuthModeBtn = document.getElementById('switchAuthMode');
    const nombreGroup = document.getElementById('nombreGroup');
    const regNombre = document.getElementById('regNombre');
    const regEmail = document.getElementById('regEmail');
    const regPass = document.getElementById('regPass');
    const toggleRegPassBtn = document.getElementById('toggleRegPassBtn');

    let authMode = 'register';
    let closingWithAuth = false;

    function setRegisterMessage(text, state) {
      if (!registerMsg) return;
      registerMsg.textContent = text || '';
      registerMsg.classList.remove('is-ok', 'is-loading', 'is-error');
      if (state === 'ok') registerMsg.classList.add('is-ok');
      else if (state === 'loading') registerMsg.classList.add('is-loading');
      else if (state === 'error' && text) registerMsg.classList.add('is-error');
    }

    function setPasswordVisibility(visible) {
      if (!regPass || !toggleRegPassBtn) return;
      const show = Boolean(visible);
      regPass.type = show ? 'text' : 'password';
      toggleRegPassBtn.setAttribute('aria-pressed', String(show));
      toggleRegPassBtn.textContent = show ? 'Ocultar' : 'Mostrar';
    }

    function setAuthMode(mode) {
      const cfg = resolverConfigModoAuth(mode);
      authMode = cfg.mode;
      setRegisterMessage('', null);
      setPasswordVisibility(false);

      if (nombreGroup) nombreGroup.hidden = cfg.ocultarNombreGroup;
      if (regNombre) regNombre.required = cfg.nombreRequired;
      if (regPass) regPass.setAttribute('autocomplete', cfg.passwordAutocomplete);
      if (registerTitle) registerTitle.textContent = cfg.title;
      if (registerSub) registerSub.textContent = cfg.subtitle;
      if (registerSubmitBtn) registerSubmitBtn.textContent = cfg.submitLabel;
      if (switchAuthPrompt) switchAuthPrompt.textContent = cfg.switchPrompt;
      if (switchAuthModeBtn) switchAuthModeBtn.textContent = cfg.switchButtonLabel;
    }

    function resetAuthModalState(authenticated) {
      setPasswordVisibility(false);
      if (registerForm) registerForm.reset();
      setRegisterMessage('', null);
      setAuthMode('register');
      if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function' && typeof CustomEvent === 'function') {
        window.dispatchEvent(new CustomEvent('mz:auth-modal-closed', {
          detail: { authenticated: Boolean(authenticated) }
        }));
      }
    }

    function openAuthModal(mode) {
      if (!overlay) return;
      closingWithAuth = false;
      setAuthMode(mode || 'login');

      if (typeof window.openNativeDialog === 'function') {
        window.openNativeDialog(overlay);
      } else if (typeof overlay.showModal === 'function') {
        if (!overlay.open) overlay.showModal();
      } else {
        overlay.setAttribute('open', '');
      }

      const foco = (mode || 'login') === 'login' ? regEmail : regNombre;
      if (foco) foco.focus();
    }

    function openRegisterModal() {
      openAuthModal('register');
    }

    function closeRegisterModal(authenticated) {
      if (!overlay) return;
      closingWithAuth = Boolean(authenticated);
      const returnVal = closingWithAuth ? 'authenticated' : 'cancel';

      if (typeof window.closeNativeDialog === 'function') {
        if (overlay.open || overlay.hasAttribute('open')) {
          window.closeNativeDialog(overlay, returnVal);
          if (typeof overlay.close !== 'function') {
            resetAuthModalState(closingWithAuth);
            closingWithAuth = false;
          }
        }
      } else if (typeof overlay.close === 'function') {
        if (overlay.open) overlay.close(returnVal);
      } else {
        overlay.removeAttribute('open');
        resetAuthModalState(closingWithAuth);
        closingWithAuth = false;
      }
    }

    function obtenerRutaActual() {
      return window.location ? window.location.pathname : '/';
    }

    function ejecutarNavegacionPostAuth(destino) {
      if (!destino || !window.location) return false;
      if (destino.action === 'redirect' && destino.url) {
        window.location.assign(destino.url);
        return true;
      }
      if (destino.action === 'reload') {
        window.location.reload();
        return true;
      }
      return false;
    }

    function finalizarAutenticacionExitosa(savedUser, toastText) {
      closeRegisterModal(true);
      if (typeof window.renderAuth === 'function') window.renderAuth();
      if (typeof window.showToast === 'function' && toastText) {
        window.showToast(toastText);
      }
      if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function' && typeof CustomEvent === 'function') {
        window.dispatchEvent(new CustomEvent('mz:auth-changed', {
          detail: { authenticated: true, user: savedUser }
        }));
      }
      const destino = resolverDestinoPostAuth(obtenerRutaActual(), savedUser ? savedUser.rol : null, false);
      ejecutarNavegacionPostAuth(destino);
    }

    if (registerBtn) {
      registerBtn.addEventListener('click', () => openAuthModal('login'));
    }

    if (registerClose) {
      registerClose.addEventListener('click', () => closeRegisterModal(false));
    }

    if (toggleRegPassBtn && regPass) {
      toggleRegPassBtn.addEventListener('click', () => {
        setPasswordVisibility(regPass.type === 'password');
      });
    }

    if (overlay) {
      if (typeof window.setupDialogClosedByFallback === 'function') {
        window.setupDialogClosedByFallback(overlay);
      }
      overlay.addEventListener('close', () => {
        const authDone = closingWithAuth || overlay.returnValue === 'authenticated';
        overlay.returnValue = '';
        closingWithAuth = false;
        resetAuthModalState(authDone);
      });
    }

    if (switchAuthModeBtn) {
      switchAuthModeBtn.addEventListener('click', () => {
        setAuthMode(authMode === 'register' ? 'login' : 'register');
      });
    }

    if (registerForm) {
      registerForm.addEventListener('submit', async (e) => {
        e.preventDefault();

        const email = regEmail ? regEmail.value.trim() : '';
        const pass = regPass ? regPass.value : '';

        if (authMode === 'register') {
          const nombre = regNombre ? regNombre.value.trim() : '';
          const apellido = document.getElementById('regApellido')?.value.trim() || '';
          const telefono = document.getElementById('regTelefono')?.value.trim() || '';

          if (!nombre || !email || pass.length < 6) {
            setRegisterMessage('Completá todos los campos obligatorios (contraseña de al menos 6 caracteres).', 'error');
            return;
          }

          registerSubmitBtn.disabled = true;
          setRegisterMessage('Creando tu cuenta...', 'loading');

          try {
            const data = await window.registrarUsuario(nombre, email, pass, apellido, telefono);
            const savedUser = {
              nombre: data.nombre,
              apellido,
              telefono,
              email,
              rol: data.rol,
              desde: new Date().toLocaleDateString('es-AR', {
                month: 'long',
                year: 'numeric'
              })
            };

            window.saveSession(data.token, savedUser);
            finalizarAutenticacionExitosa(savedUser, `¡Bienvenido, ${data.nombre.split(' ')[0]}!`);
          } catch (err) {
            setRegisterMessage(
              err.status === 409 || /registrad/i.test(err.message)
                ? 'Ese email ya tiene una cuenta. Probá iniciar sesión.'
                : 'No pudimos crear tu cuenta. Intentá de nuevo.',
              'error'
            );
          } finally {
            registerSubmitBtn.disabled = false;
          }
        } else {
          if (!email || !pass) {
            setRegisterMessage('Ingresá tu email y contraseña.', 'error');
            return;
          }

          registerSubmitBtn.disabled = true;
          setRegisterMessage('Ingresando...', 'loading');

          try {
            const data = await window.loginUsuario(email, pass);
            const previo = window.getUser();
            const savedUser = {
              nombre: data.nombre,
              email,
              rol: data.rol,
              desde:
                previo && previo.email === email && previo.desde
                  ? previo.desde
                  : new Date().toLocaleDateString('es-AR', {
                      month: 'long',
                      year: 'numeric'
                    })
            };

            window.saveSession(data.token, savedUser);
            if (data.debeCambiarClave) {
              const destinoClave = resolverDestinoPostAuth(obtenerRutaActual(), savedUser.rol, true);
              ejecutarNavegacionPostAuth(destinoClave);
              return;
            }
            finalizarAutenticacionExitosa(savedUser, `¡Hola de nuevo, ${data.nombre.split(' ')[0]}!`);
          } catch (err) {
            setRegisterMessage(err.message || 'Email o contraseña incorrectos.', 'error');
          } finally {
            registerSubmitBtn.disabled = false;
          }
        }
      });
    }

    window.openAuthModal = openAuthModal;
    window.openRegisterModal = openRegisterModal;
  }

  return {
    ADMIN_PANEL_PATH,
    TEMP_PASSWORD_PATH,
    resolverConfigModoAuth,
    resolverAccionPostAuth,
    resolverDestinoPostAuth
  };
});
