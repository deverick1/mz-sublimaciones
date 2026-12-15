/* =========================================================
   MZ Sublimaciones — Mi Perfil de Cliente (Moderno + Accesible)
   ========================================================= */

(function (root, factory) {
  'use strict';
  const api = factory();
  if (typeof module === 'object' && module && module.exports) {
    module.exports = api;
  }
  if (root) {
    root.PerfilCliente = api;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this, function () {
  'use strict';

  const TABS_VALIDOS = new Set(['pedidos', 'descargas', 'datos', 'seguridad']);

  function normalizarTabInicial(hash) {
    const clean = String(hash || '').replace(/^#/, '').trim().toLowerCase();
    return TABS_VALIDOS.has(clean) ? clean : 'pedidos';
  }

  function normalizarEstadoPerfil(pedidoOrEstado) {
    let raw = '';
    if (pedidoOrEstado && typeof pedidoOrEstado === 'object') {
      raw = pedidoOrEstado.estado || pedidoOrEstado.estadoV3 || '';
    } else {
      raw = pedidoOrEstado || '';
    }
    const clean = String(raw).trim().toLowerCase();
    if (!clean) return 'pendiente';
    if (clean === 'en_produccion') return 'produccion';
    return clean;
  }

  function obtenerPasoProgresoPedido(estadoRaw) {
    const est = normalizarEstadoPerfil(estadoRaw);
    if (est === 'cancelado' || est === 'pendiente_pago') return 0;
    if (est === 'entregado' || est === 'pagado_disponible') return 4;
    if (est === 'terminado') return 3;
    if (est === 'produccion') return 2;
    if (est === 'pendiente' || est === 'pendiente_sena' || est === 'senado' || est === 'confirmado') return 1;
    return 1;
  }

  function calcularResumenPerfil(pedidos, descargas) {
    const listPedidos = Array.isArray(pedidos) ? pedidos : [];
    const listDescargas = Array.isArray(descargas) ? descargas : [];

    let pedidosActivos = 0;
    let saldoPendienteTotal = 0;

    listPedidos.forEach((p) => {
      if (!p || typeof p !== 'object') return;
      const estado = normalizarEstadoPerfil(p);
      if (estado !== 'entregado' && estado !== 'cancelado') {
        pedidosActivos += 1;
      }
      if (estado !== 'cancelado') {
        const saldo = p.saldoRestante != null
          ? Number(p.saldoRestante)
          : (p.pagado ? 0 : Number(p.monto || 0));
        if (Number.isFinite(saldo) && saldo > 0) {
          saldoPendienteTotal += saldo;
        }
      }
    });

    return {
      totalPedidos: listPedidos.length,
      pedidosActivos,
      saldoPendienteTotal,
      totalDescargas: listDescargas.length
    };
  }

  function filtrarPedidosPerfil(pedidos, filtro) {
    const list = Array.isArray(pedidos) ? pedidos : [];
    if (filtro === 'activos') {
      return list.filter((p) => {
        const est = normalizarEstadoPerfil(p);
        return est !== 'entregado' && est !== 'cancelado';
      });
    }
    if (filtro === 'entregados') {
      return list.filter((p) => normalizarEstadoPerfil(p) === 'entregado');
    }
    return list;
  }

  function resolverEstadoDescarga(descarga) {
    if (!descarga || typeof descarga !== 'object') {
      return {
        estado: 'pendiente_pago',
        habilitada: false,
        puedePagarSaldo: false,
        badgeClass: 'badge-descarga--pendiente',
        badgeText: 'Pendiente de pago'
      };
    }

    const habilitada = descarga.descargaHabilitada === true && Boolean(descarga.descargaUrl);
    if (habilitada) {
      return {
        estado: 'disponible',
        habilitada: true,
        puedePagarSaldo: false,
        badgeClass: 'badge-descarga--ok',
        badgeText: 'Pagado / Disponible'
      };
    }

    const estadoFin = String(descarga.estadoFinanciero || '').trim().toUpperCase();
    const total = Number(descarga.totalPedido || 0);
    const saldo = Number(descarga.saldoPendiente != null ? descarga.saldoPendiente : total);
    const tienePagoParcial = estadoFin === 'SENIADO' || (total > 0 && saldo > 0 && saldo < total);

    if (tienePagoParcial) {
      return {
        estado: 'seniado',
        habilitada: false,
        puedePagarSaldo: true,
        badgeClass: 'badge-descarga--senado',
        badgeText: 'Seña abonada — Saldo pendiente'
      };
    }

    return {
      estado: 'pendiente_pago',
      habilitada: false,
      puedePagarSaldo: false,
      badgeClass: 'badge-descarga--pendiente',
      badgeText: 'Pendiente de pago'
    };
  }

  if (typeof document !== 'undefined') {
    const TOKEN_KEY = 'mzsub_token';
    const AUTH_KEY = 'mzsub_user';
    const API_BASE = '';

    function getUser() {
      if (typeof window.getUser === 'function') return window.getUser();
      try {
        return JSON.parse(localStorage.getItem(AUTH_KEY));
      } catch (e) {
        return null;
      }
    }

    function getToken() {
      if (typeof window.getToken === 'function') return window.getToken();
      return localStorage.getItem(TOKEN_KEY);
    }

    function clearSession() {
      if (typeof window.clearSession === 'function') {
        window.clearSession();
        return;
      }
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(AUTH_KEY);
    }

    function authFetch(url, options = {}) {
      const token = getToken();
      const headers = Object.assign({}, options.headers || {}, {
        Authorization: token ? `Bearer ${token}` : ''
      });
      return fetch(url, Object.assign({}, options, { headers }));
    }

    function esc(str) {
      if (typeof window.escapeHtml === 'function') return window.escapeHtml(str);
      return String(str == null ? '' : str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
    }

    function initialsFn(nombre) {
      if (typeof window.initials === 'function') return window.initials(nombre);
      return String(nombre || 'U').trim().split(/\s+/).slice(0, 2).map((w) => (w[0] || '').toUpperCase()).join('');
    }

    function moneyFn(n) {
      if (typeof window.money === 'function') return window.money(n);
      return '$' + Number(n || 0).toLocaleString('es-AR');
    }

    function formatDate(fecha) {
      if (!fecha) return '—';
      const date = new Date(fecha + 'T00:00:00');
      if (Number.isNaN(date.getTime())) return String(fecha);
      return date.toLocaleDateString('es-AR', { day: 'numeric', month: 'long', year: 'numeric' });
    }

    const ESTADO_CLASS = {
      pendiente: 'is-pending',
      pendiente_pago: 'is-muted',
      pendiente_sena: 'is-pending',
      senado: 'is-info',
      pagado_disponible: 'is-success',
      confirmado: 'is-success',
      produccion: 'is-info',
      en_produccion: 'is-info',
      terminado: 'is-ready',
      entregado: 'is-success',
      cancelado: 'is-danger'
    };

    const ESTADO_LABEL = {
      pendiente: 'Pendiente',
      pendiente_pago: 'Esperando pago',
      pendiente_sena: 'Pendiente de seña',
      senado: 'Señado 50%',
      pagado_disponible: 'Pagado / Disponible',
      confirmado: 'Confirmado',
      produccion: 'En producción',
      en_produccion: 'En producción',
      terminado: 'Listo para retirar',
      entregado: 'Entregado',
      cancelado: 'Cancelado'
    };

    const rootEl = document.getElementById('perfilRoot');
    const user = getUser();

    if (!rootEl) {
      return {
        normalizarTabInicial,
        normalizarEstadoPerfil,
        obtenerPasoProgresoPedido,
        calcularResumenPerfil,
        filtrarPedidosPerfil
      };
    }

    if (!user || !getToken()) {
      rootEl.innerHTML = `
        <section class="perfil-empty-session" aria-labelledby="noSessionTitle">
          <div class="perfil-empty-icon" aria-hidden="true">
            <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="8" r="4"/>
              <path d="M5 20a7 7 0 0 1 14 0"/>
            </svg>
          </div>
          <h1 id="noSessionTitle">Iniciá sesión para ver tu perfil</h1>
          <p>Desde acá podés seguir tus pedidos, descargar packs digitales y actualizar tus datos.</p>
          <div class="perfil-empty-actions">
            <button type="button" class="btn-perfil-primary" id="perfilLoginBtn">Iniciar sesión</button>
            <a class="btn-perfil-secondary" href="/">Volver a la tienda</a>
          </div>
        </section>
      `;
      document.getElementById('perfilLoginBtn')?.addEventListener('click', () => {
        if (typeof window.openAuthModal === 'function') window.openAuthModal('login');
      });
      return {
        normalizarTabInicial,
        normalizarEstadoPerfil,
        obtenerPasoProgresoPedido,
        calcularResumenPerfil,
        filtrarPedidosPerfil
      };
    }

    if (user.rol === 'ADMIN' || user.rol === 'EMPLEADO') {
      window.location.replace('/admin');
      return {
        normalizarTabInicial,
        normalizarEstadoPerfil,
        obtenerPasoProgresoPedido,
        calcularResumenPerfil,
        filtrarPedidosPerfil
      };
    }

    if (user.rol !== 'CLIENTE') {
      window.location.replace('/');
      return {
        normalizarTabInicial,
        normalizarEstadoPerfil,
        obtenerPasoProgresoPedido,
        calcularResumenPerfil,
        filtrarPedidosPerfil
      };
    }

    let pedidosCache = [];
    let descargasCache = [];
    let filtroPedidosActual = 'todos';

    const tabInicial = normalizarTabInicial(window.location ? window.location.hash : '');

    rootEl.innerHTML = `
      <section class="perfil-hero" aria-labelledby="perfilNombre">
        <div class="perfil-hero-identity">
          <span class="user-avatar user-avatar--lg" id="perfilAvatarLg">${esc(initialsFn(user.nombre))}</span>
          <div class="perfil-hero-copy">
            <span class="perfil-role-pill">Cuenta Cliente</span>
            <h1 id="perfilNombre">Hola, ${esc(user.nombre || 'Cliente')}</h1>
            <p class="perfil-hero-meta">
              <span id="perfilEmail">${esc(user.email || '')}</span>
              <span aria-hidden="true">·</span>
              <span id="perfilDesde">Cliente desde ${esc(user.desde || '—')}</span>
            </p>
          </div>
        </div>

        <div class="perfil-kpis" aria-label="Resumen de tu cuenta">
          <div class="perfil-kpi">
            <span class="perfil-kpi__label">Pedidos realizados</span>
            <strong class="perfil-kpi__value" id="perfilKpiPedidos">0</strong>
          </div>
          <div class="perfil-kpi">
            <span class="perfil-kpi__label">Saldo pendiente</span>
            <strong class="perfil-kpi__value" id="perfilKpiPendientes">$0</strong>
          </div>
          <div class="perfil-kpi">
            <span class="perfil-kpi__label">Packs digitales</span>
            <strong class="perfil-kpi__value" id="perfilKpiDescargas">0</strong>
          </div>
        </div>
      </section>

      <div class="perfil-tabs-wrap">
        <div class="perfil-tabs" id="perfilTabs" role="tablist" aria-label="Secciones de mi perfil">
          <button type="button" class="perfil-tab" id="tabPedidos" role="tab" data-tab="pedidos" aria-selected="${tabInicial === 'pedidos'}">Mis pedidos</button>
          <button type="button" class="perfil-tab" id="tabDescargas" role="tab" data-tab="descargas" aria-selected="${tabInicial === 'descargas'}">Mis descargas</button>
          <button type="button" class="perfil-tab" id="tabDatos" role="tab" data-tab="datos" aria-selected="${tabInicial === 'datos'}">Mis datos</button>
          <button type="button" class="perfil-tab" id="tabSeguridad" role="tab" data-tab="seguridad" aria-selected="${tabInicial === 'seguridad'}">Seguridad</button>
        </div>
      </div>

      <!-- ================= PEDIDOS ================= -->
      <section class="perfil-panel" id="panelPedidos" role="tabpanel" aria-labelledby="tabPedidos" data-panel="pedidos" ${tabInicial === 'pedidos' ? '' : 'hidden'}>
        <div class="perfil-panel-head">
          <div>
            <h2>Historial de pedidos</h2>
            <p>Seguimiento de producción, estado financiero y pago de saldo.</p>
          </div>
          <div class="perfil-filter-group" id="perfilPedidosFiltros" role="group" aria-label="Filtrar pedidos por estado">
            <button type="button" class="perfil-chip is-active" data-filtro-pedido="todos">Todos</button>
            <button type="button" class="perfil-chip" data-filtro-pedido="activos">Activos</button>
            <button type="button" class="perfil-chip" data-filtro-pedido="entregados">Entregados</button>
            <button type="button" class="perfil-refresh-btn" id="perfilRefreshPedidosBtn" title="Actualizar estado de pedidos">Actualizar</button>
          </div>
        </div>
        <div class="pedidos-grid" id="pedidosGrid">
          <p class="loading-state">Cargando tus pedidos...</p>
        </div>
      </section>

      <!-- ================= DESCARGAS DIGITALES ================= -->
      <section class="perfil-panel" id="panelDescargas" role="tabpanel" aria-labelledby="tabDescargas" data-panel="descargas" ${tabInicial === 'descargas' ? '' : 'hidden'}>
        <div class="perfil-panel-head">
          <div>
            <h2>Mis descargas digitales</h2>
            <p>Accedé a tus packs comprados apenas se acredite el total.</p>
          </div>
        </div>
        <div class="pedidos-grid descargas-grid" id="descargasGrid">
          <p class="loading-state">Cargando tus packs digitales...</p>
        </div>
      </section>

      <!-- ================= MIS DATOS & APARIENCIA ================= -->
      <section class="perfil-panel" id="panelDatos" role="tabpanel" aria-labelledby="tabDatos" data-panel="datos" ${tabInicial === 'datos' ? '' : 'hidden'}>
        <div class="perfil-split-grid">
          <div class="perfil-surface-card">
            <h2>Datos personales</h2>
            <p class="perfil-card-sub">Usamos esta información para precargar tus envíos y comprobantes.</p>
            <form id="datosForm" class="perfil-form" novalidate>
              <div class="perfil-form-grid">
                <div class="perfil-field">
                  <label for="datosNombre">Nombre</label>
                  <input type="text" id="datosNombre" autocomplete="given-name" required>
                </div>
                <div class="perfil-field">
                  <label for="datosApellido">Apellido</label>
                  <input type="text" id="datosApellido" autocomplete="family-name">
                </div>
                <div class="perfil-field">
                  <label for="datosTelefono">Teléfono (WhatsApp)</label>
                  <input type="tel" id="datosTelefono" inputmode="tel" autocomplete="tel">
                </div>
                <div class="perfil-field">
                  <label for="datosDireccion">Dirección de entrega</label>
                  <input type="text" id="datosDireccion" autocomplete="street-address">
                </div>
                <div class="perfil-field perfil-field--full">
                  <label for="datosEmail">Email</label>
                  <input type="email" id="datosEmail" autocomplete="email" readonly>
                  <div class="hint">El email identifica tu cuenta y no puede modificarse.</div>
                </div>
              </div>
              <p class="modal-msg" id="datosMsg" role="status" aria-live="polite"></p>
              <button type="submit" class="btn-perfil-primary" id="datosSubmitBtn">Guardar cambios</button>
            </form>
          </div>

          <div class="perfil-surface-card">
            <h2>Apariencia</h2>
            <p class="perfil-card-sub">Elegí cómo se muestra MZ Sublimaciones en este navegador.</p>
            <div class="perfil-theme-options" role="group" aria-label="Seleccionar tema de color">
              <button type="button" class="perfil-theme-card" data-theme-choice="system" aria-pressed="false">
                <strong>Automático (Sistema)</strong>
                <span>Sigue la configuración clara u oscura de tu dispositivo.</span>
              </button>
              <button type="button" class="perfil-theme-card" data-theme-choice="light" aria-pressed="false">
                <strong>Modo claro</strong>
                <span>Fondo luminoso clásico Petróleo &amp; Coral.</span>
              </button>
              <button type="button" class="perfil-theme-card" data-theme-choice="dark" aria-pressed="false">
                <strong>Modo oscuro</strong>
                <span>Superficie nocturna de bajo deslumbramiento.</span>
              </button>
            </div>
          </div>
        </div>
      </section>

      <!-- ================= SEGURIDAD ================= -->
      <section class="perfil-panel" id="panelSeguridad" role="tabpanel" aria-labelledby="tabSeguridad" data-panel="seguridad" ${tabInicial === 'seguridad' ? '' : 'hidden'}>
        <div class="perfil-split-grid">
          <div class="perfil-surface-card">
            <h2>Cambiar contraseña</h2>
            <p class="perfil-card-sub">Mantené tu cuenta protegida actualizando tu clave periódicamente.</p>
            <form id="passForm" class="perfil-form" novalidate>
              <div class="perfil-field">
                <label for="passActual">Contraseña actual</label>
                <input type="password" id="passActual" autocomplete="current-password" required>
              </div>
              <div class="perfil-field">
                <label for="passNueva">Contraseña nueva</label>
                <input type="password" id="passNueva" autocomplete="new-password" minlength="6" required>
                <div class="hint">Mínimo 6 caracteres.</div>
              </div>
              <div class="perfil-field">
                <label for="passConfirmar">Confirmar contraseña nueva</label>
                <input type="password" id="passConfirmar" autocomplete="new-password" minlength="6" required>
              </div>
              <p class="modal-msg" id="passMsg" role="status" aria-live="polite"></p>
              <button type="submit" class="btn-perfil-primary" id="passSubmitBtn">Cambiar contraseña</button>
            </form>
          </div>

          <div class="danger-zone">
            <h3>Eliminar cuenta</h3>
            <p>Esta acción es permanente: se borran tus datos de acceso y no vas a poder deshacerla.</p>
            <button type="button" class="btn-perfil-danger" id="deleteAccountBtn">Eliminar mi cuenta</button>
          </div>
        </div>
      </section>
    `;

    if (window.MZTema && typeof window.MZTema.applyColorScheme === 'function') {
      window.MZTema.applyColorScheme(window.MZTema.getStoredScheme());
    }

    function actualizarKpis() {
      const resumen = calcularResumenPerfil(pedidosCache, descargasCache);
      const kpiPed = document.getElementById('perfilKpiPedidos');
      const kpiPen = document.getElementById('perfilKpiPendientes');
      const kpiDes = document.getElementById('perfilKpiDescargas');
      if (kpiPed) kpiPed.textContent = String(resumen.totalPedidos);
      if (kpiPen) kpiPen.textContent = moneyFn(resumen.saldoPendienteTotal);
      if (kpiDes) kpiDes.textContent = String(resumen.totalDescargas);
    }

    // ---- TABS ACCESIBLES (WCAG + Hash sync) ----
    const tabsContainer = document.getElementById('perfilTabs');
    const tabButtons = [...document.querySelectorAll('.perfil-tab')];
    const tabPanels = [...document.querySelectorAll('.perfil-panel')];

    function activarTab(tabName, updateHash = false) {
      const cleanTab = TABS_VALIDOS.has(tabName) ? tabName : 'pedidos';
      tabButtons.forEach((t) => {
        const selected = t.dataset.tab === cleanTab;
        t.setAttribute('aria-selected', String(selected));
        t.tabIndex = selected ? 0 : -1;
      });
      tabPanels.forEach((p) => {
        const match = p.dataset.panel === cleanTab;
        p.hidden = !match;
      });
      if (updateHash && window.history && typeof window.history.replaceState === 'function') {
        window.history.replaceState(null, '', `#${cleanTab}`);
      }
      const activeBtn = tabButtons.find((t) => t.dataset.tab === cleanTab);
      if (activeBtn && typeof activeBtn.scrollIntoView === 'function') {
        activeBtn.scrollIntoView({ block: 'nearest', inline: 'nearest' });
      }
    }

    activarTab(tabInicial, false);

    tabsContainer?.addEventListener('click', (e) => {
      const btn = e.target.closest('.perfil-tab');
      if (!btn) return;
      activarTab(btn.dataset.tab, true);
    });

    tabsContainer?.addEventListener('keydown', (e) => {
      if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(e.key)) return;
      const idx = tabButtons.indexOf(document.activeElement);
      if (idx < 0) return;
      e.preventDefault();
      let nextIdx = idx;
      if (e.key === 'Home') nextIdx = 0;
      else if (e.key === 'End') nextIdx = tabButtons.length - 1;
      else if (e.key === 'ArrowRight') nextIdx = (idx + 1) % tabButtons.length;
      else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + tabButtons.length) % tabButtons.length;
      const nextBtn = tabButtons[nextIdx];
      nextBtn.focus();
      activarTab(nextBtn.dataset.tab, true);
    });

    window.addEventListener('hashchange', () => {
      activarTab(normalizarTabInicial(window.location.hash), false);
    });

    // ---- PEDIDOS ----
    const pedidosGrid = document.getElementById('pedidosGrid');

    function renderPedidos() {
      if (!pedidosGrid) return;
      const lista = filtrarPedidosPerfil(pedidosCache, filtroPedidosActual);
      if (lista.length === 0) {
        pedidosGrid.innerHTML = `
          <p class="empty-state--pedidos">
            ${pedidosCache.length === 0 ? 'Todavía no hiciste ningún pedido.' : 'No tenés pedidos en este filtro.'}
          </p>
        `;
        return;
      }

      pedidosGrid.innerHTML = lista.map((p) => {
        const estado = normalizarEstadoPerfil(p);
        const estadoClass = ESTADO_CLASS[estado] || 'is-muted';
        const label = estado === 'terminado' && String(p.formaEntrega || '').toLowerCase() === 'envio'
          ? 'Listo para envío'
          : (ESTADO_LABEL[estado] || estado);
        const paso = obtenerPasoProgresoPedido(estado);

        let progresoHtml = '';
        if (estado === 'cancelado') {
          progresoHtml = '<p class="pedido-cancelado-nota">Este pedido fue cancelado.</p>';
        } else if (estado !== 'pagado_disponible' && estado !== 'pendiente_pago') {
          progresoHtml = `
            <div class="pedido-progress">
              <progress class="pedido-progress-bar" value="${paso}" max="4" aria-label="Progreso del pedido #${esc(String(p.id))}: ${esc(label)} (paso ${paso} de 4)"></progress>
              <ol class="pedido-stepper" aria-hidden="true">
                <li class="${paso >= 1 ? 'is-done' : ''}${paso === 1 ? ' is-current' : ''}">Confirmado</li>
                <li class="${paso >= 2 ? 'is-done' : ''}${paso === 2 ? ' is-current' : ''}">Producción</li>
                <li class="${paso >= 3 ? 'is-done' : ''}${paso === 3 ? ' is-current' : ''}">Terminado</li>
                <li class="${paso >= 4 ? 'is-done' : ''}${paso === 4 ? ' is-current' : ''}">Entregado</li>
              </ol>
            </div>
          `;
        }

        const estadoFinanciero = String(p.estadoFinanciero || '').toUpperCase();
        const saldo = p.saldoRestante != null ? Number(p.saldoRestante) : (p.pagado ? 0 : Number(p.monto));
        const total = Number(p.monto || 0);

        let finLabel = 'Pendiente de pago';
        let finClass = 'is-warning';
        if (estadoFinanciero === 'PAGADO' || p.pagado || (saldo <= 0 && total > 0)) {
          finLabel = 'Saldado';
          finClass = 'is-success';
        } else if (estadoFinanciero === 'SENIADO' || (saldo > 0 && saldo < total)) {
          finLabel = 'Seña abonada';
          finClass = 'is-info';
        }

        let itemsHtml = '';
        if (Array.isArray(p.items) && p.items.length > 0) {
          itemsHtml = `
            <ul class="pedido-items-lista">
              ${p.items.map((item) => {
                const specs = [];
                if (item.talle) specs.push(`Talle: ${esc(item.talle)}`);
                if (item.color) specs.push(`Color: ${esc(item.color)}`);
                const specsStr = specs.length ? ` <span class="pedido-spec">(${specs.join(', ')})</span>` : '';
                const sub = Number(item.cantidad || 1) * Number(item.precioUnitario || 0);
                return `
                  <li>
                    <div class="pedido-item-main">
                      <span class="pedido-item-qty">${Number(item.cantidad || 1)}×</span>
                      <span class="pedido-item-name">${esc(item.nombreProducto || 'Artículo')}${specsStr}</span>
                    </div>
                    <span class="pedido-item-subtotal">${moneyFn(sub)}</span>
                  </li>
                `;
              }).join('')}
            </ul>
          `;
        } else {
          let detalle = p.detalle || 'Pedido';
          if (p.producto && p.producto.nombre) {
            detalle = `${p.producto.nombre} x${p.cantidad || 1}`;
          }
          itemsHtml = `<p class="pedido-detalle">${esc(detalle)}</p>`;
        }

        const resumenProductos = Array.isArray(p.items) && p.items.length
          ? `${p.items.length} producto(s)`
          : (p.detalle || 'pedido');
        const waMsg = encodeURIComponent(`¡Hola MZ Sublimaciones! Quiero consultar sobre mi pedido #${p.id} (${resumenProductos}).`);
        const waLink = `https://wa.me/5493624941616?text=${waMsg}`;

        return `
          <article class="pedido-card">
            <div class="pedido-card-top">
              <span class="pedido-id">Pedido #${esc(String(p.id))}</span>
              <div class="pedido-badges">
                <span class="pedido-estado ${estadoClass}">${esc(label)}</span>
                <span class="pedido-fin-badge ${finClass}">${esc(finLabel)}</span>
              </div>
            </div>

            ${progresoHtml}

            ${itemsHtml}

            <p class="pedido-meta">
              ${String(p.formaEntrega || '').toLowerCase() === 'digital'
                ? 'Entrega digital · Disponible en Mi Perfil → Mis Descargas al saldar el 100%'
                : `Entrega: ${p.fechaEntrega ? esc(formatDate(p.fechaEntrega)) : 'A coordinar'}${p.formaEntrega ? ` · ${p.formaEntrega === 'envio' ? 'Envío a domicilio' : 'Retiro en taller'}` : ''}`}
            </p>

            <div class="pedido-finanzas-box">
              <div class="pedido-total-row">
                <span>Total</span>
                <span>${moneyFn(total)}</span>
              </div>
              ${saldo > 0 ? `
                <div class="pedido-saldo-row">
                  <span>Saldo pendiente</span>
                  <span>${moneyFn(saldo)}</span>
                </div>
              ` : ''}
            </div>

            <div class="pedido-card-actions">
              ${saldo > 0 && estado !== 'cancelado' && (estadoFinanciero === 'SENIADO' || saldo < total)
                ? `<button type="button" class="btn-perfil-primary btn-pagar-saldo" data-pedido-saldo="${esc(String(p.id))}">Pagar Saldo Restante (${moneyFn(saldo)})</button>`
                : ''}
              <a href="${waLink}" target="_blank" rel="noopener noreferrer" class="btn-wa-pedido">
                Consultar por WhatsApp
              </a>
            </div>
          </article>
        `;
      }).join('');
    }

    document.getElementById('perfilPedidosFiltros')?.addEventListener('click', (e) => {
      const chip = e.target.closest('.perfil-chip');
      if (!chip) return;
      document.querySelectorAll('#perfilPedidosFiltros .perfil-chip').forEach((c) => c.classList.remove('is-active'));
      chip.classList.add('is-active');
      filtroPedidosActual = chip.dataset.filtroPedido || 'todos';
      renderPedidos();
    });

    document.getElementById('perfilRefreshPedidosBtn')?.addEventListener('click', () => {
      cargarPedidos();
    });

    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'visible') {
        cargarPedidos();
      }
    });

    async function cargarPedidos() {
      try {
        const res = await authFetch(`${API_BASE}/api/cliente/pedidos`, { cache: 'no-store' });
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        if (!res.ok) throw new Error('No se pudieron cargar tus pedidos.');
        pedidosCache = await res.json();
        actualizarKpis();
        renderPedidos();
      } catch (err) {
        if (pedidosGrid) {
          pedidosGrid.innerHTML = '<p class="empty-state--pedidos">No pudimos cargar tus pedidos. Intentá nuevamente.</p>';
        }
      }
    }

    // ---- DESCARGAS DIGITALES ----
    const descargasGrid = document.getElementById('descargasGrid');

    function formatBytes(bytes) {
      const val = Number(bytes || 0);
      if (!val || val <= 0) return 'Archivo digital';
      if (val < 1024) return `${val} B`;
      if (val < 1024 * 1024) return `${(val / 1024).toFixed(1)} KB`;
      return `${(val / (1024 * 1024)).toFixed(2)} MB`;
    }

    function renderDescargas(descargas) {
      if (!descargasGrid) return;
      if (!Array.isArray(descargas) || descargas.length === 0) {
        descargasGrid.innerHTML = '<p class="empty-state--pedidos">Todavía no compraste ningún pack digital descargable.</p>';
        return;
      }

      descargasGrid.innerHTML = descargas.map((d) => {
        const infoEstado = resolverEstadoDescarga(d);
        const badgeHtml = `<span class="badge-descarga ${infoEstado.badgeClass}">${esc(infoEstado.badgeText)}</span>`;

        const waMsg = encodeURIComponent(
          `¡Hola MZ Sublimaciones! Quiero enviar el comprobante o consultar por el pago de mi pack digital del pedido #${d.pedidoId} (${d.nombrePack || 'Pack Digital'}).`
        );
        const waLink = `https://wa.me/5493624941616?text=${waMsg}`;

        let pendingNoteHtml = '';
        let actionHtml = '';
        if (infoEstado.habilitada) {
          actionHtml = `<a href="${esc(d.descargaUrl)}" class="btn-perfil-primary btn-descargar-pack">Descargar Pack</a>`;
        } else if (infoEstado.puedePagarSaldo) {
          actionHtml = `<button type="button" class="btn-perfil-primary btn-pagar-saldo" data-pedido-saldo="${esc(String(d.pedidoId))}">Pagar saldo restante (${moneyFn(d.saldoPendiente)})</button>`;
        } else {
          pendingNoteHtml = '<p class="descarga-pending-note">Pago pendiente de acreditación. La descarga se habilitará automáticamente al confirmarse el 100% del pago.</p>';
          actionHtml = `<a href="${waLink}" target="_blank" rel="noopener noreferrer" class="btn-wa-pedido">Enviar comprobante por WhatsApp</a>`;
        }

        return `
          <article class="pedido-card descarga-card">
            <div class="pedido-card-top">
              <span class="pedido-id">Pedido #${esc(String(d.pedidoId))}</span>
              ${badgeHtml}
            </div>
            <div class="descarga-header">
              ${d.imagenPortadaUrl ? `<img src="${esc(d.imagenPortadaUrl)}" alt="${esc(d.nombrePack)}" class="descarga-cover">` : ''}
              <div>
                <h3 class="descarga-title">${esc(d.nombrePack || 'Pack Digital')}</h3>
                <p class="descarga-meta">${esc(d.archivoNombre || 'Pack descargable')} · ${esc(formatBytes(d.archivoTamanoBytes))}</p>
                <p class="descarga-meta">Descargas realizadas: ${Number(d.descargasRealizadas || 0)}</p>
              </div>
            </div>
            <div class="pedido-finanzas-box">
              <div class="pedido-total-row">
                <span>Total pack</span>
                <span>${moneyFn(d.totalPedido)}</span>
              </div>
              ${Number(d.saldoPendiente || 0) > 0
                ? `<div class="pedido-saldo-row"><span>${infoEstado.puedePagarSaldo ? 'Saldo pendiente' : 'Pendiente de pago'}</span><span>${moneyFn(d.saldoPendiente)}</span></div>`
                : ''}
            </div>
            ${pendingNoteHtml}
            <div class="pedido-card-actions">${actionHtml}</div>
          </article>
        `;
      }).join('');
    }

    async function cargarDescargas() {
      if (!descargasGrid) return;
      try {
        const res = await authFetch(`${API_BASE}/api/cliente/descargas`);
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        if (!res.ok) throw new Error('No se pudieron cargar tus descargas.');
        descargasCache = await res.json();
        actualizarKpis();
        renderDescargas(descargasCache);
      } catch (err) {
        descargasGrid.innerHTML = '<p class="empty-state--pedidos">No pudimos cargar tus descargas digitales. Intentá nuevamente.</p>';
      }
    }

    async function manejarClickPagarSaldo(e) {
      const btnSaldo = e.target.closest('.btn-pagar-saldo');
      if (!btnSaldo) return;
      const pedidoId = btnSaldo.dataset.pedidoSaldo;
      btnSaldo.disabled = true;
      try {
        const res = await authFetch(`${API_BASE}/api/cliente/pedidos/${encodeURIComponent(pedidoId)}/saldo-preferencia`, {
          method: 'POST'
        });
        const data = await res.json().catch(() => ({}));
        if (res.ok && data.initPoint) {
          window.location.assign(data.initPoint);
          return;
        }
        if (typeof window.showToast === 'function') {
          window.showToast(data.error || 'No se pudo iniciar el pago del saldo.');
        }
      } catch (err) {
        if (typeof window.showToast === 'function') {
          window.showToast('No se pudo iniciar el pago de saldo en este momento.');
        }
      } finally {
        btnSaldo.disabled = false;
      }
    }

    pedidosGrid?.addEventListener('click', manejarClickPagarSaldo);
    descargasGrid?.addEventListener('click', manejarClickPagarSaldo);

    // ---- DATOS PERSONALES ----
    const datosForm = document.getElementById('datosForm');
    const datosMsg = document.getElementById('datosMsg');
    const datosNombre = document.getElementById('datosNombre');

    datosNombre?.addEventListener('input', () => datosNombre.removeAttribute('aria-invalid'));

    async function cargarDatosCliente() {
      try {
        const res = await authFetch(`${API_BASE}/api/cliente/datos`);
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        if (!res.ok) throw new Error('No se pudieron cargar tus datos.');
        const cliente = await res.json();

        if (datosNombre) datosNombre.value = cliente.nombre || '';
        document.getElementById('datosApellido').value = cliente.apellido || '';
        document.getElementById('datosTelefono').value = cliente.telefono || '';
        document.getElementById('datosDireccion').value = cliente.direccion || '';
        document.getElementById('datosEmail').value = cliente.email || user.email || '';

        const pNom = document.getElementById('perfilNombre');
        const pEm = document.getElementById('perfilEmail');
        const pAv = document.getElementById('perfilAvatarLg');
        const nom = cliente.nombre || user.nombre || 'Cliente';
        if (pNom) pNom.textContent = `Hola, ${nom}`;
        if (pEm) pEm.textContent = cliente.email || user.email || '';
        if (pAv) pAv.textContent = initialsFn(nom);
      } catch (err) {
        if (datosMsg) {
          datosMsg.className = 'modal-msg is-error';
          datosMsg.textContent = 'No pudimos cargar tus datos.';
        }
      }
    }

    datosForm?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const nombre = datosNombre?.value.trim() || '';
      const apellido = document.getElementById('datosApellido')?.value.trim() || '';
      const telefono = document.getElementById('datosTelefono')?.value.trim() || '';
      const direccion = document.getElementById('datosDireccion')?.value.trim() || '';
      const submitBtn = document.getElementById('datosSubmitBtn');

      if (!nombre) {
        datosNombre?.setAttribute('aria-invalid', 'true');
        datosNombre?.focus();
        if (datosMsg) {
          datosMsg.className = 'modal-msg is-error';
          datosMsg.textContent = 'Completá tu nombre.';
        }
        return;
      }

      if (submitBtn) submitBtn.disabled = true;
      if (datosMsg) {
        datosMsg.className = 'modal-msg';
        datosMsg.textContent = 'Guardando cambios...';
      }

      try {
        const res = await authFetch(`${API_BASE}/api/cliente/datos`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ nombre, apellido, telefono, direccion })
        });
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        if (!res.ok) throw new Error('No se pudieron guardar los cambios.');
        const cliente = await res.json();

        const updatedUser = Object.assign({}, user, { nombre: cliente.nombre, email: cliente.email });
        localStorage.setItem(AUTH_KEY, JSON.stringify(updatedUser));
        if (typeof window.renderAuth === 'function') window.renderAuth();

        document.getElementById('perfilNombre').textContent = `Hola, ${cliente.nombre}`;
        document.getElementById('perfilEmail').textContent = cliente.email;
        document.getElementById('perfilAvatarLg').textContent = initialsFn(cliente.nombre);

        if (datosMsg) {
          datosMsg.className = 'modal-msg is-success';
          datosMsg.textContent = 'Datos actualizados correctamente.';
        }
      } catch (err) {
        if (datosMsg) {
          datosMsg.className = 'modal-msg is-error';
          datosMsg.textContent = err.message || 'No pudimos actualizar tus datos.';
        }
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });

    // ---- CONTRASEÑA ----
    const passForm = document.getElementById('passForm');
    const passMsg = document.getElementById('passMsg');
    const passActualEl = document.getElementById('passActual');
    const passNuevaEl = document.getElementById('passNueva');
    const passConfirmEl = document.getElementById('passConfirmar');

    [passActualEl, passNuevaEl, passConfirmEl].forEach((el) => {
      el?.addEventListener('input', () => el.removeAttribute('aria-invalid'));
    });

    passForm?.addEventListener('submit', async (e) => {
      e.preventDefault();
      const actual = passActualEl?.value || '';
      const nueva = passNuevaEl?.value || '';
      const confirmar = passConfirmEl?.value || '';
      const submitBtn = document.getElementById('passSubmitBtn');

      if (!actual) {
        passActualEl?.setAttribute('aria-invalid', 'true');
        passActualEl?.focus();
        passMsg.className = 'modal-msg is-error';
        passMsg.textContent = 'Ingresá tu contraseña actual.';
        return;
      }
      if (nueva.length < 6) {
        passNuevaEl?.setAttribute('aria-invalid', 'true');
        passNuevaEl?.focus();
        passMsg.className = 'modal-msg is-error';
        passMsg.textContent = 'La nueva contraseña debe tener al menos 6 caracteres.';
        return;
      }
      if (nueva !== confirmar) {
        passConfirmEl?.setAttribute('aria-invalid', 'true');
        passConfirmEl?.focus();
        passMsg.className = 'modal-msg is-error';
        passMsg.textContent = 'Las nuevas contraseñas no coinciden.';
        return;
      }
      if (actual === nueva) {
        passNuevaEl?.setAttribute('aria-invalid', 'true');
        passNuevaEl?.focus();
        passMsg.className = 'modal-msg is-error';
        passMsg.textContent = 'La nueva contraseña debe ser diferente a la actual.';
        return;
      }

      if (submitBtn) submitBtn.disabled = true;
      passMsg.className = 'modal-msg';
      passMsg.textContent = 'Cambiando contraseña...';

      try {
        const res = await authFetch(`${API_BASE}/api/cliente/password`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ actual, nueva })
        });
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.error || 'No se pudo cambiar la contraseña.');

        passMsg.className = 'modal-msg is-success';
        passMsg.textContent = 'Contraseña cambiada correctamente.';
        passForm.reset();
      } catch (err) {
        passMsg.className = 'modal-msg is-error';
        passMsg.textContent = err.message || 'No se pudo cambiar la contraseña.';
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });

    // ---- ELIMINAR CUENTA (<dialog> NATIVO) ----
    const deleteDialog = document.getElementById('deleteOverlay');
    const deleteConfirmInput = document.getElementById('deleteConfirmInput');
    const deleteAccountBtn = document.getElementById('deleteAccountBtn');
    const cancelDeleteBtn = document.getElementById('cancelDeleteBtn');
    const closeDeleteDialogBtn = document.getElementById('closeDeleteDialogBtn');
    const confirmDeleteBtn = document.getElementById('confirmDeleteBtn');
    const deleteMsg = document.getElementById('deleteMsg');

    function abrirDeleteDialog() {
      if (!deleteDialog) return;
      if (deleteConfirmInput) {
        deleteConfirmInput.value = '';
        deleteConfirmInput.removeAttribute('aria-invalid');
      }
      if (confirmDeleteBtn) confirmDeleteBtn.disabled = true;
      if (deleteMsg) deleteMsg.textContent = '';

      if (typeof deleteDialog.showModal === 'function') {
        if (!deleteDialog.open) deleteDialog.showModal();
      } else {
        deleteDialog.setAttribute('open', 'open');
      }
      deleteConfirmInput?.focus();
    }

    function cerrarDeleteDialog() {
      if (!deleteDialog) return;
      if (typeof deleteDialog.close === 'function' && deleteDialog.open) {
        deleteDialog.close();
      } else {
        deleteDialog.removeAttribute('open');
      }
    }

    deleteAccountBtn?.addEventListener('click', abrirDeleteDialog);
    cancelDeleteBtn?.addEventListener('click', cerrarDeleteDialog);
    closeDeleteDialogBtn?.addEventListener('click', cerrarDeleteDialog);

    deleteDialog?.addEventListener('click', (e) => {
      if (e.target === deleteDialog) cerrarDeleteDialog();
    });

    deleteConfirmInput?.addEventListener('input', () => {
      deleteConfirmInput.removeAttribute('aria-invalid');
      if (confirmDeleteBtn) {
        confirmDeleteBtn.disabled = deleteConfirmInput.value.trim() !== 'ELIMINAR';
      }
    });

    confirmDeleteBtn?.addEventListener('click', async () => {
      if (!deleteConfirmInput || deleteConfirmInput.value.trim() !== 'ELIMINAR') {
        deleteConfirmInput?.setAttribute('aria-invalid', 'true');
        deleteConfirmInput?.focus();
        return;
      }

      confirmDeleteBtn.disabled = true;
      confirmDeleteBtn.textContent = 'Eliminando...';

      try {
        const res = await authFetch(`${API_BASE}/api/cliente/cuenta`, { method: 'DELETE' });
        const data = await res.json().catch(() => ({}));
        if (res.status === 401 || res.status === 403) {
          clearSession();
          window.location.href = '/';
          return;
        }
        if (!res.ok) throw new Error(data.error || 'No se pudo eliminar la cuenta.');

        clearSession();
        cerrarDeleteDialog();
        if (typeof window.showToast === 'function') window.showToast('Tu cuenta fue eliminada.');
        window.location.href = '/';
      } catch (err) {
        confirmDeleteBtn.disabled = false;
        confirmDeleteBtn.textContent = 'Sí, eliminar';
        if (deleteMsg) {
          deleteMsg.className = 'modal-msg is-error';
          deleteMsg.textContent = err.message || 'No se pudo eliminar la cuenta.';
        }
      }
    });

    cargarDatosCliente();
    cargarPedidos();
    cargarDescargas();
  }

  return {
    normalizarTabInicial,
    normalizarEstadoPerfil,
    obtenerPasoProgresoPedido,
    calcularResumenPerfil,
    filtrarPedidosPerfil,
    resolverEstadoDescarga
  };
});
