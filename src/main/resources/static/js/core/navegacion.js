/* =========================================================
   MZ Sublimaciones — Navegación, desplegable Tienda y menú de perfil accesible
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.NavegacionTienda = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const TIENDA_SUBPATHS = new Set([
    '/catalogo-basicos',
    '/catalogo-tazas',
    '/catalogo-disenos-listos',
    '/catalogo-general'
  ]);

  function resolverRolMenu(rol) {
    const cleanRol = String(rol || '').trim().toUpperCase();
    if (cleanRol === 'ADMIN') {
      return {
        mostrarAdmin: true,
        mostrarPerfil: false,
        labelAdmin: 'Panel de administración',
        labelRol: 'Administrador'
      };
    }
    if (cleanRol === 'EMPLEADO') {
      return {
        mostrarAdmin: true,
        mostrarPerfil: false,
        labelAdmin: 'Panel de taller',
        labelRol: 'Taller / Empleado'
      };
    }
    return {
      mostrarAdmin: false,
      mostrarPerfil: true,
      labelAdmin: '',
      labelRol: 'Cliente'
    };
  }

  if (typeof document !== 'undefined') {
    const navToggle = document.getElementById('navToggle');
    const mainNav = document.getElementById('mainNav');
    const mobileNavControls = document.getElementById('mobileNavControls');
    const headerActions = document.querySelector('.header-actions');
    const themeToggleBtn = document.getElementById('themeToggleBtn');
    const navAuth = document.getElementById('navAuth');
    const cartBtn = document.getElementById('cartBtn');
    const tiendaDropdown = document.getElementById('navTiendaDropdown');
    const tiendaBtn = document.getElementById('navTiendaBtn');
    const tiendaMenu = document.getElementById('navTiendaMenu');

    const supportsPopover = typeof HTMLElement !== 'undefined' && Object.hasOwn(HTMLElement.prototype, 'popover');
    const supportsInvokers = typeof HTMLButtonElement !== 'undefined' && 'commandForElement' in HTMLButtonElement.prototype;
    const supportsAnchorPos = typeof CSS !== 'undefined' && typeof CSS.supports === 'function' && CSS.supports('position-area: block-end');
    const supportsFocusgroup = typeof HTMLElement !== 'undefined' && 'focusGroup' in HTMLElement.prototype;
    const wideMq = typeof window !== 'undefined' && typeof window.matchMedia === 'function'
      ? window.matchMedia('(min-width: 769px)')
      : { matches: true };

    function syncHeaderControlPlacement() {
      if (!mobileNavControls || !headerActions || !themeToggleBtn || !navAuth || !cartBtn) return;

      if (wideMq.matches) {
        if (themeToggleBtn.parentElement !== headerActions) {
          headerActions.insertBefore(themeToggleBtn, cartBtn);
        }
        if (navAuth.parentElement !== headerActions) {
          headerActions.insertBefore(navAuth, cartBtn);
        }
      } else {
        mobileNavControls.append(themeToggleBtn, navAuth);
      }
    }

    syncHeaderControlPlacement();

    /* ---------- Desplegable de Navegación "Tienda" (solo clic + Popover/Anchor) ---------- */
    if (tiendaDropdown && tiendaBtn && tiendaMenu) {
      function positionTiendaFallback() {
        if (!wideMq.matches || supportsAnchorPos) return;
        const triggerRect = tiendaBtn.getBoundingClientRect();
        tiendaMenu.style.position = 'fixed';
        tiendaMenu.style.margin = '0';

        const menuRect = tiendaMenu.getBoundingClientRect();
        const vw = window.innerWidth || document.documentElement.clientWidth;
        const vh = window.innerHeight || document.documentElement.clientHeight;
        const gap = 8;

        let top = triggerRect.bottom + gap;
        if (top + menuRect.height > vh - 12 && triggerRect.top - menuRect.height - gap > 12) {
          top = triggerRect.top - menuRect.height - gap;
        }
        const left = Math.max(12, Math.min(triggerRect.left, vw - menuRect.width - 12));
        tiendaMenu.style.top = `${Math.round(top)}px`;
        tiendaMenu.style.left = `${Math.round(left)}px`;
      }

      function clearTiendaFallback() {
        tiendaMenu.style.removeProperty('position');
        tiendaMenu.style.removeProperty('margin');
        tiendaMenu.style.removeProperty('top');
        tiendaMenu.style.removeProperty('left');
      }

      function syncTiendaLayoutMode() {
        const isWide = Boolean(wideMq.matches);

        if (isWide && supportsPopover) {
          tiendaMenu.setAttribute('popover', 'auto');
          tiendaMenu.classList.remove('is-open');
          tiendaMenu.hidden = false;
          const isOpenNow = tiendaMenu.matches(':popover-open');
          tiendaBtn.setAttribute('aria-expanded', String(isOpenNow));
          if (!isOpenNow) clearTiendaFallback();
        } else {
          if (supportsPopover && tiendaMenu.hasAttribute('popover')) {
            if (tiendaMenu.matches(':popover-open')) {
              try { tiendaMenu.hidePopover(); } catch (e) {}
            }
            tiendaMenu.removeAttribute('popover');
          }
          clearTiendaFallback();
          tiendaMenu.classList.remove('is-open');
          tiendaMenu.hidden = true;
          tiendaBtn.setAttribute('aria-expanded', 'false');
        }
      }

      syncTiendaLayoutMode();
      if (typeof wideMq.addEventListener === 'function') {
        wideMq.addEventListener('change', syncTiendaLayoutMode);
      }

      if (supportsPopover) {
        tiendaMenu.addEventListener('toggle', (e) => {
          const opened = e.newState === 'open';
          tiendaBtn.setAttribute('aria-expanded', String(opened));
          if (opened) {
            positionTiendaFallback();
          } else {
            clearTiendaFallback();
          }
        });
      }

      tiendaBtn.addEventListener('click', (e) => {
        if (!wideMq.matches || !supportsPopover) {
          e.preventDefault();
          const willOpen = tiendaMenu.hidden;
          tiendaMenu.hidden = !willOpen;
          tiendaMenu.classList.toggle('is-open', willOpen);
          tiendaBtn.setAttribute('aria-expanded', String(willOpen));
          if (willOpen && wideMq.matches && !supportsPopover) {
            positionTiendaFallback();
          } else if (!willOpen) {
            clearTiendaFallback();
          }
        }
      });

      tiendaDropdown.addEventListener('focusout', (e) => {
        if (!wideMq.matches) return;
        const nextTarget = e.relatedTarget;
        if (nextTarget && !tiendaDropdown.contains(nextTarget)) {
          if (supportsPopover && tiendaMenu.matches(':popover-open')) {
            try { tiendaMenu.hidePopover(); } catch (err) {}
          } else if (!tiendaMenu.hidden) {
            tiendaMenu.classList.remove('is-open');
            tiendaMenu.hidden = true;
            tiendaBtn.setAttribute('aria-expanded', 'false');
          }
        }
      });

      if (!supportsPopover) {
        document.addEventListener('click', (e) => {
          if (!tiendaDropdown.contains(e.target) && !tiendaMenu.hidden) {
            tiendaMenu.classList.remove('is-open');
            tiendaMenu.hidden = true;
            tiendaBtn.setAttribute('aria-expanded', 'false');
          }
        });
      }
    }

    /* ---------- Menú móvil + Indicador aria-current="page" ---------- */
    if (navToggle && mainNav) {
      function closeMobileNav(restoreFocus = false) {
        if (!mainNav.classList.contains('is-open')) return;
        mainNav.classList.remove('is-open');
        navToggle.setAttribute('aria-expanded', 'false');
        if (restoreFocus) {
          navToggle.focus();
        }
      }

      if (typeof wideMq.addEventListener === 'function') {
        wideMq.addEventListener('change', () => {
          syncHeaderControlPlacement();
          if (wideMq.matches) closeMobileNav(false);
        });
      }

      navToggle.addEventListener('click', () => {
        const isOpen = mainNav.classList.toggle('is-open');
        navToggle.setAttribute('aria-expanded', String(isOpen));
      });

      mainNav.querySelectorAll('a').forEach((link) => {
        link.addEventListener('click', () => {
          closeMobileNav(false);
          if (tiendaMenu && supportsPopover && wideMq.matches && tiendaMenu.matches(':popover-open')) {
            try { tiendaMenu.hidePopover(); } catch (e) {}
          }
        });
      });

      document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && mainNav.classList.contains('is-open')) {
          e.preventDefault();
          closeMobileNav(true);
        }
      });

      document.addEventListener('click', (e) => {
        if (mainNav.classList.contains('is-open') && !mainNav.contains(e.target) && !navToggle.contains(e.target)) {
          closeMobileNav(false);
        }
      });

      if (typeof window !== 'undefined' && window.location) {
        const currentPath = window.location.pathname;
        mainNav.querySelectorAll('a[href]').forEach((link) => {
          const href = link.getAttribute('href');
          if (href && href === currentPath) {
            link.setAttribute('aria-current', 'page');
          } else {
            link.removeAttribute('aria-current');
          }
        });

        if (tiendaBtn) {
          tiendaBtn.classList.toggle('is-current-parent', TIENDA_SUBPATHS.has(currentPath));
        }
      }
    }

    const yearEl = document.getElementById('year');
    if (yearEl) {
      yearEl.textContent = new Date().getFullYear();
    }

    /* ---------- Menú Desplegable "Hola, usuario" ---------- */
    const registerBtn = document.getElementById('registerBtn');
    const userChip = document.getElementById('userChip');
    const userChipBtn = document.getElementById('userChipBtn');
    const userAvatar = document.getElementById('userAvatar');
    const userHello = document.getElementById('userHello');
    const userMenu = document.getElementById('userMenu');
    const userMenuAvatar = document.getElementById('userMenuAvatar');
    const userMenuName = document.getElementById('userMenuName');
    const userMenuEmail = document.getElementById('userMenuEmail');
    const userMenuRole = document.getElementById('userMenuRole');
    const menuItemAdmin = document.getElementById('menuItemAdmin');
    const menuItemAdminLabel = document.getElementById('menuItemAdminLabel');
    const menuItemPerfil = document.getElementById('menuItemPerfil');
    const menuItemDescargas = document.getElementById('menuItemDescargas');
    const logoutBtn = document.getElementById('logoutBtn');

    let openFromKeyboard = false;
    let pointerPressedOnTrigger = false;

    function getMenuItems() {
      if (!userMenu) return [];
      return [...userMenu.querySelectorAll('a.user-menu-item:not([hidden]), button.user-menu-item:not([hidden])')]
        .filter((el) => !el.disabled && el.offsetParent !== null);
    }

    function isMenuOpen() {
      if (!userMenu) return false;
      if (supportsPopover) {
        try {
          return userMenu.matches(':popover-open');
        } catch (e) {
          return userMenu.classList.contains('is-open');
        }
      }
      return userMenu.classList.contains('is-open');
    }

    function positionMenuFallback() {
      if (!userMenu || !userChipBtn || supportsAnchorPos) return;
      const triggerRect = userChipBtn.getBoundingClientRect();
      userMenu.style.position = 'fixed';
      userMenu.style.margin = '0';

      const menuRect = userMenu.getBoundingClientRect();
      const vw = window.innerWidth || document.documentElement.clientWidth;
      const vh = window.innerHeight || document.documentElement.clientHeight;
      const gap = 8;

      let top = triggerRect.bottom + gap;
      if (top + menuRect.height > vh - 12 && triggerRect.top - menuRect.height - gap > 12) {
        top = triggerRect.top - menuRect.height - gap;
      }

      let left = triggerRect.right - menuRect.width;
      left = Math.max(12, Math.min(left, vw - menuRect.width - 12));

      userMenu.style.top = `${Math.round(top)}px`;
      userMenu.style.left = `${Math.round(left)}px`;
      userMenu.style.right = 'auto';
      userMenu.style.bottom = 'auto';
    }

    function clearFallbackPosition() {
      if (!userMenu || supportsAnchorPos) return;
      userMenu.style.removeProperty('top');
      userMenu.style.removeProperty('left');
      userMenu.style.removeProperty('right');
      userMenu.style.removeProperty('bottom');
      userMenu.style.removeProperty('position');
      userMenu.style.removeProperty('margin');
    }

    function openUserMenu(viaKeyboard) {
      if (!userMenu || !userChipBtn) return;
      openFromKeyboard = Boolean(viaKeyboard);
      if (supportsPopover) {
        if (!isMenuOpen()) {
          try {
            userMenu.showPopover({ source: userChipBtn });
          } catch (e) {
            userMenu.showPopover();
          }
        }
      } else {
        userMenu.classList.add('is-open');
        userChipBtn.setAttribute('aria-expanded', 'true');
        positionMenuFallback();
        if (openFromKeyboard) {
          const items = getMenuItems();
          if (items[0]) items[0].focus();
        }
      }
    }

    function closeUserMenu(restoreFocus = false, viaPointer = false) {
      if (!userMenu || !userChipBtn) return;
      if (restoreFocus) {
        userChipBtn.focus({ focusVisible: !viaPointer });
      }
      if (supportsPopover) {
        if (isMenuOpen()) {
          userMenu.hidePopover();
        }
      } else {
        userMenu.classList.remove('is-open');
        userChipBtn.setAttribute('aria-expanded', 'false');
        clearFallbackPosition();
      }
    }

    if (userChipBtn && userMenu) {
      userChipBtn.addEventListener('pointerdown', () => {
        pointerPressedOnTrigger = true;
      });

      userChipBtn.addEventListener('keydown', (e) => {
        if (e.key === 'ArrowDown') {
          e.preventDefault();
          if (!isMenuOpen()) {
            openUserMenu(true);
          } else {
            const items = getMenuItems();
            if (items[0]) items[0].focus();
          }
        } else if (e.key === 'Enter' || e.key === ' ') {
          openFromKeyboard = true;
        }
      });

      if (!supportsInvokers || !supportsPopover) {
        userChipBtn.addEventListener('click', (e) => {
          e.preventDefault();
          const viaKb = e.detail === 0 || !pointerPressedOnTrigger;
          pointerPressedOnTrigger = false;
          if (isMenuOpen()) {
            closeUserMenu();
          } else {
            openUserMenu(viaKb);
          }
        });
      }

      if (supportsPopover) {
        userMenu.addEventListener('toggle', (e) => {
          const opened = e.newState === 'open';
          userChipBtn.setAttribute('aria-expanded', String(opened));
          if (opened) {
            positionMenuFallback();
            if (openFromKeyboard) {
              const items = getMenuItems();
              if (items[0]) items[0].focus();
            }
            openFromKeyboard = false;
          } else {
            clearFallbackPosition();
          }
        });
      } else {
        document.addEventListener('click', (e) => {
          if (userChip && !userChip.contains(e.target)) {
            closeUserMenu(false);
          }
        });
      }

      if (!supportsFocusgroup) {
        const menuList = userMenu.querySelector('.user-menu-list');
        if (menuList) {
          menuList.setAttribute('role', 'menu');
          menuList.querySelectorAll('a.user-menu-item, button.user-menu-item').forEach((el) => {
            if (!el.hasAttribute('role')) el.setAttribute('role', 'menuitem');
          });
        }
      }

      userMenu.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
          e.preventDefault();
          e.stopPropagation();
          closeUserMenu(true, false);
          return;
        }
        if (e.key === 'Tab') {
          closeUserMenu(false);
          return;
        }
        if (!supportsFocusgroup && ['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(e.key)) {
          const items = getMenuItems();
          if (items.length === 0) return;
          e.preventDefault();
          const idx = items.indexOf(document.activeElement);
          let nextIdx = 0;
          if (e.key === 'Home') nextIdx = 0;
          else if (e.key === 'End') nextIdx = items.length - 1;
          else if (e.key === 'ArrowDown') nextIdx = idx < 0 ? 0 : (idx + 1) % items.length;
          else if (e.key === 'ArrowUp') nextIdx = idx < 0 ? items.length - 1 : (idx - 1 + items.length) % items.length;
          items[nextIdx].focus({ preventScroll: true });
        }
      });

      userMenu.addEventListener('focusout', () => {
        window.setTimeout(() => {
          if (isMenuOpen() && userChip && !userChip.contains(document.activeElement)) {
            closeUserMenu(false);
          }
        }, 0);
      });

      userMenu.querySelectorAll('a.user-menu-item').forEach((link) => {
        link.addEventListener('click', () => closeUserMenu(false));
      });
    }

    if (logoutBtn) {
      logoutBtn.addEventListener('click', (e) => {
        const fromPointer = e.detail !== 0;
        closeUserMenu(true, fromPointer);
        if (typeof window.clearSession === 'function') {
          window.clearSession();
        }
        renderAuth();
        if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function' && typeof CustomEvent === 'function') {
          window.dispatchEvent(new CustomEvent('mz:auth-changed', {
            detail: { authenticated: false, user: null }
          }));
        }
        if (typeof window.showToast === 'function') {
          window.showToast('Cerraste sesión correctamente');
        }
        if (window.location && window.location.pathname === '/perfil') {
          window.location.href = '/';
        }
      });
    }

    function toggleItemVisible(el, visible) {
      if (!el) return;
      el.hidden = !visible;
      if (visible) el.style.removeProperty('display');
      else el.style.setProperty('display', 'none', 'important');
    }

    function renderAuth() {
      const user = typeof window.getUser === 'function' ? window.getUser() : null;
      const token = typeof window.getToken === 'function' ? window.getToken() : null;

      if (user && (token || user.rol || user.email)) {
        document.documentElement.dataset.mzSession = '1';
        const roleConfig = resolverRolMenu(user.rol);
        const nombreCompleto = String(user.nombre || '').trim() || 'Usuario';
        const primerNombre = nombreCompleto.split(/\s+/)[0] || 'Usuario';
        const sig = typeof window.initials === 'function' ? window.initials(nombreCompleto) : primerNombre.slice(0, 2).toUpperCase();

        if (registerBtn) {
          registerBtn.hidden = true;
          registerBtn.style.setProperty('display', 'none', 'important');
        }
        if (userChip) {
          userChip.hidden = false;
          userChip.style.removeProperty('display');
        }

        if (userAvatar) userAvatar.textContent = sig;
        if (userMenuAvatar) userMenuAvatar.textContent = sig;
        if (userHello) userHello.textContent = `Hola, ${primerNombre}`;
        if (userMenuName) userMenuName.textContent = nombreCompleto;
        if (userMenuEmail) userMenuEmail.textContent = user.email || '';
        if (userMenuRole) userMenuRole.textContent = roleConfig.labelRol;
        if (menuItemAdminLabel && roleConfig.labelAdmin) {
          menuItemAdminLabel.textContent = roleConfig.labelAdmin;
        }

        toggleItemVisible(menuItemAdmin, roleConfig.mostrarAdmin);
        toggleItemVisible(menuItemPerfil, roleConfig.mostrarPerfil);
        toggleItemVisible(menuItemDescargas, roleConfig.mostrarPerfil);
      } else {
        delete document.documentElement.dataset.mzSession;
        closeUserMenu(false);
        if (userChip) {
          userChip.hidden = true;
          userChip.style.setProperty('display', 'none', 'important');
        }
        if (registerBtn) {
          registerBtn.hidden = false;
          registerBtn.style.removeProperty('display');
        }
        toggleItemVisible(menuItemAdmin, false);
        toggleItemVisible(menuItemPerfil, false);
        toggleItemVisible(menuItemDescargas, false);
      }
    }

    window.renderAuth = renderAuth;
    renderAuth();
  }

  return {
    resolverRolMenu: resolverRolMenu
  };
});
