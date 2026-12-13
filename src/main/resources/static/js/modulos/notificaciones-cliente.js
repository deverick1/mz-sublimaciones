/* =========================================================
   MZ Sublimaciones — Campana de notificaciones in-app del cliente
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.NotificacionesCliente = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const POLL_INTERVAL_MS = 30000;

  function esClienteAutenticado(user, token) {
    if (!user || typeof user !== 'object') return false;
    const rol = String(user.rol || '').trim().toUpperCase();
    if (rol !== 'CLIENTE') return false;
    return Boolean(token || user.email);
  }

  function formatearContadorBadge(count) {
    const n = Math.max(0, Number(count) || 0);
    if (n <= 0) return '';
    return n > 99 ? '99+' : String(n);
  }

  function formatearAriaNotificaciones(count) {
    const n = Math.max(0, Number(count) || 0);
    if (n === 0) return 'Notificaciones, sin avisos nuevos';
    if (n === 1) return 'Notificaciones, 1 sin leer';
    return `Notificaciones, ${n} sin leer`;
  }

  function formatearSubtituloPanel(count) {
    const n = Math.max(0, Number(count) || 0);
    if (n === 0) return 'Estás al día';
    if (n === 1) return '1 aviso sin leer';
    return `${n} avisos sin leer`;
  }

  function claseBadgeEstado(estadoNuevo) {
    const clean = String(estadoNuevo || '').trim().toUpperCase();
    switch (clean) {
      case 'CONFIRMADO':
        return 'notif-estado-badge--confirmado';
      case 'EN_PRODUCCION':
        return 'notif-estado-badge--produccion';
      case 'TERMINADO':
      case 'PAGADO_DISPONIBLE':
        return 'notif-estado-badge--terminado';
      case 'ENTREGADO':
        return 'notif-estado-badge--entregado';
      case 'CANCELADO':
        return 'notif-estado-badge--cancelado';
      default:
        return 'notif-estado-badge--neutro';
    }
  }

  function formatearTiempoRelativo(isoString, nowMs) {
    if (!isoString) return '';
    const parsed = Date.parse(isoString);
    if (Number.isNaN(parsed)) return '';
    const ref = typeof nowMs === 'number' ? nowMs : Date.now();
    const diffSec = Math.max(0, Math.floor((ref - parsed) / 1000));
    if (diffSec < 60) return 'Recién';
    const diffMin = Math.floor(diffSec / 60);
    if (diffMin < 60) return `Hace ${diffMin} min`;
    const diffHours = Math.floor(diffMin / 60);
    if (diffHours < 24) return `Hace ${diffHours} h`;
    const diffDays = Math.floor(diffHours / 24);
    if (diffDays === 1) return 'Ayer';
    if (diffDays < 7) return `Hace ${diffDays} días`;
    try {
      return new Date(parsed).toLocaleDateString('es-AR', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric'
      });
    } catch (e) {
      return '';
    }
  }

  function escapeHtmlSafe(value) {
    if (typeof window !== 'undefined' && typeof window.escapeHtml === 'function') {
      return window.escapeHtml(value);
    }
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function escapeAttrSafe(value) {
    if (typeof window !== 'undefined' && typeof window.escapeAttr === 'function') {
      return window.escapeAttr(value);
    }
    return escapeHtmlSafe(value);
  }

  function renderListaNotificacionesHtml(notificaciones) {
    const items = Array.isArray(notificaciones) ? notificaciones : [];
    if (items.length === 0) {
      return '<p class="notif-empty">Todavía no tenés avisos sobre tus pedidos.</p>';
    }

    return items
      .map((n) => {
        const unreadClass = n.leida ? '' : ' notif-item--unread';
        const badgeClass = claseBadgeEstado(n.estadoNuevo);
        const numero = escapeHtmlSafe(n.numeroPedido || (n.pedidoId ? `#${n.pedidoId}` : 'Pedido'));
        const estadoLabel = escapeHtmlSafe(n.estadoNuevoEtiqueta || n.estadoNuevo || 'Actualizado');
        const mensaje = escapeHtmlSafe(n.mensaje || n.titulo || '');
        const tiempo = escapeHtmlSafe(formatearTiempoRelativo(n.fechaCreacion));
        const idAttr = escapeAttrSafe(n.id);

        return `
          <article class="notif-item${unreadClass}" role="listitem" data-notif-id="${idAttr}">
            <div class="notif-item-top">
              <span class="notif-item-order">
                ${n.leida ? '' : '<span class="notif-unread-dot" aria-hidden="true"></span>'}
                <strong>Pedido ${numero}</strong>
              </span>
              <span class="notif-estado-badge ${badgeClass}">${estadoLabel}</span>
            </div>
            <p class="notif-item-msg">${mensaje}</p>
            <div class="notif-item-meta">
              <span class="notif-item-time">${tiempo}</span>
              ${n.leida
                ? '<span class="notif-read-label">Leída</span>'
                : `<button type="button" class="notif-mark-read-btn" data-notif-read="${idAttr}">Marcar como leída</button>`}
            </div>
          </article>
        `;
      })
      .join('');
  }

  if (typeof document !== 'undefined') {
    const notifWrap = document.getElementById('notifWrap');
    const notifBtn = document.getElementById('notifBtn');
    const notifCount = document.getElementById('notifCount');
    const notifPanel = document.getElementById('notifPanel');
    const notifPanelSubtitle = document.getElementById('notifPanelSubtitle');
    const notifMarkAllBtn = document.getElementById('notifMarkAllBtn');
    const notifList = document.getElementById('notifList');

    if (notifWrap && notifBtn && notifPanel && notifList) {
      const supportsPopover = typeof HTMLElement !== 'undefined' && Object.hasOwn(HTMLElement.prototype, 'popover');
      const supportsAnchorPos = typeof CSS !== 'undefined' && typeof CSS.supports === 'function' && CSS.supports('position-area: block-end');

      let estado = { noLeidas: 0, notificaciones: [] };
      let pollTimerId = null;
      let cargando = false;

      function isPanelOpen() {
        if (supportsPopover) {
          try {
            return notifPanel.matches(':popover-open');
          } catch (e) {
            return notifPanel.classList.contains('is-open');
          }
        }
        return notifPanel.classList.contains('is-open');
      }

      function positionPanelFallback() {
        if (supportsAnchorPos) return;
        const triggerRect = notifBtn.getBoundingClientRect();
        notifPanel.style.position = 'fixed';
        notifPanel.style.margin = '0';

        const panelRect = notifPanel.getBoundingClientRect();
        const vw = window.innerWidth || document.documentElement.clientWidth;
        const vh = window.innerHeight || document.documentElement.clientHeight;
        const gap = 8;

        let top = triggerRect.bottom + gap;
        if (top + panelRect.height > vh - 12 && triggerRect.top - panelRect.height - gap > 12) {
          top = triggerRect.top - panelRect.height - gap;
        }
        let left = triggerRect.right - panelRect.width;
        left = Math.max(12, Math.min(left, vw - panelRect.width - 12));

        notifPanel.style.top = `${Math.round(top)}px`;
        notifPanel.style.left = `${Math.round(left)}px`;
        notifPanel.style.right = 'auto';
        notifPanel.style.bottom = 'auto';
      }

      function clearPanelFallback() {
        if (supportsAnchorPos) return;
        notifPanel.style.removeProperty('top');
        notifPanel.style.removeProperty('left');
        notifPanel.style.removeProperty('right');
        notifPanel.style.removeProperty('bottom');
        notifPanel.style.removeProperty('position');
        notifPanel.style.removeProperty('margin');
      }

      function openPanel() {
        if (supportsPopover) {
          if (!isPanelOpen()) {
            try {
              notifPanel.showPopover({ source: notifBtn });
            } catch (e) {
              notifPanel.showPopover();
            }
          }
        } else {
          notifPanel.classList.add('is-open');
          notifBtn.setAttribute('aria-expanded', 'true');
          positionPanelFallback();
        }
        cargarNotificaciones();
      }

      function closePanel(restoreFocus) {
        if (supportsPopover) {
          if (isPanelOpen()) {
            try { notifPanel.hidePopover(); } catch (e) {}
          }
        } else {
          notifPanel.classList.remove('is-open');
          notifBtn.setAttribute('aria-expanded', 'false');
          clearPanelFallback();
        }
        if (restoreFocus) {
          notifBtn.focus();
        }
      }

      function renderEstado() {
        const badgeText = formatearContadorBadge(estado.noLeidas);
        if (notifCount) {
          notifCount.textContent = badgeText || '0';
          notifCount.hidden = !badgeText;
        }
        notifBtn.setAttribute('aria-label', formatearAriaNotificaciones(estado.noLeidas));
        if (notifPanelSubtitle) {
          notifPanelSubtitle.textContent = formatearSubtituloPanel(estado.noLeidas);
        }
        if (notifMarkAllBtn) {
          notifMarkAllBtn.hidden = !(Number(estado.noLeidas) > 0);
        }
        notifList.innerHTML = renderListaNotificacionesHtml(estado.notificaciones);
      }

      function obtenerFetcher() {
        if (typeof window.authFetch === 'function') {
          return window.authFetch;
        }
        return (url, opts) => fetch(url, Object.assign({ credentials: 'same-origin' }, opts));
      }

      async function cargarNotificaciones() {
        const user = typeof window.getUser === 'function' ? window.getUser() : null;
        const token = typeof window.getToken === 'function' ? window.getToken() : null;
        if (!esClienteAutenticado(user, token) || cargando) return;
        cargando = true;
        try {
          const res = await obtenerFetcher()('/api/cliente/notificaciones', {
            method: 'GET',
            headers: { Accept: 'application/json' }
          });
          if (!res.ok) return;
          const data = await res.json();
          if (data && typeof data === 'object') {
            estado = {
              noLeidas: Math.max(0, Number(data.noLeidas) || 0),
              notificaciones: Array.isArray(data.notificaciones) ? data.notificaciones : []
            };
            renderEstado();
          }
        } catch (ignored) {
          /* silencio ante red caída en polling en segundo plano */
        } finally {
          cargando = false;
        }
      }

      async function marcarComoLeida(id) {
        if (!id) return;
        try {
          const res = await obtenerFetcher()(`/api/cliente/notificaciones/${encodeURIComponent(id)}/leer`, {
            method: 'PATCH',
            headers: { Accept: 'application/json' }
          });
          if (!res.ok) return;
          const actualizada = await res.json();
          estado.notificaciones = estado.notificaciones.map((n) =>
            String(n.id) === String(id) ? Object.assign({}, n, actualizada, { leida: true }) : n
          );
          estado.noLeidas = estado.notificaciones.filter((n) => !n.leida).length;
          renderEstado();
        } catch (ignored) {
          /* ignorar fallo transitorio */
        }
      }

      async function marcarTodasComoLeidas() {
        if (notifMarkAllBtn) notifMarkAllBtn.disabled = true;
        try {
          const res = await obtenerFetcher()('/api/cliente/notificaciones/leer-todas', {
            method: 'PATCH',
            headers: { Accept: 'application/json' }
          });
          if (!res.ok) return;
          estado.notificaciones = estado.notificaciones.map((n) => Object.assign({}, n, { leida: true }));
          estado.noLeidas = 0;
          renderEstado();
        } catch (ignored) {
          /* ignorar fallo transitorio */
        } finally {
          if (notifMarkAllBtn) notifMarkAllBtn.disabled = false;
        }
      }

      function detenerPolling() {
        if (pollTimerId !== null) {
          window.clearInterval(pollTimerId);
          pollTimerId = null;
        }
      }

      function iniciarPolling() {
        detenerPolling();
        pollTimerId = window.setInterval(() => {
          if (!document.hidden) {
            cargarNotificaciones();
          }
        }, POLL_INTERVAL_MS);
      }

      function sincronizarVisibilidadPorSesion() {
        const user = typeof window.getUser === 'function' ? window.getUser() : null;
        const token = typeof window.getToken === 'function' ? window.getToken() : null;
        const activo = esClienteAutenticado(user, token);

        notifWrap.hidden = !activo;
        if (activo) {
          notifWrap.style.removeProperty('display');
          cargarNotificaciones();
          iniciarPolling();
        } else {
          notifWrap.style.setProperty('display', 'none', 'important');
          detenerPolling();
          closePanel(false);
          estado = { noLeidas: 0, notificaciones: [] };
          renderEstado();
        }
      }

      notifBtn.addEventListener('click', (e) => {
        e.preventDefault();
        if (isPanelOpen()) {
          closePanel(false);
        } else {
          openPanel();
        }
      });

      if (supportsPopover) {
        notifPanel.addEventListener('toggle', (e) => {
          const opened = e.newState === 'open';
          notifBtn.setAttribute('aria-expanded', String(opened));
          if (opened) {
            positionPanelFallback();
          } else {
            clearPanelFallback();
          }
        });
      } else {
        document.addEventListener('click', (e) => {
          if (!notifWrap.contains(e.target) && isPanelOpen()) {
            closePanel(false);
          }
        });
      }

      notifPanel.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && isPanelOpen()) {
          e.preventDefault();
          closePanel(true);
        }
      });

      notifList.addEventListener('click', (e) => {
        const btn = e.target && typeof e.target.closest === 'function'
          ? e.target.closest('[data-notif-read]')
          : null;
        if (btn) {
          e.preventDefault();
          marcarComoLeida(btn.getAttribute('data-notif-read'));
        }
      });

      if (notifMarkAllBtn) {
        notifMarkAllBtn.addEventListener('click', (e) => {
          e.preventDefault();
          marcarTodasComoLeidas();
        });
      }

      document.addEventListener('visibilitychange', () => {
        if (!document.hidden && !notifWrap.hidden) {
          cargarNotificaciones();
        }
      });

      window.addEventListener('mz:auth-changed', () => {
        sincronizarVisibilidadPorSesion();
      });

      window.refreshClientNotifications = cargarNotificaciones;
      sincronizarVisibilidadPorSesion();
    }
  }

  return {
    POLL_INTERVAL_MS: POLL_INTERVAL_MS,
    esClienteAutenticado: esClienteAutenticado,
    formatearContadorBadge: formatearContadorBadge,
    formatearAriaNotificaciones: formatearAriaNotificaciones,
    formatearSubtituloPanel: formatearSubtituloPanel,
    claseBadgeEstado: claseBadgeEstado,
    formatearTiempoRelativo: formatearTiempoRelativo,
    renderListaNotificacionesHtml: renderListaNotificacionesHtml
  };
});
