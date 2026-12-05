/* =========================================================
   MZ Sublimaciones — Arranque anti-FOUC (tema y estado sesión)
   Se ejecuta síncrono en <head> para evitar parpadeo sin inline JS.
   ========================================================= */
(function () {
  'use strict';
  try {
    var scheme = localStorage.getItem('mz_color_scheme');
    if (scheme === 'light' || scheme === 'dark') {
      var meta = document.querySelector('meta[name="color-scheme"]');
      if (meta) meta.content = scheme;
    }
    var userRaw = localStorage.getItem('mzsub_user');
    var token = localStorage.getItem('mzsub_token');
    if (userRaw && (token || userRaw.indexOf('rol') !== -1 || userRaw.indexOf('email') !== -1)) {
      document.documentElement.dataset.mzSession = '1';
    }
  } catch (e) {}
})();
