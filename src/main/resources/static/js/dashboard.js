/* ============================================================
   CONFIGURACIÓN DE LA API
   Si el HTML se sirve desde el mismo Spring Boot que expone /api/...,
   dejalo vacío. Si lo servís aparte, poné acá la URL del backend,
   ej: const API_BASE = 'http://localhost:8080';
   ============================================================ */
const API_BASE = '';

async function apiGet(path){
  const res = await fetch(API_BASE + path);
  if(!res.ok) throw new Error('Error al obtener ' + path);
  return res.json();
}
async function apiPost(path, body){
  const res = await fetch(API_BASE + path, {
    method:'POST', headers:{'Content-Type':'application/json'}, body: JSON.stringify(body)
  });
  if(!res.ok) throw new Error('Error al guardar en ' + path);
  return res.json();
}
async function apiPut(path, body){
  const res = await fetch(API_BASE + path, {
    method:'PUT', headers:{'Content-Type':'application/json'}, body: JSON.stringify(body)
  });
  if(!res.ok) throw new Error('Error al actualizar ' + path);
  return res.json();
}
async function apiDelete(path){
  const res = await fetch(API_BASE + path, { method:'DELETE' });
  if(!res.ok) throw new Error('Error al eliminar ' + path);
  return res.text().catch(() => '');
}

/* ============================================================
   ESTADO EN MEMORIA — se llena desde la base de datos, nunca a mano
   ============================================================ */
let clientesData = [];
let pedidosData = [];
let insumosData = [];
let pagosData = [];

async function cargarClientes(){ clientesData = await apiGet('/api/clientes'); }
async function cargarPedidos(){ pedidosData = await apiGet('/api/pedidos'); }
async function cargarInsumos(){ insumosData = await apiGet('/api/insumos'); }
async function cargarPagos(){ pagosData = await apiGet('/api/pagos'); }

async function recargarTodo(){
  await Promise.all([cargarClientes(), cargarPedidos(), cargarInsumos(), cargarPagos()]);
  renderPedidos();
  renderStock();
  renderClientes();
  renderRecentPayments();
  fillPagoClientes();
  fillPagoPedidos(document.getElementById('pagoCliente').value);
}

/* ============================================================
   DATOS DE EJEMPLO SOLO PARA LA VISTA DE REPORTES
   (todavía no hay endpoints de ventas históricas / costos reales)
   ============================================================ */
const ventasDiarias = [
  {l:'1',v:28},{l:'2',v:31},{l:'3',v:22},{l:'4',v:35},{l:'5',v:44},{l:'6',v:61},{l:'7',v:38},
  {l:'8',v:26},{l:'9',v:33},{l:'10',v:41},{l:'11',v:29},{l:'12',v:47},{l:'13',v:52},{l:'14',v:36}
];
const ventasSemanales = [
  {l:'Sem 1',v:298},{l:'Sem 2',v:310},{l:'Sem 3',v:345},{l:'Sem 4',v:362},
  {l:'Sem 5',v:401},{l:'Sem 6',v:388},{l:'Sem 7',v:420},{l:'Sem 8',v:487}
];
const ventasMensuales = [
  {l:'Ene',v:290},{l:'Feb',v:305},{l:'Mar',v:275},{l:'Abr',v:320},{l:'May',v:340},{l:'Jun',v:360},
  {l:'Jul',v:355},{l:'Ago',v:434},{l:'Sep',v:487},{l:'Oct',v:0},{l:'Nov',v:0},{l:'Dic',v:0}
];
const rankingProductos = [
  {producto:'Tazas blancas personalizadas', cantidad:186},
  {producto:'Tazas mágicas', cantidad:142},
  {producto:'Sets institucionales / logo', cantidad:98},
  {producto:'Tazas térmicas', cantidad:74},
  {producto:'Souvenirs / mini tazas', cantidad:61},
];
const finanzas = {ingresos:487300, costos:214000};
finanzas.ganancia = finanzas.ingresos - finanzas.costos;
finanzas.margen = Math.round((finanzas.ganancia / finanzas.ingresos) * 100);

/* ============================================================
   NAVEGACIÓN ENTRE VISTAS
   ============================================================ */
const titles = {
  pedidos:['Pedidos','Todos los pedidos del taller, con búsqueda y filtro por estado.'],
  stock:['Control de stock','Insumos y materiales disponibles en el taller.'],
  clientes:['Clientes','Base de clientes registrados y su historial de compras.'],
  pagos:['Registro de pagos','Registrá los pagos que realizan los clientes en el mostrador.'],
  reportes:['Reportes y estadísticas','Ventas, balance de costos y ranking de productos.'],
};

document.querySelectorAll('.nav-item[data-view]').forEach(item => {
  item.addEventListener('click', () => {
    document.querySelectorAll('.nav-item[data-view]').forEach(i => i.classList.remove('active'));
    item.classList.add('active');
    const view = item.dataset.view;
    document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
    document.getElementById('view-' + view).classList.add('active');
    document.getElementById('topbarTitle').textContent = titles[view][0];
    document.getElementById('topbarDesc').textContent = titles[view][1];
  });
});

/* ============================================================
   HELPERS
   ============================================================ */
function fmtMoney(n){ return '$' + Number(n || 0).toLocaleString('es-AR'); }
function fmtFecha(iso){
  if(!iso) return '—';
  const [y,m,d] = iso.split('-');
  return `${d}/${m}/${y}`;
}
function clienteById(id){ return clientesData.find(c => c.id === Number(id)); }
function nombreCompleto(c){
  if(!c) return 'Cliente eliminado';
  return [c.nombre, c.apellido].filter(Boolean).join(' ') || '—';
}
function initials(name){
  return (name || '—').split(' ').filter(Boolean).slice(0,2).map(w => w[0]).join('').toUpperCase();
}
const estadoLabel = {pendiente:'Pendiente', produccion:'Producción', terminado:'Terminado', entregado:'Entregado'};

function detailRow(label, value){
  return `<div class="detail-row"><span class="dl">${label}</span><span class="dv">${value}</span></div>`;
}
function productoLabel(pedido){
  const partes = [];
  if(pedido.producto && pedido.producto.nombre) partes.push(pedido.producto.nombre);
  if(pedido.detalle) partes.push(pedido.detalle);
  return partes.length ? partes.join(' — ') : '—';
}

/* ============================================================
   VISTA PEDIDOS
   ============================================================ */
let pedidosFiltroEstado = 'todos';
let pedidosBusqueda = '';

function renderPedidos(){
  const tbody = document.getElementById('pedidosTbody');
  const q = pedidosBusqueda.trim().toLowerCase();
  const filtrados = pedidosData.filter(p => {
    const nombreCliente = nombreCompleto(p.cliente).toLowerCase();
    const matchEstado = pedidosFiltroEstado === 'todos' || p.estado === pedidosFiltroEstado;
    const matchQ = !q || String(p.id).includes(q) || productoLabel(p).toLowerCase().includes(q) || nombreCliente.includes(q);
    return matchEstado && matchQ;
  });

  tbody.innerHTML = '';
  if(filtrados.length === 0){
    tbody.innerHTML = '<tr class="empty-row"><td colspan="7">No se encontraron pedidos con ese criterio.</td></tr>';
  } else {
    filtrados.forEach(p => {
      const tr = document.createElement('tr');
      tr.className = 'clickable';
      tr.innerHTML = `
        <td class="id-cell">#${p.id}</td>
        <td>${nombreCompleto(p.cliente)}</td>
        <td>${productoLabel(p)}</td>
        <td class="mono">${p.cantidad}</td>
        <td>${fmtFecha(p.fechaEntrega)}</td>
        <td class="mono">${fmtMoney(p.monto)}</td>
        <td><span class="status ${p.estado}">${estadoLabel[p.estado] || p.estado}</span></td>
      `;
      tr.addEventListener('click', () => openPedidoDrawer(p.id));
      tbody.appendChild(tr);
    });
  }

  document.getElementById('kpiPendiente').textContent = pedidosData.filter(p=>p.estado==='pendiente').length;
  document.getElementById('kpiProduccion').textContent = pedidosData.filter(p=>p.estado==='produccion').length;
  document.getElementById('kpiTerminado').textContent = pedidosData.filter(p=>p.estado==='terminado').length;
  document.getElementById('kpiEntregado').textContent = pedidosData.filter(p=>p.estado==='entregado').length;
  document.getElementById('navBadgePedidos').textContent = pedidosData.filter(p=>p.estado!=='entregado').length;
}

document.getElementById('pedidosSearch').addEventListener('input', e => {
  pedidosBusqueda = e.target.value; renderPedidos();
});
document.getElementById('pedidosFilters').addEventListener('click', e => {
  const pill = e.target.closest('.pill');
  if(!pill) return;
  document.querySelectorAll('#pedidosFilters .pill').forEach(p => p.classList.remove('active'));
  pill.classList.add('active');
  pedidosFiltroEstado = pill.dataset.estado;
  renderPedidos();
});

/* ============================================================
   DRAWER: DETALLE DE PEDIDO
   ============================================================ */
const pedidoDrawer = document.getElementById('pedidoDrawer');
const pedidoDrawerOverlay = document.getElementById('pedidoDrawerOverlay');
let pedidoDrawerActualId = null;

function openPedidoDrawer(pedidoId){
  const p = pedidosData.find(x => x.id === Number(pedidoId));
  if(!p) return;
  pedidoDrawerActualId = p.id;
  const precioUnitario = p.cantidad > 0 ? Math.round(p.monto / p.cantidad) : p.monto;

  document.getElementById('pedidoDrawerTitulo').textContent = `Pedido #${p.id}`;
  document.getElementById('pedidoDrawerCliente').textContent = nombreCompleto(p.cliente);
  document.getElementById('pedidoDrawerMonto').textContent = fmtMoney(p.monto);
  const estadoBadge = document.getElementById('pedidoDrawerEstado');
  estadoBadge.className = `status ${p.estado}`;
  estadoBadge.textContent = estadoLabel[p.estado] || p.estado;

  const detalle = document.getElementById('pedidoDrawerDetalle');
  detalle.innerHTML =
    detailRow('Producto / detalle', productoLabel(p)) +
    detailRow('Cantidad', `${p.cantidad} unid.`) +
    detailRow('Precio unitario', fmtMoney(precioUnitario)) +
    detailRow('Precio total', fmtMoney(p.monto)) +
    detailRow('Fecha de entrega', fmtFecha(p.fechaEntrega)) +
    detailRow('Cliente', nombreCompleto(p.cliente)) +
    detailRow('Teléfono', p.cliente ? (p.cliente.telefono || '—') : '—') +
    detailRow('Estado del pedido', estadoLabel[p.estado] || p.estado) +
    detailRow('Pago', p.pagado ? '<span class="pay-flag si">Pagado</span>' : '<span class="pay-flag no">Pendiente de pago</span>');

  pedidoDrawer.classList.add('open');
  pedidoDrawerOverlay.classList.add('open');
}
function closePedidoDrawer(){
  pedidoDrawer.classList.remove('open');
  pedidoDrawerOverlay.classList.remove('open');
}
document.getElementById('pedidoDrawerClose').addEventListener('click', closePedidoDrawer);
pedidoDrawerOverlay.addEventListener('click', closePedidoDrawer);

document.getElementById('pedidoDrawerEliminar').addEventListener('click', async () => {
  if(!pedidoDrawerActualId) return;
  const ok = window.confirm(`¿Eliminar el pedido #${pedidoDrawerActualId}? Esta acción no se puede deshacer.`);
  if(!ok) return;
  try{
    await apiDelete(`/api/pedidos/${pedidoDrawerActualId}`);
    closePedidoDrawer();
    await recargarTodo();
  }catch(err){
    alert('No se pudo eliminar el pedido. Revisá la conexión con el servidor.');
  }
});

document.getElementById('vaciarPedidosBtn').addEventListener('click', async () => {
  if(pedidosData.length === 0) return;
  const ok = window.confirm('¿Vaciar todos los pedidos? Esta acción no se puede deshacer.');
  if(!ok) return;
  try{
    await apiDelete('/api/pedidos');
    await recargarTodo();
  }catch(err){
    alert('No se pudieron vaciar los pedidos.');
  }
});

/* ============================================================
   VISTA STOCK
   ============================================================ */
function renderStock(){
  const grid = document.getElementById('stockGrid');
  const q = (document.getElementById('stockSearch').value || '').trim().toLowerCase();
  const filtrados = insumosData.filter(i => !q || i.nombre.toLowerCase().includes(q));
  grid.innerHTML = '';
  filtrados.forEach(i => {
    const low = i.cantidad < i.minimo;
    const pct = i.minimo > 0 ? Math.min(100, Math.round((i.cantidad / i.minimo) * 100)) : 100;
    const card = document.createElement('div');
    card.className = 'stock-card clickable' + (low ? ' low' : '');
    card.innerHTML = `
      <div class="top-row">
        <div>
          <div class="name">${i.nombre}</div>
          <div class="unit">${i.unidad}</div>
        </div>
        ${low ? '<span class="tag-low">Bajo mínimo</span>' : ''}
      </div>
      <div class="qty-row">
        <span class="qty">${i.cantidad}</span>
        <span class="min">mínimo ${i.minimo}</span>
      </div>
      <div class="meter"><div class="meter-fill" style="width:${pct}%"></div></div>
      <div class="price-row"><span>Precio individual</span><b>${fmtMoney(i.precio || 0)}</b></div>
    `;
    card.addEventListener('click', () => openInsumoDrawer(i.id));
    grid.appendChild(card);
  });

  const addCard = document.createElement('div');
  addCard.className = 'stock-add-card';
  addCard.innerHTML = `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
    Agregar insumo
  `;
  addCard.addEventListener('click', openAddInsumoModal);
  grid.appendChild(addCard);

  document.getElementById('stockTotal').textContent = insumosData.length;
  document.getElementById('stockBajo').textContent = insumosData.filter(i => i.cantidad < i.minimo).length;
  document.getElementById('stockOk').textContent = insumosData.filter(i => i.cantidad >= i.minimo).length;
}
document.getElementById('stockSearch').addEventListener('input', renderStock);

/* ============================================================
   DRAWER: DETALLE DE INSUMO
   ============================================================ */
const insumoDrawer = document.getElementById('insumoDrawer');
const insumoDrawerOverlay = document.getElementById('insumoDrawerOverlay');
let insumoDrawerActualId = null;

function openInsumoDrawer(id){
  const i = insumosData.find(x => x.id === Number(id));
  if(!i) return;
  insumoDrawerActualId = i.id;
  const valorTotal = (i.precio || 0) * i.cantidad;

  document.getElementById('insumoDrawerNombre').textContent = i.nombre;
  document.getElementById('insumoDrawerUnidad').textContent = `Se mide en ${i.unidad}`;
  document.getElementById('insumoDrawerValorTotal').textContent = fmtMoney(valorTotal);

  const detalle = document.getElementById('insumoDrawerDetalle');
  detalle.innerHTML =
    detailRow('Precio individual', fmtMoney(i.precio || 0)) +
    detailRow('Cantidad en stock', `${i.cantidad} ${i.unidad}`) +
    detailRow('Stock mínimo', `${i.minimo} ${i.unidad}`) +
    detailRow('Estado', i.cantidad < i.minimo ? '<span class="pay-flag no">Bajo mínimo</span>' : '<span class="pay-flag si">Nivel saludable</span>') +
    detailRow('Proveedor', i.proveedor || 'Sin especificar') +
    detailRow('Valor total en stock', fmtMoney(valorTotal));

  insumoDrawer.classList.add('open');
  insumoDrawerOverlay.classList.add('open');
}
function closeInsumoDrawer(){
  insumoDrawer.classList.remove('open');
  insumoDrawerOverlay.classList.remove('open');
}
document.getElementById('insumoDrawerClose').addEventListener('click', closeInsumoDrawer);
insumoDrawerOverlay.addEventListener('click', closeInsumoDrawer);

document.getElementById('insumoDrawerEliminar').addEventListener('click', async () => {
  if(!insumoDrawerActualId) return;
  const i = insumosData.find(x => x.id === insumoDrawerActualId);
  const ok = window.confirm(`¿Eliminar "${i ? i.nombre : ''}" del stock? Esta acción no se puede deshacer.`);
  if(!ok) return;
  try{
    await apiDelete(`/api/insumos/${insumoDrawerActualId}`);
    closeInsumoDrawer();
    await cargarInsumos();
    renderStock();
  }catch(err){
    alert('No se pudo eliminar el insumo.');
  }
});

/* ============================================================
   MODAL: AGREGAR INSUMO
   ============================================================ */
const addInsumoOverlay = document.getElementById('addInsumoOverlay');
function openAddInsumoModal(){ addInsumoOverlay.classList.add('open'); }
function closeAddInsumoModal(){ addInsumoOverlay.classList.remove('open'); }
document.getElementById('openAddInsumoBtn').addEventListener('click', openAddInsumoModal);
document.getElementById('addInsumoClose').addEventListener('click', closeAddInsumoModal);
addInsumoOverlay.addEventListener('click', e => { if(e.target === addInsumoOverlay) closeAddInsumoModal(); });

document.getElementById('addInsumoForm').addEventListener('submit', async e => {
  e.preventDefault();
  const nombre = document.getElementById('insNombre').value.trim();
  const cantidad = Number(document.getElementById('insCantidad').value);
  const unidad = document.getElementById('insUnidad').value.trim();
  const minimo = Number(document.getElementById('insMinimo').value);
  const precio = Number(document.getElementById('insPrecio').value);
  const proveedor = document.getElementById('insProveedor').value.trim();
  if(!nombre || !unidad) return;

  try{
    await apiPost('/api/insumos', {nombre, cantidad, minimo, unidad, precio, proveedor});
    await cargarInsumos();
    renderStock();

    const toast = document.getElementById('insumoToast');
    toast.textContent = `${nombre}: se agregaron ${cantidad} ${unidad} al stock.`;
    toast.classList.add('show');
    setTimeout(() => toast.classList.remove('show'), 3000);

    e.target.reset();
    setTimeout(closeAddInsumoModal, 700);
  }catch(err){
    alert('No se pudo guardar el insumo. Revisá la conexión con el servidor.');
  }
});

/* ============================================================
   VISTA CLIENTES + FICHA (DRAWER)
   ============================================================ */
function clienteStats(clienteId){
  const pedidos = pedidosData
    .filter(p => p.cliente && p.cliente.id === clienteId)
    .sort((a,b)=> (b.fechaEntrega || '').localeCompare(a.fechaEntrega || ''));
  const saldo = pedidos.filter(p => !p.pagado).reduce((s,p)=> s + p.monto, 0);
  return {pedidos, saldo, ultimo: pedidos[0]};
}

function renderClientes(){
  const tbody = document.getElementById('clientesTbody');
  const q = (document.getElementById('clientesSearch').value || '').trim().toLowerCase();
  const filtrados = clientesData.filter(c => {
    const nombre = nombreCompleto(c).toLowerCase();
    const email = (c.email || '').toLowerCase();
    const telefono = c.telefono || '';
    return !q || nombre.includes(q) || email.includes(q) || telefono.includes(q);
  });
  tbody.innerHTML = '';
  filtrados.forEach(c => {
    const {pedidos, saldo, ultimo} = clienteStats(c.id);
    const tr = document.createElement('tr');
    tr.className = 'clickable client-row';
    tr.innerHTML = `
      <td class="client-name-cell"><span class="avatar">${initials(nombreCompleto(c))}</span>${nombreCompleto(c)}</td>
      <td>${c.telefono || '—'}</td>
      <td class="mono">${pedidos.length}</td>
      <td>${ultimo ? fmtFecha(ultimo.fechaEntrega) : '—'}</td>
      <td>${saldo > 0 ? `<span class="debt-tag">${fmtMoney(saldo)}</span>` : '<span style="color:var(--success);font-weight:700;">Al día</span>'}</td>
    `;
    tr.addEventListener('click', () => openDrawer(c.id));
    tbody.appendChild(tr);
  });
}
document.getElementById('clientesSearch').addEventListener('input', renderClientes);

const drawer = document.getElementById('clientDrawer');
const drawerOverlay = document.getElementById('drawerOverlay');
let drawerActualClienteId = null;

function openDrawer(clienteId){
  const c = clienteById(clienteId);
  if(!c) return;
  drawerActualClienteId = c.id;
  const {pedidos} = clienteStats(clienteId);
  document.getElementById('drawerAvatar').textContent = initials(nombreCompleto(c));
  document.getElementById('drawerNombre').textContent = nombreCompleto(c);
  document.getElementById('drawerSince').textContent = c.fechaAlta ? ('Cliente desde ' + fmtFecha(c.fechaAlta)) : 'Fecha de alta no registrada';
  document.getElementById('drawerContact').innerHTML = `
    <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.3 1.8.6 2.7a2 2 0 0 1-.4 2.1L8 9.9a16 16 0 0 0 6 6l1.4-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.5 2.7.6a2 2 0 0 1 1.8 2Z"/></svg>${c.telefono || '—'}</div>
    <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="4" width="20" height="16" rx="2"/><path d="m2 7 10 6 10-6"/></svg>${c.email || 'Sin email registrado'}</div>
    <div class="contact-item"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z"/><circle cx="12" cy="10" r="3"/></svg>${c.direccion || 'Sin dirección registrada'}</div>
  `;
  const hist = document.getElementById('drawerHistorial');
  hist.innerHTML = '';
  if(pedidos.length === 0){
    hist.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Todavía no tiene pedidos registrados.</div>';
  } else {
    pedidos.forEach(p => {
      const item = document.createElement('div');
      item.className = 'hist-item';
      item.style.cursor = 'pointer';
      item.innerHTML = `
        <div class="hist-top">
          <span class="id-cell">#${p.id}</span>
          <span class="status ${p.estado}">${estadoLabel[p.estado] || p.estado}</span>
        </div>
        <div class="hist-prod">${productoLabel(p)}</div>
        <div class="hist-meta">
          <span>${fmtFecha(p.fechaEntrega)} · ${p.cantidad} unid. · ${fmtMoney(p.monto)}</span>
          <span class="pay-flag ${p.pagado ? 'si':'no'}">${p.pagado ? 'Pagado' : 'Pendiente de pago'}</span>
        </div>
      `;
      item.addEventListener('click', () => openPedidoDrawer(p.id));
      hist.appendChild(item);
    });
  }
  drawer.classList.add('open');
  drawerOverlay.classList.add('open');
}
function closeDrawer(){
  drawer.classList.remove('open');
  drawerOverlay.classList.remove('open');
}
document.getElementById('drawerClose').addEventListener('click', closeDrawer);
drawerOverlay.addEventListener('click', closeDrawer);

document.getElementById('drawerEliminar').addEventListener('click', async () => {
  if(drawerActualClienteId === null) return;
  const c = clienteById(drawerActualClienteId);
  const {pedidos} = clienteStats(drawerActualClienteId);
  const aviso = pedidos.length > 0
    ? `¿Eliminar a ${nombreCompleto(c)}? Tiene ${pedidos.length} pedido(s) registrado(s) que quedarán sin cliente asociado. Esta acción no se puede deshacer.`
    : `¿Eliminar a ${nombreCompleto(c)}? Esta acción no se puede deshacer.`;
  const ok = window.confirm(aviso);
  if(!ok) return;
  try{
    await apiDelete(`/api/clientes/${drawerActualClienteId}`);
    closeDrawer();
    await recargarTodo();
  }catch(err){
    alert('No se pudo eliminar el cliente.');
  }
});

/* ============================================================
   VISTA REGISTRO DE PAGOS
   ============================================================ */
function fillPagoClientes(){
  const sel = document.getElementById('pagoCliente');
  const seleccionado = sel.value;
  sel.innerHTML = '<option value="">Seleccionar cliente...</option>' +
    clientesData.map(c => `<option value="${c.id}">${nombreCompleto(c)}</option>`).join('');
  if(seleccionado) sel.value = seleccionado;
}
function fillPagoPedidos(clienteId){
  const sel = document.getElementById('pagoPedido');
  if(!clienteId){ sel.innerHTML = '<option value="">Elegí primero un cliente</option>'; return; }
  const pendientes = pedidosData.filter(p => p.cliente && p.cliente.id === Number(clienteId) && !p.pagado);
  if(pendientes.length === 0){
    sel.innerHTML = '<option value="">Sin pedidos pendientes de pago</option>';
    return;
  }
  sel.innerHTML = pendientes.map(p => `<option value="${p.id}">#${p.id} — ${productoLabel(p)} (${fmtMoney(p.monto)})</option>`).join('');
  document.getElementById('pagoMonto').value = pendientes[0].monto;
}
document.getElementById('pagoCliente').addEventListener('change', e => fillPagoPedidos(e.target.value));
document.getElementById('pagoPedido').addEventListener('change', e => {
  const p = pedidosData.find(x => x.id === Number(e.target.value));
  if(p) document.getElementById('pagoMonto').value = p.monto;
});

function renderRecentPayments(){
  const wrap = document.getElementById('recentPayList');
  wrap.innerHTML = '';
  if(pagosData.length === 0){
    wrap.innerHTML = '<div style="color:var(--text-dim);font-size:13px;">Todavía no hay pagos registrados.</div>';
    return;
  }
  pagosData.slice(0,10).forEach(p => {
    const row = document.createElement('div');
    row.className = 'recent-pay-item';
    row.innerHTML = `
      <div>
        <div class="rp-cliente">${nombreCompleto(p.cliente)}</div>
        <div class="rp-meta">${p.pedido ? '#' + p.pedido.id + ' · ' : ''}${p.metodo} · ${fmtFecha(p.fecha)}</div>
      </div>
      <div style="display:flex;align-items:center;gap:10px;">
        <div class="rp-monto">${fmtMoney(p.monto)}</div>
        <button class="icon-btn" title="Eliminar pago" data-pago-id="${p.id}">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/></svg>
        </button>
      </div>
    `;
    wrap.appendChild(row);
  });
}
document.getElementById('recentPayList').addEventListener('click', async e => {
  const btn = e.target.closest('[data-pago-id]');
  if(!btn) return;
  const id = Number(btn.dataset.pagoId);
  const p = pagosData.find(x => x.id === id);
  if(!p) return;
  const ok = window.confirm(`¿Eliminar el pago de ${nombreCompleto(p.cliente)} por ${fmtMoney(p.monto)}?`);
  if(!ok) return;
  try{
    await apiDelete(`/api/pagos/${id}`);
    await recargarTodo();
  }catch(err){
    alert('No se pudo eliminar el pago.');
  }
});
document.getElementById('vaciarPagosBtn').addEventListener('click', async () => {
  if(pagosData.length === 0) return;
  const ok = window.confirm('¿Vaciar el historial de pagos recientes? Esta acción no se puede deshacer.');
  if(!ok) return;
  try{
    await apiDelete('/api/pagos');
    await cargarPagos();
    renderRecentPayments();
  }catch(err){
    alert('No se pudo vaciar el historial de pagos.');
  }
});

document.getElementById('pagoForm').addEventListener('submit', async e => {
  e.preventDefault();
  const clienteId = document.getElementById('pagoCliente').value;
  const pedidoId = document.getElementById('pagoPedido').value;
  const monto = Number(document.getElementById('pagoMonto').value);
  const metodo = document.getElementById('pagoMetodo').value;
  const fecha = document.getElementById('pagoFecha').value;
  if(!clienteId || !pedidoId || !monto || !fecha) return;

  try{
    await apiPost('/api/pagos', {
      cliente: { id: Number(clienteId) },
      pedido: { id: Number(pedidoId) },
      monto, metodo, fecha
    });

    await recargarTodo();

    const cliente = clienteById(Number(clienteId));
    const toast = document.getElementById('pagoToast');
    toast.textContent = `Pago de ${fmtMoney(monto)} registrado para ${nombreCompleto(cliente)}.`;
    toast.classList.add('show');
    setTimeout(() => toast.classList.remove('show'), 3500);

    e.target.reset();
    document.getElementById('pagoFecha').value = new Date().toISOString().slice(0,10);
    fillPagoClientes();
  }catch(err){
    alert('No se pudo registrar el pago. Revisá la conexión con el servidor.');
  }
});

/* ============================================================
   VISTA REPORTES Y ESTADÍSTICAS (datos de ejemplo, ver README)
   ============================================================ */
const periodData = {diario: ventasDiarias, semanal: ventasSemanales, mensual: ventasMensuales};
let currentPeriod = 'diario';

function renderReportChart(){
  const data = periodData[currentPeriod].filter(d => d.v > 0);
  const max = Math.max(...data.map(d => d.v));
  const container = document.getElementById('repChart');
  container.innerHTML = '';
  data.forEach(d => {
    const col = document.createElement('div');
    col.className = 'bar-col' + (d.v === max ? ' best' : '');
    const pct = (d.v / max) * 100;
    col.innerHTML = `<div class="bar" style="height:${pct}%"></div><div class="d">${d.l}</div>`;
    container.appendChild(col);
  });
}
document.getElementById('periodToggle').addEventListener('click', e => {
  const btn = e.target.closest('button');
  if(!btn) return;
  document.querySelectorAll('#periodToggle button').forEach(b => b.classList.remove('active'));
  btn.classList.add('active');
  currentPeriod = btn.dataset.period;
  renderReportChart();
});

function renderFinanzas(){
  document.getElementById('repIngresos').textContent = fmtMoney(finanzas.ingresos);
  document.getElementById('repCostos').textContent = fmtMoney(finanzas.costos);
  document.getElementById('repGanancia').textContent = fmtMoney(finanzas.ganancia);
  document.getElementById('repMargen').textContent = finanzas.margen + '%';
  document.getElementById('legendGanancia').textContent = fmtMoney(finanzas.ganancia);
  document.getElementById('legendCostos').textContent = fmtMoney(finanzas.costos);

  const gananciaPct = Math.round((finanzas.ganancia / finanzas.ingresos) * 360);
  document.getElementById('donutChart').style.background =
    `conic-gradient(var(--clay) 0deg ${gananciaPct}deg, #D8CDB0 ${gananciaPct}deg 360deg)`;
}

function renderRanking(){
  const list = document.getElementById('rankList');
  const max = Math.max(...rankingProductos.map(r => r.cantidad));
  list.innerHTML = '';
  rankingProductos.forEach((r, idx) => {
    const pct = Math.round((r.cantidad / max) * 100);
    const item = document.createElement('div');
    item.className = 'rank-item';
    item.innerHTML = `
      <div class="rank-pos">${idx+1}</div>
      <div class="rank-bar-wrap">
        <div class="rank-name">${r.producto} <span class="n">${r.cantidad} unid.</span></div>
        <div class="rank-track"><div class="rank-fill" style="width:${pct}%"></div></div>
      </div>
    `;
    list.appendChild(item);
  });
}

function downloadBlob(filename, content, type){
  const blob = new Blob([content], {type});
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url; a.download = filename;
  document.body.appendChild(a); a.click(); document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

document.getElementById('exportCsvBtn').addEventListener('click', () => {
  const data = periodData[currentPeriod].filter(d => d.v > 0);
  let csv = 'Periodo,Ventas (miles $)\n';
  data.forEach(d => { csv += `${d.l},${d.v}\n`; });
  downloadBlob(`ventas_${currentPeriod}.csv`, csv, 'text/csv;charset=utf-8;');
});

document.getElementById('exportInformeBtn').addEventListener('click', () => {
  let txt = `Informe — Barro & Taza\n`;
  txt += `Generado: ${new Date().toLocaleDateString('es-AR')}\n\n`;
  txt += `Ingresos del mes: ${fmtMoney(finanzas.ingresos)}\n`;
  txt += `Costos estimados: ${fmtMoney(finanzas.costos)}\n`;
  txt += `Ganancia neta: ${fmtMoney(finanzas.ganancia)} (margen ${finanzas.margen}%)\n\n`;
  txt += `Ranking de productos más vendidos:\n`;
  rankingProductos.forEach((r,i) => { txt += `${i+1}. ${r.producto} — ${r.cantidad} unidades\n`; });
  downloadBlob('informe_barro_y_taza.txt', txt, 'text/plain;charset=utf-8;');
});

/* ============================================================
   INICIALIZACIÓN — carga todo desde la base de datos real
   ============================================================ */
async function init(){
  document.getElementById('pagoFecha').value = new Date().toISOString().slice(0,10);
  try{
    await Promise.all([cargarClientes(), cargarPedidos(), cargarInsumos(), cargarPagos()]);
  }catch(err){
    console.error(err);
    alert('No se pudo conectar con el servidor. Verificá que el backend esté corriendo y que la URL de la API sea correcta.');
  }
  renderPedidos();
  renderStock();
  renderClientes();
  renderRecentPayments();
  fillPagoClientes();
  renderReportChart();
  renderFinanzas();
  renderRanking();
}
init();