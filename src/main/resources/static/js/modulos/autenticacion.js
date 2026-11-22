/* =========================================================
   MZ Sublimaciones — Modal de autenticación (Login / Registro)
   ========================================================= */

(function () {
  'use strict';

  const registerBtn = document.getElementById('registerBtn');
  const overlay = document.getElementById('registerOverlay');
  const registerClose = document.getElementById('registerClose');
  const registerForm = document.getElementById('registerForm');
  const registerMsg = document.getElementById('registerMsg');
  const registerTitle = document.getElementById('registerTitle');
  const registerSub = document.getElementById('registerSub');
  const registerSubmitBtn = document.getElementById('registerSubmitBtn');
  const switchAuthText = document.getElementById('switchAuthText');
  const nombreGroup = document.getElementById('nombreGroup');
  const regNombre = document.getElementById('regNombre');
  const regEmail = document.getElementById('regEmail');

  let authMode = 'register';

  function setAuthMode(mode) {
    authMode = mode;
    if (registerMsg) registerMsg.textContent = '';

    if (mode === 'register') {
      if (nombreGroup) nombreGroup.hidden = false;
      if (regNombre) regNombre.required = true;
      if (registerTitle) registerTitle.textContent = 'Creá tu cuenta';
      if (registerSub) registerSub.textContent = 'Guardá tus datos y accedé más rápido la próxima vez.';
      if (registerSubmitBtn) registerSubmitBtn.textContent = 'Crear cuenta';
      if (switchAuthText) {
        switchAuthText.innerHTML = '¿Ya tenés cuenta? <a href="#" id="switchAuthMode">Iniciar sesión</a>';
      }
    } else {
      if (nombreGroup) nombreGroup.hidden = true;
      if (regNombre) regNombre.required = false;
      if (registerTitle) registerTitle.textContent = 'Iniciá sesión';
      if (registerSub) registerSub.textContent = 'Ingresá con tu email y contraseña.';
      if (registerSubmitBtn) registerSubmitBtn.textContent = 'Iniciar sesión';
      if (switchAuthText) {
        switchAuthText.innerHTML = '¿No tenés cuenta? <a href="#" id="switchAuthMode">Registrate</a>';
      }
    }

    const switchBtn = document.getElementById('switchAuthMode');
    if (switchBtn) {
      switchBtn.addEventListener('click', (e) => {
        e.preventDefault();
        setAuthMode(authMode === 'register' ? 'login' : 'register');
      });
    }
  }

  function openAuthModal(mode) {
    if (!overlay) return;
    overlay.hidden = false;
    setAuthMode(mode || 'login');

    const foco = mode === 'login' ? regEmail : regNombre;
    if (foco) foco.focus();
  }

  function openRegisterModal() {
    openAuthModal('register');
  }

  function closeRegisterModal() {
    if (!overlay) return;
    overlay.hidden = true;
    if (registerForm) registerForm.reset();
    if (registerMsg) registerMsg.textContent = '';
    setAuthMode('register');
  }

  if (registerBtn) {
    registerBtn.addEventListener('click', () => openAuthModal('login'));
  }

  if (registerClose) {
    registerClose.addEventListener('click', closeRegisterModal);
  }

  if (overlay) {
    overlay.addEventListener('click', (e) => {
      if (e.target === overlay) {
        closeRegisterModal();
      }
    });

    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !overlay.hidden) {
        closeRegisterModal();
      }
    });
  }

  const switchAuthModeBtn = document.getElementById('switchAuthMode');
  if (switchAuthModeBtn) {
    switchAuthModeBtn.addEventListener('click', (e) => {
      e.preventDefault();
      setAuthMode(authMode === 'register' ? 'login' : 'register');
    });
  }

  if (registerForm) {
    registerForm.addEventListener('submit', async (e) => {
      e.preventDefault();

      const email = document.getElementById('regEmail').value.trim();
      const pass = document.getElementById('regPass').value;

      if (authMode === 'register') {
        const nombre = document.getElementById('regNombre').value.trim();
        const apellido = document.getElementById('regApellido')?.value.trim() || '';
        const telefono = document.getElementById('regTelefono')?.value.trim() || '';

        if (!nombre || !email || pass.length < 6) {
          registerMsg.textContent = 'Completá todos los campos obligatorios (contraseña de al menos 6 caracteres).';
          registerMsg.style.color = 'var(--color-danger)';
          return;
        }

        registerSubmitBtn.disabled = true;
        registerMsg.style.color = 'var(--color-text-muted)';
        registerMsg.textContent = 'Creando tu cuenta...';

        try {
          const data = await window.registrarUsuario(nombre, email, pass, apellido, telefono);

          window.saveSession(data.token, {
            nombre: data.nombre,
            apellido,
            telefono,
            email,
            rol: data.rol,
            desde: new Date().toLocaleDateString('es-AR', {
              month: 'long',
              year: 'numeric'
            })
          });

          closeRegisterModal();
          if (typeof window.renderAuth === 'function') window.renderAuth();
          if (typeof window.showToast === 'function') {
            window.showToast(`¡Bienvenido, ${data.nombre.split(' ')[0]}!`);
          }
          window.location.href = '/';
        } catch (err) {
          registerMsg.style.color = 'var(--color-danger)';
          registerMsg.textContent =
            err.status === 409 || /registrad/i.test(err.message)
              ? 'Ese email ya tiene una cuenta. Probá iniciar sesión.'
              : 'No pudimos crear tu cuenta. Intentá de nuevo.';
        } finally {
          registerSubmitBtn.disabled = false;
        }
      } else {
        if (!email || !pass) {
          registerMsg.textContent = 'Ingresá tu email y contraseña.';
          registerMsg.style.color = 'var(--color-danger)';
          return;
        }

        registerSubmitBtn.disabled = true;
        registerMsg.style.color = 'var(--color-text-muted)';
        registerMsg.textContent = 'Ingresando...';

        try {
          const data = await window.loginUsuario(email, pass);
          const previo = window.getUser();

          window.saveSession(data.token, {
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
          });

          closeRegisterModal();
          if (typeof window.renderAuth === 'function') window.renderAuth();
          if (typeof window.showToast === 'function') {
            window.showToast(`¡Hola de nuevo, ${data.nombre.split(' ')[0]}!`);
          }
          window.location.href = '/';
        } catch (err) {
          registerMsg.style.color = 'var(--color-danger)';
          registerMsg.textContent = 'Email o contraseña incorrectos.';
        } finally {
          registerSubmitBtn.disabled = false;
        }
      }
    });
  }

  window.openAuthModal = openAuthModal;
  window.openRegisterModal = openRegisterModal;
})();

