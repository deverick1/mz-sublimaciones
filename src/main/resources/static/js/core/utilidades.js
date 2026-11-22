/* =========================================================
   MZ Sublimaciones — Utilidades globales (formateo, íconos, toast)
   ========================================================= */

(function () {
  'use strict';

  const CATEGORY_LABELS = {
    papeleria: 'Papelería',
    insumo: 'Sublimación',
    general: 'Papelería'
  };

  const CATEGORY_COLORS = {
    papeleria: '#12A6B0',
    insumo: '#D6336C',
    general: '#12A6B0'
  };

  const ICONS = {
    mug: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M10 10h22v18a11 11 0 0 1-22 0z"/><path d="M32 16h4a6 6 0 0 1 0 12h-4"/></svg>',
    shirt: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linejoin="round"><path d="M16 8 8 14v8h5v18h22V22h5v-8l-8-6-8 5z"/></svg>',
    plate: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="24" cy="24" r="15"/><circle cx="24" cy="24" r="6"/></svg>',
    keychain: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="16" cy="14" r="6"/><path d="M20 18l14 14M28 26l6-6M32 30l6-6" stroke-linecap="round"/></svg>',
    paper: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="10" y="8" width="20" height="32" rx="2"/><path d="M30 14h8v22a4 4 0 0 1-8 0z"/></svg>',
    press: '<svg viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="2.5"><rect x="8" y="10" width="32" height="8" rx="1.5"/><path d="M24 22v10M18 32h12" stroke-linecap="round"/><rect x="10" y="34" width="28" height="6" rx="1.5"/></svg>'
  };

  const WHATSAPP_NUMBER = '5493624941616';

  function money(n) {
    if (n === undefined || n === null) return '$0';
    return '$' + Number(n || 0).toLocaleString('es-AR');
  }

  function escapeAttr(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/"/g, '&quot;')
      .replace(/</g, '&lt;');
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function initials(nombre) {
    return String(nombre || 'MZ')
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((w) => (w[0] ? w[0].toUpperCase() : ''))
      .join('');
  }

  function productVisual(product) {
    if (product && product.photo) {
      return `<img src="${escapeAttr(product.photo)}" alt="${escapeAttr(product.name)}">`;
    }
    return (product && ICONS[product.icon]) || ICONS.paper;
  }

  let toastTimer = null;

  function showToast(message) {
    const toast = document.getElementById('toast');
    if (!toast) return;

    toast.textContent = message;
    toast.classList.add('is-visible');

    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      toast.classList.remove('is-visible');
    }, 2200);
  }

  const MAX_CART_IMAGE_DATA_URL_LENGTH = 32768;

  function sanitizeCartImageRef(value, maxLength = MAX_CART_IMAGE_DATA_URL_LENGTH) {
    if (typeof value !== 'string') return value;
    if (value.startsWith('data:image/') && value.length > maxLength) {
      return null;
    }
    return value;
  }

  function sanitizeUnitImages(unit, stripAllDataUrls) {
    if (!unit || typeof unit !== 'object') return unit;
    const maxLen = stripAllDataUrls ? 0 : MAX_CART_IMAGE_DATA_URL_LENGTH;
    const sanitizedUnit = Object.assign({}, unit);
    ['preview', 'previewFrente', 'previewEspalda'].forEach((prop) => {
      if (sanitizedUnit[prop]) {
        sanitizedUnit[prop] = sanitizeCartImageRef(sanitizedUnit[prop], maxLen);
      }
    });
    return sanitizedUnit;
  }

  function sanitizeCartItemsForStorage(items, options = {}) {
    const stripAllDataUrls = Boolean(options.stripAllDataUrls);
    const maxFotoLen = stripAllDataUrls ? 0 : MAX_CART_IMAGE_DATA_URL_LENGTH;
    return (Array.isArray(items) ? items : []).map((item) => {
      if (!item || typeof item !== 'object') return item;
      const sanitizedItem = Object.assign({}, item);
      if (sanitizedItem.foto) {
        sanitizedItem.foto = sanitizeCartImageRef(sanitizedItem.foto, maxFotoLen);
      }
      if (Array.isArray(sanitizedItem.unidades)) {
        sanitizedItem.unidades = sanitizedItem.unidades.map((u) => sanitizeUnitImages(u, stripAllDataUrls));
      }
      return sanitizedItem;
    });
  }

  function isQuotaExceededError(err) {
    if (!err) return false;
    return (
      err.name === 'QuotaExceededError' ||
      err.name === 'NS_ERROR_DOM_QUOTA_REACHED' ||
      err.code === 22 ||
      err.code === 1014 ||
      (typeof err.message === 'string' && err.message.toLowerCase().includes('quota'))
    );
  }

  function saveCartToStorage(items) {
    const primaryPayload = sanitizeCartItemsForStorage(items, { stripAllDataUrls: false });
    try {
      localStorage.setItem('mz_cart', JSON.stringify(primaryPayload));
      return primaryPayload;
    } catch (err) {
      if (!isQuotaExceededError(err)) throw err;
      const compactPayload = sanitizeCartItemsForStorage(items, { stripAllDataUrls: true });
      localStorage.setItem('mz_cart', JSON.stringify(compactPayload));
      return compactPayload;
    }
  }

  window.CATEGORY_LABELS = CATEGORY_LABELS;
  window.CATEGORY_COLORS = CATEGORY_COLORS;
  window.ICONS = ICONS;
  window.WHATSAPP_NUMBER = WHATSAPP_NUMBER;
  window.money = money;
  window.escapeAttr = escapeAttr;
  window.escapeHtml = escapeHtml;
  window.initials = initials;
  window.productVisual = productVisual;
  window.showToast = showToast;
  window.sanitizeCartImageRef = sanitizeCartImageRef;
  window.sanitizeCartItemsForStorage = sanitizeCartItemsForStorage;
  window.saveCartToStorage = saveCartToStorage;
})();

