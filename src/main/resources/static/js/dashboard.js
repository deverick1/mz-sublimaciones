/* ============================================================
   CONFIGURACIÓN DE LA API
   Si el HTML se sirve desde el mismo Spring Boot que expone /api/..., 
   dejalo vacío. Si lo servís aparte, poné acá la URL del backend,
   ej: const API_BASE = 'http://localhost:8080';
   ============================================================ */
const API_BASE = '';

/* ============================================================
   SESIÓN — el panel es un área exclusiva de ADMIN.
   El login vive en la home (js/script.js) y deja el token en
   localStorage bajo la misma clave, así que hay una sola sesión
   para toda la aplicación.
   ============================================================ */
const TOKEN_KEY = 'mzsub_token';
const USER_KEY = 'mzsub_user';

function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

const ROLES_PERMITIDOS = ['ADMIN', 'EMPLEADO'];

const PERMISOS_POR_ROL = {
  ADMIN: ['pedidos', 'stock', 'packs', 'tarifas', 'calculadora', 'clientes', 'pagos'],
  EMPLEADO: ['pedidos', 'clientes', 'pagos']
};

function getSesionActual() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY));
  } catch (e) {
    return null;
  }
}

function limpiarSesion() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

/* [SEG-01] Validar sesión para roles de taller (ADMIN, EMPLEADO).
   Si no hay sesión válida se redirige a la home. */
function exigirSesionAdmin() {
  const usuario = getSesionActual();

  if (!getToken() || !usuario || !ROLES_PERMITIDOS.includes(usuario.rol)) {
    limpiarSesion();
    window.location.href = '/';
    return false;
  }

  return true;
}

let adminToastTimer = null;
let adminToastPaused = false;
let adminToastPreviousFocus = null;

const adminSupportsPopover =
  typeof HTMLElement !== 'undefined' && Object.hasOwn(HTMLElement.prototype, 'popover');

function isAdminToastOpen(toast) {
  if (!toast) return false;
  if (adminSupportsPopover) {
    try {
      return toast.matches(':popover-open');
    } catch (e) {
      return toast.classList.contains('show');
    }
  }
  return toast.classList.contains('show');
}

function hideAdminToast(restoreFocus) {
  const toast = document.getElementById('adminGlobalToast');
  if (!toast) return;
  clearTimeout(adminToastTimer);
  adminToastTimer = null;
  const hadFocus = toast.contains(document.activeElement);

  if (adminSupportsPopover) {
    if (isAdminToastOpen(toast)) {
      try {
        toast.hidePopover();
      } catch (e) {
        toast.classList.remove('show');
      }
    }
  } else {
    toast.classList.remove('show');
  }

  if ((restoreFocus || hadFocus) && adminToastPreviousFocus && adminToastPreviousFocus.isConnected) {
    adminToastPreviousFocus.focus();
  }
}

function scheduleAdminToastDismiss(toast, ms) {
  clearTimeout(adminToastTimer);
  if (!toast || adminToastPaused) return;
  if (toast.contains(document.activeElement) || (typeof toast.matches === 'function' && toast.matches(':hover'))) {
    return;
  }
  adminToastTimer = setTimeout(() => {
    hideAdminToast(false);
  }, ms);
}

function initAdminToastListeners(toast) {
  if (!toast || toast.dataset.toastInit === '1') return;
  toast.dataset.toastInit = '1';

  toast.addEventListener('mouseenter', () => {
    adminToastPaused = true;
    clearTimeout(adminToastTimer);
  });

  toast.addEventListener('mouseleave', () => {
    adminToastPaused = false;
    if (isAdminToastOpen(toast)) {
      scheduleAdminToastDismiss(toast, 2200);
    }
  });

  toast.addEventListener('focusin', (e) => {
    adminToastPaused = true;
    clearTimeout(adminToastTimer);
    if (e.relatedTarget instanceof HTMLElement && !toast.contains(e.relatedTarget)) {
      adminToastPreviousFocus = e.relatedTarget;
    }
  });

  toast.addEventListener('focusout', () => {
    setTimeout(() => {
      if (!toast.contains(document.activeElement)) {
        adminToastPaused = false;
        if (isAdminToastOpen(toast)) {
          scheduleAdminToastDismiss(toast, 2200);
        }
      }
    }, 0);
  });

  if (adminSupportsPopover) {
    toast.addEventListener('toggle', (e) => {
      if (e.newState === 'closed') {
        clearTimeout(adminToastTimer);
        adminToastTimer = null;
        adminToastPaused = false;
      }
    });
  }

  const closeBtn = document.getElementById('adminGlobalToastClose');
  closeBtn?.addEventListener('click', () => {
    const prev = adminToastPreviousFocus;
    if (!adminSupportsPopover) {
      hideAdminToast(true);
    } else if (prev && prev.isConnected) {
      setTimeout(() => {
        if (!isAdminToastOpen(toast) && prev.isConnected) prev.focus();
      }, 0);
    }
  });
}

function mostrarAvisoAdmin(mensaje, tipo = 'info') {
  const toast = document.getElementById('adminGlobalToast');
  if (!toast || !mensaje) return;

  initAdminToastListeners(toast);

  if (document.activeElement instanceof HTMLElement && !toast.contains(document.activeElement)) {
    adminToastPreviousFocus = document.activeElement;
  }

  const cleanMsg = String(mensaje);
  const isError = tipo === 'error';
  const textEl = document.getElementById('adminGlobalToastText');
  if (textEl) textEl.textContent = cleanMsg;
  else toast.textContent = cleanMsg;

  toast.setAttribute('role', isError ? 'alert' : 'status');
  toast.setAttribute('aria-live', isError ? 'assertive' : 'polite');
  toast.classList.remove('is-error', 'is-success');
  if (isError) toast.classList.add('is-error');
  else if (tipo === 'success') toast.classList.add('is-success');

  adminToastPaused = false;
  if (adminSupportsPopover) {
    try {
      if (!isAdminToastOpen(toast)) toast.showPopover();
    } catch (e) {
      toast.classList.add('show');
    }
  } else {
    toast.classList.add('show');
  }

  if (typeof document.ariaNotify === 'function') {
    try {
      document.ariaNotify(cleanMsg);
    } catch (e) {}
  }

  scheduleAdminToastDismiss(toast, isError ? 5200 : 3400);
}
window.mostrarAvisoAdmin = mostrarAvisoAdmin;

function setupAdminDialogClosedByFallback(dialogEl) {
  if (!dialogEl || dialogEl.dataset.closedByFallback === '1') return;
  if (dialogEl.getAttribute('closedby') !== 'any') return;
  dialogEl.dataset.closedByFallback = '1';

  if (typeof HTMLDialogElement !== 'undefined' && !('closedBy' in HTMLDialogElement.prototype)) {
    const outside = (e) => {
      const r = dialogEl.getBoundingClientRect();
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
    };
    let pressedOutside = false;
    dialogEl.addEventListener('pointerdown', (e) => {
      pressedOutside = outside(e);
    });
    dialogEl.addEventListener('pointerup', (e) => {
      if (pressedOutside && outside(e) && dialogEl.open) {
        dialogEl.close();
      }
      pressedOutside = false;
    });
  }
}

function openAdminDialog(dialogEl) {
  if (!dialogEl) return;
  setupAdminDialogClosedByFallback(dialogEl);
  if (typeof dialogEl.showModal === 'function') {
    if (!dialogEl.open) dialogEl.showModal();
  } else {
    dialogEl.setAttribute('open', '');
  }
}

function closeAdminDialog(dialogEl, returnValue) {
  if (!dialogEl) return;
  if (typeof dialogEl.close === 'function') {
    if (dialogEl.open) {
      if (returnValue !== undefined) dialogEl.close(returnValue);
      else dialogEl.close();
    }
  } else {
    dialogEl.removeAttribute('open');
  }
}

function confirmarAccionAdmin(opciones) {
  const opts = typeof opciones === 'string' ? { mensaje: opciones } : (opciones || {});
  const dialog = document.getElementById('adminConfirmDialog');
  if (!dialog || typeof dialog.showModal !== 'function') {
    return Promise.resolve(false);
  }

  const titleEl = document.getElementById('adminConfirmTitle');
  const msgEl = document.getElementById('adminConfirmMessage');
  const cancelBtn = document.getElementById('adminConfirmCancelBtn');
  const okBtn = document.getElementById('adminConfirmOkBtn');
  const closeBtn = document.getElementById('adminConfirmClose');

  if (titleEl) titleEl.textContent = opts.titulo || 'Confirmar acción';
  if (msgEl) msgEl.textContent = opts.mensaje || '¿Confirmás esta operación?';
  if (cancelBtn) cancelBtn.textContent = opts.textoCancelar || 'Cancelar';
  if (okBtn) {
    okBtn.textContent = opts.textoConfirmar || 'Confirmar';
    okBtn.classList.toggle('danger', opts.peligro !== false);
    okBtn.classList.toggle('primary', opts.peligro === false);
  }

  return new Promise((resolve) => {
    const onCloseBtnClick = () => {
      if (dialog.open) dialog.close('cancel');
    };
    const onDialogClose = () => {
      closeBtn?.removeEventListener('click', onCloseBtnClick);
      const confirmed = dialog.returnValue === 'confirm';
      dialog.returnValue = '';
      resolve(confirmed);
    };

    closeBtn?.addEventListener('click', onCloseBtnClick);
    dialog.addEventListener('close', onDialogClose, { once: true });
    dialog.returnValue = '';
    if (!dialog.open) dialog.showModal();
    cancelBtn?.focus();
  });
}

const activeAdminDrawers = [];

function syncAdminDrawerInert() {
  const appShell = document.querySelector('.app');
  const hasDrawers = activeAdminDrawers.length > 0;
  if (appShell) appShell.inert = hasDrawers;
  activeAdminDrawers.forEach((entry, idx) => {
    if (entry.drawer) {
      entry.drawer.inert = idx < activeAdminDrawers.length - 1;
    }
  });
}

function openAdminDrawer(drawerEl, overlayEl, onCloseCallback) {
  if (!drawerEl) return;
  const existingIdx = activeAdminDrawers.findIndex((entry) => entry.drawer === drawerEl);
  const alreadyOpen = existingIdx >= 0;

  if (alreadyOpen) {
    const [existing] = activeAdminDrawers.splice(existingIdx, 1);
    existing.overlay = overlayEl || existing.overlay;
    existing.onClose = typeof onCloseCallback === 'function' ? onCloseCallback : existing.onClose;
    activeAdminDrawers.push(existing);
  } else {
    activeAdminDrawers.push({
      drawer: drawerEl,
      overlay: overlayEl,
      invoker: document.activeElement instanceof HTMLElement ? document.activeElement : null,
      onClose: typeof onCloseCallback === 'function' ? onCloseCallback : null
    });
  }

  drawerEl.classList.add('open');
  overlayEl?.classList.add('open');
  syncAdminDrawerInert();

  if (!alreadyOpen) {
    const focusTarget = drawerEl.querySelector('.drawer-close, button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
    focusTarget?.focus();
  }
}

function closeAdminDrawer(drawerEl, overlayEl) {
  if (!drawerEl) return;
  const idx = activeAdminDrawers.findIndex((entry) => entry.drawer === drawerEl);
  let removed = null;
  if (idx >= 0) {
    removed = activeAdminDrawers.splice(idx, 1)[0];
  }

  if (removed && typeof removed.onClose === 'function') {
    removed.onClose();
  }

  drawerEl.inert = false;
  drawerEl.classList.remove('open');
  (overlayEl || removed?.overlay)?.classList.remove('open');
  syncAdminDrawerInert();

  if (removed && removed.invoker && removed.invoker.isConnected && activeAdminDrawers.length === 0) {
    removed.invoker.focus();
  } else if (activeAdminDrawers.length > 0) {
    const top = activeAdminDrawers[activeAdminDrawers.length - 1];
    top.drawer?.querySelector('.drawer-close')?.focus();
  }
}

document.addEventListener('keydown', (e) => {
  if (e.key !== 'Escape') return;
  if (document.querySelector('dialog[open]')) return;
  if (activeAdminDrawers.length === 0) return;
  e.preventDefault();
  const top = activeAdminDrawers[activeAdminDrawers.length - 1];
  closeAdminDrawer(top.drawer, top.overlay);
});

window.setupAdminDialogClosedByFallback = setupAdminDialogClosedByFallback;
window.openAdminDialog = openAdminDialog;
window.closeAdminDialog = closeAdminDialog;
window.confirmarAccionAdmin = confirmarAccionAdmin;
window.openAdminDrawer = openAdminDrawer;
window.closeAdminDrawer = closeAdminDrawer;

function mostrarError403(mensaje) {
  const banner = document.getElementById('accessDeniedBanner');
  const text = document.getElementById('accessDeniedText');
  if (banner && text) {
    text.textContent = mensaje || '403 Acceso Denegado: No tenés permisos para realizar esta operación.';
    banner.hidden = false;
  } else {
    mostrarAvisoAdmin(mensaje || '403 Acceso Denegado: No tenés permisos para realizar esta operación.', 'error');
  }
}
window.mostrarError403 = mostrarError403;

/* Request único para todo el panel: siempre adjunta el token y maneja 401/403 */
async function apiRequest(path, options, mensajeError) {
  const token = getToken();

  const headers = Object.assign(
    {},
    options.headers,
    token ? { Authorization: `Bearer ${token}` } : {}
  );

  const res = await fetch(
    API_BASE + path,
    Object.assign({ credentials: 'same-origin' }, options, { headers })
  );

  if (res.status === 401) {
    limpiarSesion();
    window.location.href = '/';
    throw new Error('Sesión vencida. Por favor, iniciá sesión nuevamente.');
  }

  if (res.status === 403) {
    mostrarError403('403 Acceso Denegado: No tenés permisos para realizar esta operación.');
    throw new Error('403 Acceso Denegado: No tenés permisos para ' + path);
  }

  if (!res.ok) {
    const contentType = res.headers.get('content-type') || '';
    const responseBody = contentType.includes('json') ? await res.json() : await res.text();
    const detalle = typeof responseBody === 'object'
      ? responseBody.message || responseBody.error
      : responseBody;
    throw new Error(detalle || (mensajeError + ' ' + path));
  }

  return res;
}

async function apiGet(path) {
  const res = await apiRequest(path, {}, 'Error al obtener');
  return res.json();
}

async function apiPost(path, body) {
  const res = await apiRequest(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  }, 'Error al guardar en');
  return res.json();
}

async function apiPut(path, body) {
  const res = await apiRequest(path, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  }, 'Error al actualizar');
  return res.json();
}

async function apiDelete(path) {
  const res = await apiRequest(path, { method: 'DELETE' }, 'Error al eliminar');
  return res.text().catch(() => '');
}
window.apiDelete = apiDelete;

async function apiPostFormData(path, formData) {
  const res = await apiRequest(path, {
    method: 'POST',
    body: formData
  }, 'Error al subir archivo en');
  return res.json();
}
window.apiPostFormData = apiPostFormData;

/* ============================================================
   ESTADO EN MEMORIA — se llena desde la base de datos, nunca a mano
   ============================================================ */
let clientesData = [];
let pedidosData = [];
let insumosData = [];
let packsPdfData = [];
let pagosData = [];
let tarifasData = [];

async function cargarClientes() { clientesData = await apiGet('/api/clientes'); }
async function cargarPedidos() { pedidosData = await apiGet('/api/pedidos'); }
async function cargarInsumos() { insumosData = await apiGet('/api/insumos'); }
async function cargarPacksPdf() {
  packsPdfData = await apiGet('/api/admin/packs-digitales');
  window.packsPdfData = packsPdfData;
}
window.cargarPacksPdf = cargarPacksPdf;
async function cargarPagos() { pagosData = await apiGet('/api/pagos'); }
async function cargarTarifas() {
  const [lista, bajadaCfg] = await Promise.all([
    apiGet('/api/admin/tarifas'),
    apiGet('/api/admin/tarifas/bajada-plancha').catch(() => null)
  ]);
  tarifasData = lista;
  window.tarifasData = tarifasData;
  if (bajadaCfg && bajadaCfg.precioBajadaPlancha != null) {
    window.precioBajadaPlanchaGlobal = Number(bajadaCfg.precioBajadaPlancha);
  }
}
window.cargarTarifas = cargarTarifas;

async function recargarTodo() {
  const usuario = getSesionActual();
  const rol = usuario?.rol || 'EMPLEADO';
  const tareas = [cargarPedidos()];

  if (rol === 'ADMIN' || rol === 'EMPLEADO') {
    tareas.push(cargarClientes());
    tareas.push(cargarPagos());
  }
  if (rol === 'ADMIN') {
    tareas.push(cargarInsumos());
    tareas.push(cargarPacksPdf());
    tareas.push(cargarTarifas());
    if (typeof window.cargarConfiguracionPago === 'function') {
      tareas.push(window.cargarConfiguracionPago());
    }
    if (typeof window.cargarCalculadoraAdmin === 'function') {
      tareas.push(window.cargarCalculadoraAdmin());
    }
  }

  await Promise.all(tareas);

  if (typeof window.renderPedidos === 'function') window.renderPedidos();
  if (rol === 'ADMIN' && typeof window.renderStock === 'function') window.renderStock();
  if (rol === 'ADMIN' && typeof window.renderPacksPdf === 'function') window.renderPacksPdf();
  if (rol === 'ADMIN' && typeof window.renderTarifas === 'function') window.renderTarifas();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.renderClientes === 'function') window.renderClientes();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.renderRecentPayments === 'function') window.renderRecentPayments();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.fillPagoClientes === 'function') window.fillPagoClientes();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.fillPagoPedidos === 'function') {
    window.fillPagoPedidos(document.getElementById('pagoCliente')?.value);
  }
  window.pagosData = pagosData;
  window.pedidosData = pedidosData;
  actualizarAlertasStock();
}

/* ============================================================
   NAVEGACIÓN ENTRE VISTAS Y CONTROL DE ACCESO [SEG-01]
   ============================================================ */
const titles = {
  pedidos: ['Pedidos', 'Todos los pedidos del taller, con búsqueda y filtro por estado.'],
  stock: ['Productos', 'Productos y materiales del taller, organizados por categoría.'],
  packs: ['Packs PDFs', 'Packs descargables (PDF, ZIP, RAR, 7Z) exclusivos para el catálogo de Diseños listos.'],
  tarifas: ['Tarifas de estampa', 'Editá los precios por dimensión para Sublimación y DTF.'],
  calculadora: ['Calculadora de costos', 'Armá presupuestos rápidos solo-diseño para DTF y Sublimación con costo, ganancia y resumen para WhatsApp.'],
  clientes: ['Clientes', 'Base de clientes registrados y su historial de compras.'],
  pagos: ['Registro de pagos', 'Registrá los pagos que realizan los clientes en el mostrador.']
};

function puedeAccederA(viewName) {
  const usuario = getSesionActual();
  if (!usuario) return false;
  const permitidas = PERMISOS_POR_ROL[usuario.rol] || ['pedidos'];
  return permitidas.includes(viewName);
}

function switchView(viewName) {
  if (!puedeAccederA(viewName)) {
    const usuario = getSesionActual();
    mostrarError403(`403 Acceso Denegado: El rol ${usuario?.rol || 'actual'} no tiene permisos para acceder a la sección de ${titles[viewName]?.[0] || viewName}.`);
    return false;
  }
  const item = document.querySelector(`.nav-item[data-view="${viewName}"]`);
  if (item) item.click();
  return true;
}
window.switchView = switchView;

document.querySelectorAll('.nav-item[data-view]').forEach(item => {
  item.addEventListener('click', (e) => {
    const view = item.dataset.view;
    if (!puedeAccederA(view)) {
      e.preventDefault();
      e.stopPropagation();
      const usuario = getSesionActual();
      mostrarError403(`403 Acceso Denegado: El rol ${usuario?.rol || 'actual'} no tiene permisos para acceder a la sección de ${titles[view]?.[0] || view}.`);
      return;
    }
    document.querySelectorAll('.nav-item[data-view]').forEach(i => i.classList.remove('active'));
    item.classList.add('active');
    document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
    const target = document.getElementById('view-' + view);
    if (target) target.classList.add('active');
    const titleEl = document.getElementById('topbarTitle');
    const descEl = document.getElementById('topbarDesc');
    if (titleEl) titleEl.textContent = titles[view][0];
    if (descEl) descEl.textContent = titles[view][1];
    cerrarSidebarMovil();
    if (view === 'tarifas' && typeof window.renderTarifas === 'function') {
      window.renderTarifas();
    }
    if (view === 'packs' && typeof window.renderPacksPdf === 'function') {
      window.renderPacksPdf();
    }
    if (view === 'calculadora' && typeof window.renderCalculadoraAdmin === 'function') {
      window.renderCalculadoraAdmin();
    }
  });
});

function setSidebarMovilAbierta(abierta) {
  const sidebar = document.getElementById('adminSidebar');
  const toggleBtn = document.getElementById('adminSidebarToggle');
  const backdrop = document.getElementById('sidebarBackdrop');
  if (!sidebar) return;

  sidebar.classList.toggle('open', Boolean(abierta));
  if (toggleBtn) {
    toggleBtn.setAttribute('aria-expanded', abierta ? 'true' : 'false');
  }
  if (backdrop) {
    backdrop.hidden = !abierta;
  }
  if (abierta) {
    document.getElementById('adminSidebarClose')?.focus();
  }
}

function cerrarSidebarMovil() {
  const sidebar = document.getElementById('adminSidebar');
  if (sidebar && sidebar.classList.contains('open')) {
    setSidebarMovilAbierta(false);
  }
}

function inicializarDrawerAdmin() {
  const toggleBtn = document.getElementById('adminSidebarToggle');
  const closeBtn = document.getElementById('adminSidebarClose');
  const backdrop = document.getElementById('sidebarBackdrop');

  toggleBtn?.addEventListener('click', () => {
    const sidebar = document.getElementById('adminSidebar');
    const abierta = Boolean(sidebar && !sidebar.classList.contains('open'));
    setSidebarMovilAbierta(abierta);
  });

  closeBtn?.addEventListener('click', () => {
    setSidebarMovilAbierta(false);
    toggleBtn?.focus();
  });

  backdrop?.addEventListener('click', () => {
    setSidebarMovilAbierta(false);
    toggleBtn?.focus();
  });

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      const sidebar = document.getElementById('adminSidebar');
      if (sidebar && sidebar.classList.contains('open')) {
        setSidebarMovilAbierta(false);
        toggleBtn?.focus();
      }
    }
  });
}

/* [SEG-01] Adaptar elementos de la interfaz según el rol del usuario */
function aplicarPermisosUI() {
  const usuario = getSesionActual();
  if (!usuario) return;

  const rol = usuario.rol || 'EMPLEADO';
  const vistasPermitidas = PERMISOS_POR_ROL[rol] || ['pedidos'];

  const topbarUserRole = document.getElementById('topbarUserRole');
  if (topbarUserRole) {
    topbarUserRole.innerHTML = `
      <span class="user-badge-role role-${rol.toLowerCase()}">${rol}</span>
      <span class="user-email">${escapeHtml(usuario.email || usuario.nombre || '')}</span>
      <button type="button" class="btn-logout" id="btnLogoutAdmin" title="Cerrar sesión">Salir</button>
    `;
    document.getElementById('btnLogoutAdmin')?.addEventListener('click', async () => {
      try {
        await fetch(API_BASE + '/api/auth/logout', { method: 'POST', credentials: 'same-origin' });
      } catch (e) {
        /* continuar limpieza local */
      }
      limpiarSesion();
      window.location.href = '/';
    });
  }

  document.querySelectorAll('.nav-item[data-view]').forEach(item => {
    const view = item.dataset.view;
    item.style.display = vistasPermitidas.includes(view) ? '' : 'none';
  });

  const navLabelCostos = document.querySelector('.nav-label[data-nav-group="costos"]');
  if (navLabelCostos) {
    const tieneCostos = vistasPermitidas.includes('tarifas') || vistasPermitidas.includes('calculadora');
    navLabelCostos.style.display = tieneCostos ? '' : 'none';
  }

  const navLabelCaja = document.querySelector('.nav-label[data-nav-group="caja"]');
  if (navLabelCaja) {
    const tieneCaja = vistasPermitidas.includes('pagos');
    navLabelCaja.style.display = tieneCaja ? '' : 'none';
  }
}

/* [STK-02] Alerta de stock mínimo con condición menor o igual (<=) */
function actualizarAlertasStock() {
  const stockBadge = document.getElementById('navBadgeStock');
  const alertBanner = document.getElementById('stockAlertBanner');
  const alertText = document.getElementById('stockAlertText');

  if (!insumosData || insumosData.length === 0) {
    if (stockBadge) stockBadge.hidden = true;
    if (alertBanner) alertBanner.hidden = true;
    return;
  }

  const lowStockItems = insumosData.filter(i => (i.cantidad ?? i.stock ?? 0) <= (i.minimo ?? 0));
  const count = lowStockItems.length;

  if (stockBadge) {
    if (count > 0) {
      stockBadge.textContent = count;
      stockBadge.hidden = false;
    } else {
      stockBadge.hidden = true;
    }
  }

  const usuario = getSesionActual();
  const puedeVerStock = usuario && (usuario.rol === 'ADMIN');

  if (alertBanner) {
    if (count > 0 && puedeVerStock) {
      if (alertText) {
        alertText.textContent = `Atención: Hay ${count} producto${count > 1 ? 's' : ''} con stock igual o menor al mínimo configurado.`;
      }
      alertBanner.hidden = false;
    } else {
      alertBanner.hidden = true;
    }
  }
}
window.actualizarAlertasStock = actualizarAlertasStock;

/* ============================================================
   HELPERS
   ============================================================ */
function fmtMoney(n) { return '$' + Number(n || 0).toLocaleString('es-AR'); }
function escapeHtml(value) {
  return String(value ?? '').replace(/[&<>"']/g, character => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  })[character]);
}
function obtenerFechaLocalIso(fecha) {
  const d = fecha instanceof Date ? fecha : new Date();
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}
window.obtenerFechaLocalIso = obtenerFechaLocalIso;

function fmtFecha(iso) {
  if (!iso) return '—';
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}
function clienteById(id) { return clientesData.find(c => c.id === Number(id)); }
function nombreCompleto(c) {
  if (!c) return 'Cliente eliminado';
  return [c.nombre, c.apellido].filter(Boolean).join(' ') || '—';
}
function initials(name) {
  return (name || '—').split(' ').filter(Boolean).slice(0, 2).map(w => w[0]).join('').toUpperCase();
}
const estadoLabel = {
  pendiente: 'Pendiente',
  pendiente_pago: 'Pendiente',
  pendiente_sena: 'Pendiente',
  senado: 'Señado 50%',
  confirmado: 'Confirmado',
  produccion: 'Producción',
  en_produccion: 'Producción',
  terminado: 'Terminado',
  entregado: 'Entregado',
  pagado_disponible: 'Pagado / Disponible',
  cancelado: 'Cancelado'
};

function detailRow(label, value, extraClass = '') {
  const cls = extraClass ? `detail-row ${extraClass}` : 'detail-row';
  return `<div class="${cls}"><span class="dl">${label}</span><div class="dv">${value}</div></div>`;
}
function productoLabel(pedido) {
  if (Array.isArray(pedido.items) && pedido.items.length > 0) {
    return pedido.items
      .map(item => `${item.nombreProducto} ×${item.cantidad}`)
      .join(', ');
  }

  const partes = [];
  if (pedido.producto && pedido.producto.nombre) partes.push(pedido.producto.nombre);
  if (pedido.detalle) partes.push(pedido.detalle);
  return partes.length ? partes.join(' — ') : '—';
}

function categoriaProducto(item) {
  if (item && item.categoria && item.categoria.trim()) {
    return item.categoria.trim();
  }

  const nombre = (item && item.nombre ? item.nombre : '').toLowerCase();
  if (/(sublim|taza|vinilo|tinta|transfer|impres|mágica|personaliz)/.test(nombre)) {
    return 'Sublimación';
  }
  return 'Papelería';
}

/* ============================================================
   FOTOS — conversión a base64 y visor ampliado (lightbox)
   ============================================================ */
function fileToBase64(file) {
  return new Promise((resolve, reject) => {
    if (!file) { resolve(null); return; }
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}

function openLightbox(src) {
  if (!src) return;
  const overlay = document.getElementById('lightboxOverlay');
  const img = document.getElementById('lightboxImg');
  if (!overlay || !img) return;
  img.src = src;
  openAdminDialog(overlay);
}

function closeLightbox() {
  const overlay = document.getElementById('lightboxOverlay');
  if (!overlay) return;
  closeAdminDialog(overlay);
}

const lightboxOverlayEl = document.getElementById('lightboxOverlay');
document.getElementById('lightboxClose')?.addEventListener('click', closeLightbox);
lightboxOverlayEl?.addEventListener('close', () => {
  lightboxOverlayEl.returnValue = '';
  document.getElementById('lightboxImg')?.removeAttribute('src');
});

window.fileToBase64 = fileToBase64;
window.openLightbox = openLightbox;
window.closeLightbox = closeLightbox;

/* Conecta un <input type="file"> a una vista previa + botón de quitar genérico */
function wireFotoPreview(inputId, wrapId, imgId, removeBtnId) {
  const input = document.getElementById(inputId);
  const wrap = document.getElementById(wrapId);
  const img = document.getElementById(imgId);
  const removeBtn = document.getElementById(removeBtnId);
  if (!input || !wrap || !img) return;

  input.addEventListener('change', async () => {
    const file = input.files && input.files[0];
    if (!file) { wrap.style.display = 'none'; return; }
    const base64 = await fileToBase64(file);
    img.src = base64;
    wrap.style.display = 'inline-block';
  });

  removeBtn?.addEventListener('click', () => {
    input.value = '';
    img.src = '';
    wrap.style.display = 'none';
  });
}
window.wireFotoPreview = wireFotoPreview;

/* ============================================================
   INICIALIZACIÓN SEGURA
   ============================================================ */
async function init() {
  inicializarDrawerAdmin();
  if (!exigirSesionAdmin()) return;

  aplicarPermisosUI();

  const pagoFechaEl = document.getElementById('pagoFecha');
  if (pagoFechaEl) pagoFechaEl.value = obtenerFechaLocalIso();

  wireFotoPreview('insFoto', 'insFotoPreviewWrap', 'insFotoPreview', 'insFotoRemove');
  wireFotoPreview('packFoto', 'packFotoPreviewWrap', 'packFotoPreview', 'packFotoRemove');
  wireFotoPreview('pagoComprobante', 'pagoComprobantePreviewWrap', 'pagoComprobantePreview', 'pagoComprobanteRemove');

  document.getElementById('stockAlertBtn')?.addEventListener('click', () => {
    switchView('stock');
  });

  document.getElementById('accessDeniedClose')?.addEventListener('click', () => {
    const banner = document.getElementById('accessDeniedBanner');
    if (banner) banner.hidden = true;
  });

  const usuario = getSesionActual();
  const rol = usuario?.rol || 'EMPLEADO';

  try {
    const tareas = [cargarPedidos()];
    if (rol === 'ADMIN' || rol === 'EMPLEADO') {
      tareas.push(cargarClientes());
      tareas.push(cargarPagos());
    }
    if (rol === 'ADMIN') {
      tareas.push(cargarInsumos());
      tareas.push(cargarPacksPdf());
      tareas.push(cargarTarifas());
      if (typeof window.cargarConfiguracionPago === 'function') {
        tareas.push(window.cargarConfiguracionPago());
      }
      if (typeof window.cargarCalculadoraAdmin === 'function') {
        tareas.push(window.cargarCalculadoraAdmin());
      }
    }
    await Promise.all(tareas);
  } catch (err) {
    console.error(err);
    mostrarAvisoAdmin('No se pudo conectar con el servidor. Verificá que el backend esté corriendo.', 'error');
  }

  if (typeof window.renderPedidos === 'function') window.renderPedidos();
  if (rol === 'ADMIN' && typeof window.renderStock === 'function') window.renderStock();
  if (rol === 'ADMIN' && typeof window.renderPacksPdf === 'function') window.renderPacksPdf();
  if (rol === 'ADMIN' && typeof window.renderTarifas === 'function') window.renderTarifas();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.renderClientes === 'function') window.renderClientes();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.renderRecentPayments === 'function') window.renderRecentPayments();
  if ((rol === 'ADMIN' || rol === 'EMPLEADO') && typeof window.fillPagoClientes === 'function') window.fillPagoClientes();

  actualizarAlertasStock();
}

window.addEventListener('DOMContentLoaded', init);