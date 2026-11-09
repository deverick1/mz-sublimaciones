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

/* Sin sesión de admin no hay nada que mostrar: se vuelve a la home
   en lugar de disparar un montón de requests que van a fallar. */
function exigirSesionAdmin() {
  const usuario = getSesionActual();

  if (!getToken() || !usuario || usuario.rol !== 'ADMIN') {
    limpiarSesion();
    window.location.href = '/';
    return false;
  }

  return true;
}

/* Request único para todo el panel: siempre adjunta el token y da de
   baja la sesión cuando el backend responde que ya no tiene acceso. */
async function apiRequest(path, options, mensajeError) {
  const token = getToken();

  const headers = Object.assign(
    {},
    options.headers,
    token ? { Authorization: `Bearer ${token}` } : {}
  );

  const res = await fetch(
    API_BASE + path,
    Object.assign({}, options, { headers })
  );

  if (res.status === 401 || res.status === 403) {
    limpiarSesion();
    window.location.href = '/';
    throw new Error(mensajeError + ' ' + path + ' (sesión vencida)');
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

/* ============================================================
   ESTADO EN MEMORIA — se llena desde la base de datos, nunca a mano
   ============================================================ */
let clientesData = [];
let pedidosData = [];
let insumosData = [];
let pagosData = [];

async function cargarClientes() { clientesData = await apiGet('/api/clientes'); }
async function cargarPedidos() { pedidosData = await apiGet('/api/pedidos'); }
async function cargarInsumos() { insumosData = await apiGet('/api/insumos'); }
async function cargarPagos() { pagosData = await apiGet('/api/pagos'); }

async function recargarTodo() {
  await Promise.all([cargarClientes(), cargarPedidos(), cargarInsumos(), cargarPagos()]);
  if (typeof window.renderPedidos === 'function') window.renderPedidos();
  if (typeof window.renderStock === 'function') window.renderStock();
  if (typeof window.renderClientes === 'function') window.renderClientes();
  if (typeof window.renderRecentPayments === 'function') window.renderRecentPayments();
  if (typeof window.fillPagoClientes === 'function') window.fillPagoClientes();
  if (typeof window.fillPagoPedidos === 'function') {
    window.fillPagoPedidos(document.getElementById('pagoCliente')?.value);
  }
}

/* ============================================================
   DATOS DE EJEMPLO SOLO PARA REPORTES / DEMO
   NO se usan en el módulo de pedidos. Si no hay endpoint real,
   no se cargan ni se muestran en esta sección.
   ============================================================ */
const ventasDiarias = [];
const ventasSemanales = [];
const ventasMensuales = [];
const rankingProductos = [];
const finanzas = { ingresos: 0, costos: 0, ganancia: 0, margen: 0 };

/* ============================================================
   NAVEGACIÓN ENTRE VISTAS
   ============================================================ */
const titles = {
  pedidos: ['Pedidos', 'Todos los pedidos del taller, con búsqueda y filtro por estado.'],
  stock: ['Productos', 'Productos y materiales del taller, organizados por categoría.'],
  clientes: ['Clientes', 'Base de clientes registrados y su historial de compras.'],
  pagos: ['Registro de pagos', 'Registrá los pagos que realizan los clientes en el mostrador.'],
  reportes: ['Reportes y estadísticas', 'Ventas, balance de costos y ranking de productos.'],
};

function switchView(viewName) {
  const item = document.querySelector(`.nav-item[data-view="${viewName}"]`);
  if (item) item.click();
}
window.switchView = switchView;

document.querySelectorAll('.nav-item[data-view]').forEach(item => {
  item.addEventListener('click', () => {
    document.querySelectorAll('.nav-item[data-view]').forEach(i => i.classList.remove('active'));
    item.classList.add('active');
    const view = item.dataset.view;
    document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
    const target = document.getElementById('view-' + view);
    if (target) target.classList.add('active');
    const titleEl = document.getElementById('topbarTitle');
    const descEl = document.getElementById('topbarDesc');
    if (titleEl) titleEl.textContent = titles[view][0];
    if (descEl) descEl.textContent = titles[view][1];
  });
});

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
const estadoLabel = { pendiente: 'Pendiente', pendiente_pago: 'Pago pendiente', produccion: 'Producción', terminado: 'Terminado', entregado: 'Entregado', cancelado: 'Cancelado' };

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
  overlay.classList.add('open');
}

function closeLightbox() {
  document.getElementById('lightboxOverlay')?.classList.remove('open');
}

document.getElementById('lightboxClose')?.addEventListener('click', closeLightbox);
document.getElementById('lightboxOverlay')?.addEventListener('click', e => {
  if (e.target.id === 'lightboxOverlay') closeLightbox();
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
  if (!exigirSesionAdmin()) return;

  const pagoFechaEl = document.getElementById('pagoFecha');
  if (pagoFechaEl) pagoFechaEl.value = new Date().toISOString().slice(0, 10);

  wireFotoPreview('insFoto', 'insFotoPreviewWrap', 'insFotoPreview', 'insFotoRemove');
  wireFotoPreview('pagoComprobante', 'pagoComprobantePreviewWrap', 'pagoComprobantePreview', 'pagoComprobanteRemove');
  wireFotoPreview('pedFotoDiseno', 'pedFotoDisenoPreviewWrap', 'pedFotoDisenoPreview', 'pedFotoDisenoRemove');

  try {
    await Promise.all([cargarClientes(), cargarPedidos(), cargarInsumos(), cargarPagos()]);
  } catch (err) {
    console.error(err);
    alert('No se pudo conectar con el servidor. Verificá que el backend esté corriendo.');
  }

  if (typeof window.renderPedidos === 'function') window.renderPedidos();
  if (typeof window.renderStock === 'function') window.renderStock();
  if (typeof window.renderClientes === 'function') window.renderClientes();
  if (typeof window.renderRecentPayments === 'function') window.renderRecentPayments();
  if (typeof window.fillPagoClientes === 'function') window.fillPagoClientes();
  if (typeof window.renderReportChart === 'function') window.renderReportChart();
  if (typeof window.renderFinanzas === 'function') window.renderFinanzas();
  if (typeof window.renderRanking === 'function') window.renderRanking();
}

window.addEventListener('DOMContentLoaded', init);