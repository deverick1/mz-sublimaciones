/* =========================================================
   MZ Sublimaciones — Inicialización centralizada de iconos Lucide
   ========================================================= */
(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.MzIconos = api;
    root.mzRenderIcons = api.renderIcons;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  function renderIcons() {
    if (typeof window === 'undefined') return;
    if (window.lucide && typeof window.lucide.createIcons === 'function') {
      window.lucide.createIcons({
        attrs: {
          'stroke-width': 1.9
        }
      });
    }
  }

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', renderIcons);
    } else {
      renderIcons();
    }
  }

  return {
    renderIcons: renderIcons
  };
});
