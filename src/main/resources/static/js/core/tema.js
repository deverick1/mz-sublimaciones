/* =========================================================
   MZ Sublimaciones — Gestor de Tema Claro / Oscuro / Sistema
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.MZTema = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const STORAGE_KEY = 'mz_color_scheme';

  function normalizeStoredScheme(val) {
    if (val === 'light' || val === 'dark') return val;
    return null;
  }

  function resolveEffectiveScheme(stored, systemPrefersDark) {
    const clean = normalizeStoredScheme(stored);
    if (clean === 'dark' || clean === 'light') return clean;
    return systemPrefersDark ? 'dark' : 'light';
  }

  function computeNextToggleValue(stored, systemPrefersDark) {
    const effective = resolveEffectiveScheme(stored, systemPrefersDark);
    const target = effective === 'dark' ? 'light' : 'dark';
    const systemValue = systemPrefersDark ? 'dark' : 'light';
    return target === systemValue ? null : target;
  }

  function getStoredScheme() {
    try {
      return normalizeStoredScheme(localStorage.getItem(STORAGE_KEY));
    } catch (e) {
      return null;
    }
  }

  function isSystemDark() {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return false;
    }
    return window.matchMedia('(prefers-color-scheme: dark)').matches;
  }

  function syncThemeControlsUI(stored) {
    if (typeof document === 'undefined') return;
    const clean = normalizeStoredScheme(stored);
    const effective = resolveEffectiveScheme(clean, isSystemDark());
    const nextLabel = effective === 'dark' ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro';

    document.querySelectorAll('[data-theme-toggle]').forEach((btn) => {
      btn.setAttribute('aria-label', nextLabel);
      btn.setAttribute('title', nextLabel);
      btn.dataset.effectiveTheme = effective;
    });

    const activeChoice = clean || 'system';
    document.querySelectorAll('[data-theme-choice]').forEach((btn) => {
      const choice = btn.dataset.themeChoice;
      const isSelected = choice === activeChoice;
      btn.classList.toggle('is-active', isSelected);
      if (btn.getAttribute('role') === 'menuitemradio') {
        btn.setAttribute('aria-checked', String(isSelected));
      } else {
        btn.setAttribute('aria-pressed', String(isSelected));
      }
    });
  }

  function applyColorScheme(stored) {
    if (typeof document === 'undefined') return;
    const clean = normalizeStoredScheme(stored);
    const meta = document.querySelector('meta[name="color-scheme"]');
    if (meta) {
      meta.content = clean || 'light dark';
    }
    syncThemeControlsUI(clean);
  }

  function setStoredScheme(value) {
    const clean = normalizeStoredScheme(value);
    try {
      if (clean) {
        localStorage.setItem(STORAGE_KEY, clean);
      } else {
        localStorage.removeItem(STORAGE_KEY);
      }
    } catch (e) {
      // Aún sin storage, aplicamos en memoria al documento actual
    }
    applyColorScheme(clean);
    return clean;
  }

  function toggleTheme() {
    const next = computeNextToggleValue(getStoredScheme(), isSystemDark());
    return setStoredScheme(next);
  }

  if (typeof document !== 'undefined') {
    document.addEventListener('click', (e) => {
      const toggleBtn = e.target.closest('[data-theme-toggle]');
      if (toggleBtn) {
        toggleTheme();
        return;
      }

      const choiceBtn = e.target.closest('[data-theme-choice]');
      if (choiceBtn) {
        const choice = choiceBtn.dataset.themeChoice;
        setStoredScheme(choice === 'system' ? null : choice);
      }
    });

    if (typeof window !== 'undefined') {
      window.addEventListener('storage', (e) => {
        if (e.key === STORAGE_KEY) {
          applyColorScheme(normalizeStoredScheme(e.newValue));
        }
      });

      if (typeof window.matchMedia === 'function') {
        const mq = window.matchMedia('(prefers-color-scheme: dark)');
        if (typeof mq.addEventListener === 'function') {
          mq.addEventListener('change', () => {
            syncThemeControlsUI(getStoredScheme());
          });
        }
      }
    }

    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', () => applyColorScheme(getStoredScheme()));
    } else {
      applyColorScheme(getStoredScheme());
    }
  }

  return {
    STORAGE_KEY,
    normalizeStoredScheme,
    resolveEffectiveScheme,
    computeNextToggleValue,
    getStoredScheme,
    setStoredScheme,
    toggleTheme,
    applyColorScheme
  };
});
