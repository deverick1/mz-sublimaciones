/* =========================================================
   MZ Sublimaciones — Navegación, cabecera y menú de perfil
   ========================================================= */

(function () {
  'use strict';

  /* ---------- menú móvil ---------- */
  const navToggle = document.getElementById('navToggle');
  const mainNav = document.getElementById('mainNav');

  if (navToggle && mainNav) {
    navToggle.addEventListener('click', () => {
      const isOpen = mainNav.classList.toggle('is-open');
      navToggle.setAttribute('aria-expanded', String(isOpen));
    });

    mainNav.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', () => {
        mainNav.classList.remove('is-open');
        navToggle.setAttribute('aria-expanded', 'false');
      });
    });
  }

  /* ---------- año en el pie de página ---------- */
  const yearEl = document.getElementById('year');
  if (yearEl) {
    yearEl.textContent = new Date().getFullYear();
  }

  /* ---------- menú de usuario en cabecera (HTML en cabecera.html) ---------- */
  const registerBtn = document.getElementById('registerBtn');
  const userChip = document.getElementById('userChip');
  const userChipBtn = document.getElementById('userChipBtn');
  const userAvatar = document.getElementById('userAvatar');
  const userHello = document.getElementById('userHello');
  const userMenu = document.getElementById('userMenu');
  const userMenuRole = document.getElementById('userMenuRole');
  const menuItemAdmin = document.getElementById('menuItemAdmin');
  const menuItemPerfil = document.getElementById('menuItemPerfil');
  const logoutBtn = document.getElementById('logoutBtn');

  function closeUserMenu() {
    if (userMenu) userMenu.classList.remove('is-open');
    if (userChipBtn) userChipBtn.setAttribute('aria-expanded', 'false');
  }

  if (userChipBtn && userMenu) {
    userChipBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      const open = userMenu.classList.toggle('is-open');
      userChipBtn.setAttribute('aria-expanded', String(open));
    });

    document.addEventListener('click', (e) => {
      if (userChip && !userChip.contains(e.target)) {
        closeUserMenu();
      }
    });
  }

  if (logoutBtn) {
    logoutBtn.addEventListener('click', () => {
      closeUserMenu();
      if (typeof window.clearSession === 'function') {
        window.clearSession();
      }
      renderAuth();
      if (typeof window.showToast === 'function') {
        window.showToast('Cerraste sesión correctamente');
      }
    });
  }

  function renderAuth() {
    const user = typeof window.getUser === 'function' ? window.getUser() : null;
    const token = typeof window.getToken === 'function' ? window.getToken() : null;

    if (user && (token || user.rol || user.email)) {
      const esAdmin = user.rol === 'ADMIN';
      const esCliente = user.rol === 'CLIENTE';
      const primerNombre = String(user.nombre || '').trim().split(/\s+/)[0] || 'Usuario';

      if (registerBtn) {
        registerBtn.hidden = true;
        registerBtn.style.setProperty('display', 'none', 'important');
      }
      if (userChip) {
        userChip.hidden = false;
        userChip.style.removeProperty('display');
      }

      if (userAvatar && typeof window.initials === 'function') {
        userAvatar.textContent = window.initials(user.nombre);
      }
      if (userHello) {
        userHello.textContent = `Hola, ${primerNombre}`;
      }
      if (userMenuRole) {
        userMenuRole.textContent = esAdmin ? '🛠️ Administrador' : '👤 Cliente';
      }
      if (menuItemAdmin) {
        menuItemAdmin.hidden = !esAdmin;
        if (esAdmin) menuItemAdmin.style.removeProperty('display');
        else menuItemAdmin.style.setProperty('display', 'none', 'important');
      }
      if (menuItemPerfil) {
        menuItemPerfil.hidden = !esCliente;
        if (esCliente) menuItemPerfil.style.removeProperty('display');
        else menuItemPerfil.style.setProperty('display', 'none', 'important');
      }
    } else {
      closeUserMenu();
      if (userChip) {
        userChip.hidden = true;
        userChip.style.setProperty('display', 'none', 'important');
      }
      if (registerBtn) {
        registerBtn.hidden = false;
        registerBtn.style.removeProperty('display');
      }
      if (menuItemAdmin) {
        menuItemAdmin.hidden = true;
        menuItemAdmin.style.setProperty('display', 'none', 'important');
      }
      if (menuItemPerfil) {
        menuItemPerfil.hidden = true;
        menuItemPerfil.style.setProperty('display', 'none', 'important');
      }
    }
  }

  window.renderAuth = renderAuth;
  renderAuth();
})();
