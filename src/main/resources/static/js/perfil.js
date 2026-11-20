(function () {

  'use strict';

  // =====================================================
  // CONFIGURACIÓN
  // =====================================================

  const TOKEN_KEY = 'mzsub_token';
  const AUTH_KEY = 'mzsub_user';
  const API_BASE = '';

  // =====================================================
  // SESIÓN
  // =====================================================

  function getUser() {
    try {
      return JSON.parse(localStorage.getItem(AUTH_KEY));
    } catch (e) {
      return null;
    }
  }

  function getToken() {
    return localStorage.getItem(TOKEN_KEY);
  }

  function clearSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(AUTH_KEY);
  }

  // =====================================================
  // FETCH CON JWT
  // =====================================================

  function authFetch(url, options = {}) {

    const token = getToken();

    const headers = Object.assign(
      {},
      options.headers || {},
      {
        Authorization: token ? `Bearer ${token}` : ''
      }
    );

    return fetch(
      url,
      Object.assign(
        {},
        options,
        { headers }
      )
    );
  }

  // =====================================================
  // UTILIDADES
  // =====================================================

  function initials(nombre) {

    if (!nombre) return 'U';

    return nombre
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map(w => w[0].toUpperCase())
      .join('');
  }

  function money(n) {

    return '$' +
      Number(n || 0).toLocaleString('es-AR');
  }

  function formatDate(fecha) {

    if (!fecha) return '—';

    const date =
      new Date(fecha + 'T00:00:00');

    if (Number.isNaN(date.getTime())) {
      return fecha;
    }

    return date.toLocaleDateString(
      'es-AR',
      {
        day: 'numeric',
        month: 'long',
        year: 'numeric'
      }
    );
  }

  // =====================================================
  // ESTADOS DE PEDIDO
  // =====================================================

  const ESTADO_COLOR = {
    pendiente: '#F4B44A',
    pendiente_pago: '#9AA6A4',
    senado: '#1e40af',
    pagado_disponible: '#059669',
    confirmado: '#0D9488',
    produccion: '#F4B44A',
    terminado: '#9AA6A4',
    entregado: '#14B8C4',
    cancelado: '#E64980'
  };

  const ESTADO_LABEL = {
    pendiente: 'Pendiente',
    pendiente_pago: 'Esperando pago',
    senado: 'Señado 50%',
    pagado_disponible: 'Pagado / Disponible',
    confirmado: 'Confirmado',
    produccion: 'En producción',
    terminado: 'Terminado',
    entregado: 'Entregado',
    cancelado: 'Cancelado'
  };

  // =====================================================
  // ELEMENTOS
  // =====================================================

  const root =
    document.getElementById('perfilRoot');

  const user = getUser();

  // =====================================================
  // SIN SESIÓN
  // =====================================================

  if (!user || !getToken()) {

    root.innerHTML = `
      <div class="no-session">

        <p>
          Necesitás iniciar sesión para ver tu perfil.
        </p>

        <a
          class="btn btn-primary"
          href="/">
          Ir a la tienda
        </a>

      </div>
    `;

    return;
  }

  if (user.rol === 'ADMIN') {
    window.location.replace('/admin');
    return;
  }

  if (user.rol !== 'CLIENTE') {
    window.location.replace('/');
    return;
  }

  // =====================================================
  // ESTRUCTURA DEL PERFIL
  // =====================================================

  root.innerHTML = `

    <div class="perfil-card">

      <span class="user-avatar--lg">
        ${initials(user.nombre)}
      </span>

      <div>

        <h1 id="perfilNombre">
          Hola, ${user.nombre || 'Cliente'}
        </h1>

        <p id="perfilEmail">
          ${user.email || ''}
        </p>

        <p id="perfilDesde">
          Cliente desde ${user.desde || '—'}
        </p>

      </div>

    </div>


    <div
      class="perfil-tabs"
      id="perfilTabs">

      <button
        class="perfil-tab is-active"
        data-tab="pedidos"
        type="button">
        Mis pedidos
      </button>

      <button
        class="perfil-tab"
        data-tab="descargas"
        type="button">
        Mis descargas
      </button>

      <button
        class="perfil-tab"
        data-tab="datos"
        type="button">
        Mis datos
      </button>

      <button
        class="perfil-tab"
        data-tab="seguridad"
        type="button">
        Seguridad
      </button>

    </div>


    <!-- ================= PEDIDOS ================= -->

    <div
      class="perfil-panel"
      id="panelPedidos"
      data-panel="pedidos">

      <div
        class="pedidos-grid"
        id="pedidosGrid">

        <p class="loading-state">
          Cargando tus pedidos...
        </p>

      </div>

    </div>


    <!-- ================= DESCARGAS DIGITALES (M04) ================= -->

    <div
      class="perfil-panel"
      id="panelDescargas"
      data-panel="descargas"
      hidden>

      <div
        class="pedidos-grid descargas-grid"
        id="descargasGrid">

        <p class="loading-state">
          Cargando tus packs digitales...
        </p>

      </div>

    </div>


    <!-- ================= DATOS ================= -->

    <div
      class="perfil-panel"
      id="panelDatos"
      data-panel="datos"
      hidden>

      <form
        id="datosForm"
        class="perfil-form"
        novalidate>

        <label for="datosNombre">
          Nombre
        </label>

        <input
          type="text"
          id="datosNombre"
          autocomplete="given-name"
          required>


        <label for="datosApellido">
          Apellido
        </label>

        <input
          type="text"
          id="datosApellido"
          autocomplete="family-name">


        <label for="datosTelefono">
          Teléfono
        </label>

        <input
          type="tel"
          id="datosTelefono"
          autocomplete="tel">


        <label for="datosDireccion">
          Dirección
        </label>

        <input
          type="text"
          id="datosDireccion"
          autocomplete="street-address">


        <label for="datosEmail">
          Email
        </label>

        <input
          type="email"
          id="datosEmail"
          autocomplete="email"
          readonly>

        <div class="hint">
          El email se utiliza para identificar tu cuenta.
        </div>


        <p
          class="modal-msg"
          id="datosMsg"
          role="status">
        </p>


        <button
          type="submit"
          class="btn btn-primary">
          Guardar cambios
        </button>

      </form>

    </div>


    <!-- ================= SEGURIDAD ================= -->

    <div
      class="perfil-panel"
      id="panelSeguridad"
      data-panel="seguridad"
      hidden>

      <form
        id="passForm"
        class="perfil-form"
        novalidate>

        <label for="passActual">
          Contraseña actual
        </label>

        <input
          type="password"
          id="passActual"
          autocomplete="current-password"
          required>


        <label for="passNueva">
          Contraseña nueva
        </label>

        <input
          type="password"
          id="passNueva"
          autocomplete="new-password"
          minlength="6"
          required>

        <div class="hint">
          Mínimo 6 caracteres.
        </div>


        <label for="passConfirmar">
          Confirmar contraseña nueva
        </label>

        <input
          type="password"
          id="passConfirmar"
          autocomplete="new-password"
          minlength="6"
          required>


        <p
          class="modal-msg"
          id="passMsg"
          role="status">
        </p>


        <button
          type="submit"
          class="btn btn-primary">
          Cambiar contraseña
        </button>

      </form>


      <div class="danger-zone">

        <h3>
          Eliminar cuenta
        </h3>

        <p>
          Esta acción es permanente: se borran tus datos
          y no vas a poder deshacerla.
        </p>

        <button
          type="button"
          class="btn btn-danger"
          id="deleteAccountBtn">
          Eliminar mi cuenta
        </button>

      </div>

    </div>
  `;


  // =====================================================
  // TABS
  // =====================================================

  document
    .getElementById('perfilTabs')
    .addEventListener('click', (e) => {

      const btn =
        e.target.closest('.perfil-tab');

      if (!btn) return;

      document
        .querySelectorAll('.perfil-tab')
        .forEach(t =>
          t.classList.remove('is-active')
        );

      document
        .querySelectorAll('.perfil-panel')
        .forEach(p =>
          p.hidden = true
        );

      btn.classList.add('is-active');

      const panelId =
        'panel' +
        btn.dataset.tab.charAt(0).toUpperCase() +
        btn.dataset.tab.slice(1);

      const panel =
        document.getElementById(panelId);

      if (panel) {
        panel.hidden = false;
      }
    });


  // =====================================================
  // PEDIDOS
  // =====================================================

  const pedidosGrid =
    document.getElementById('pedidosGrid');

  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function renderPedidos(pedidos) {

    if (!pedidos || pedidos.length === 0) {

      pedidosGrid.innerHTML = `
        <p class="empty-state--pedidos">
          Todavía no hiciste ningún pedido.
        </p>
      `;

      return;
    }

    pedidosGrid.innerHTML =
      pedidos
        .map(p => {

          const estado =
            String(
              p.estado || 'pendiente'
            ).toLowerCase();

          const color =
            ESTADO_COLOR[estado] ||
            '#9AA6A4';

          const label =
            ESTADO_LABEL[estado] ||
            estado;

          // [WEB-05] Estado financiero
          const estadoFinanciero = String(p.estadoFinanciero || '').toUpperCase();
          const saldo = p.saldoRestante != null ? Number(p.saldoRestante) : (p.pagado ? 0 : Number(p.monto));
          const total = Number(p.monto || 0);

          let finLabel = 'Pendiente de pago';
          let finColor = '#b45309';
          let finBg = '#fef3c7';

          if (estadoFinanciero === 'PAGADO' || p.pagado || (saldo <= 0 && total > 0)) {
            finLabel = 'Saldado';
            finColor = '#065f46';
            finBg = '#ecfdf5';
          } else if (estadoFinanciero === 'SENIADO' || (saldo > 0 && saldo < total)) {
            finLabel = 'Seña abonada';
            finColor = '#1e40af';
            finBg = '#eff6ff';
          }

          // [WEB-05] Desglose de ítems
          let itemsHtml = '';
          if (p.items && p.items.length > 0) {
            itemsHtml = `
              <ul class="pedido-items-lista">
                ${p.items
                  .map((item) => {
                    const specs = [];
                    if (item.talle) specs.push(`Talle: ${escapeHtml(item.talle)}`);
                    if (item.color) specs.push(`Color: ${escapeHtml(item.color)}`);
                    const specsStr = specs.length ? ` <span class="pedido-spec">(${specs.join(', ')})</span>` : '';
                    const sub = Number(item.cantidad || 1) * Number(item.precioUnitario || 0);
                    return `
                      <li>
                        <div>
                          <span class="pedido-item-qty">${item.cantidad}×</span>
                          <span class="pedido-item-name">${escapeHtml(item.nombreProducto || 'Artículo')}${specsStr}</span>
                        </div>
                        <span class="pedido-item-subtotal">${money(sub)}</span>
                      </li>
                    `;
                  })
                  .join('')}
              </ul>
            `;
          } else {
            let detalle = p.detalle || 'Pedido';
            if (p.producto && p.producto.nombre) {
              detalle = `${p.producto.nombre} x${p.cantidad || 1}`;
            }
            itemsHtml = `<p class="pedido-detalle">${escapeHtml(detalle)}</p>`;
          }

          // [WEB-05] WhatsApp pre-configurado
          const resumenProductos = p.items && p.items.length
            ? `${p.items.length} producto(s)`
            : (p.detalle || 'pedido');
          const waMsg = encodeURIComponent(
            `¡Hola MZ Sublimaciones! Quiero consultar sobre mi pedido #${p.id} (${resumenProductos}).`
          );
          const waLink = `https://wa.me/5493624941616?text=${waMsg}`;

          return `
            <div class="pedido-card">

              <div class="pedido-card-top">
                <span class="pedido-id">#${p.id}</span>
                <div class="pedido-badges">
                  <span class="pedido-estado" style="background:${color}">${label}</span>
                  <span class="pedido-fin-badge" style="background:${finBg};color:${finColor}">${finLabel}</span>
                </div>
              </div>

              ${itemsHtml}

              <p class="pedido-meta">
                Entrega: ${p.fechaEntrega ? formatDate(p.fechaEntrega) : 'A coordinar'}
                ${p.formaEntrega ? ` · ${p.formaEntrega === 'envio' ? 'Envío a domicilio' : 'Retiro en taller'}` : ''}
              </p>

              <div class="pedido-finanzas-box">
                <div class="pedido-total-row">
                  <span>Total:</span>
                  <span>${money(total)}</span>
                </div>
                ${saldo > 0 ? `
                  <div class="pedido-saldo-row">
                    <span>Saldo pendiente:</span>
                    <span>${money(saldo)}</span>
                  </div>
                ` : ''}
              </div>

              <div class="pedido-card-actions">
                ${saldo > 0 && estado !== 'cancelado' && (estadoFinanciero === 'SENIADO' || saldo < total)
                  ? `<button type="button" class="btn btn-pagar-saldo" data-pedido-saldo="${escapeHtml(String(p.id))}">Pagar Saldo Restante (${money(saldo)})</button>`
                  : ''}
                <a href="${waLink}" target="_blank" rel="noopener noreferrer" class="btn-wa-pedido">
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" style="vertical-align:-2px;margin-right:6px;">
                    <path d="M12.04 2c-5.46 0-9.91 4.45-9.91 9.91 0 1.75.46 3.45 1.32 4.95L2.05 22l5.25-1.38c1.45.79 3.08 1.21 4.74 1.21 5.46 0 9.91-4.45 9.91-9.91 0-2.65-1.03-5.14-2.9-7.01A9.816 9.816 0 0 0 12.04 2z"/>
                  </svg>
                  Consultar por WhatsApp
                </a>
              </div>

            </div>
          `;
        })
        .join('');
  }


  async function cargarPedidos() {

    try {

      const res =
        await authFetch(
          `${API_BASE}/api/cliente/pedidos`
        );


      if (
        res.status === 401 ||
        res.status === 403
      ) {

        clearSession();

        window.location.href = '/';

        return;
      }


      if (!res.ok) {

        throw new Error(
          'No se pudieron cargar tus pedidos.'
        );
      }


      const pedidos =
        await res.json();

      renderPedidos(pedidos);

    } catch (error) {

      console.error(
        'Error cargando pedidos:',
        error
      );

      pedidosGrid.innerHTML = `
        <p class="empty-state--pedidos">
          No pudimos cargar tus pedidos.
          Intentá nuevamente.
        </p>
      `;
    }
  }


  const descargasGrid =
    document.getElementById('descargasGrid');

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
      descargasGrid.innerHTML = `
        <p class="empty-state--pedidos">
          Todavía no compraste ningún pack digital descargable.
        </p>
      `;
      return;
    }

    descargasGrid.innerHTML = descargas
      .map((d) => {
        const habilitada = d.descargaHabilitada === true && Boolean(d.descargaUrl);
        const badgeHtml = habilitada
          ? '<span class="badge-descarga badge-descarga--ok">Pagado / Disponible</span>'
          : '<span class="badge-descarga badge-descarga--senado">Señado 50% — Pendiente de saldo para habilitar descarga</span>';

        const actionHtml = habilitada
          ? `<a href="${escapeHtml(d.descargaUrl)}" class="btn btn-primary btn-descargar-pack">Descargar Pack</a>`
          : `<button type="button" class="btn btn-pagar-saldo" data-pedido-saldo="${escapeHtml(String(d.pedidoId))}">Pagar Saldo 50% (${money(d.saldoPendiente)})</button>`;

        return `
          <div class="pedido-card descarga-card">
            <div class="pedido-card-top">
              <span class="pedido-id">Pedido #${escapeHtml(String(d.pedidoId))}</span>
              ${badgeHtml}
            </div>
            <div class="descarga-header">
              ${d.imagenPortadaUrl
                ? `<img src="${escapeHtml(d.imagenPortadaUrl)}" alt="${escapeHtml(d.nombrePack)}" class="descarga-cover">`
                : ''}
              <div>
                <h3 class="descarga-title">${escapeHtml(d.nombrePack || 'Pack Digital')}</h3>
                <p class="descarga-meta">
                  ${escapeHtml(d.archivoNombre || 'Pack descargable')} · ${escapeHtml(formatBytes(d.archivoTamanoBytes))}
                </p>
                <p class="descarga-meta">Descargas realizadas: ${Number(d.descargasRealizadas || 0)}</p>
              </div>
            </div>
            <div class="pedido-finanzas-box">
              <div class="pedido-total-row">
                <span>Total pack:</span>
                <span>${money(d.totalPedido)}</span>
              </div>
              ${Number(d.saldoPendiente || 0) > 0
                ? `<div class="pedido-saldo-row"><span>Saldo pendiente:</span><span>${money(d.saldoPendiente)}</span></div>`
                : ''}
            </div>
            <div class="pedido-card-actions">
              ${actionHtml}
            </div>
          </div>
        `;
      })
      .join('');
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
      if (!res.ok) {
        throw new Error('No se pudieron cargar tus descargas.');
      }
      const descargas = await res.json();
      renderDescargas(descargas);
    } catch (error) {
      console.error('Error cargando descargas:', error);
      descargasGrid.innerHTML = `
        <p class="empty-state--pedidos">
          No pudimos cargar tus descargas digitales. Intentá nuevamente.
        </p>
      `;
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
      alert(data.error || 'No se pudo iniciar el pago de saldo restante en Mercado Pago.');
    } catch (err) {
      alert('No se pudo iniciar el pago de saldo restante en este momento.');
    } finally {
      btnSaldo.disabled = false;
    }
  }

  if (pedidosGrid) {
    pedidosGrid.addEventListener('click', manejarClickPagarSaldo);
  }

  if (descargasGrid) {
    descargasGrid.addEventListener('click', manejarClickPagarSaldo);
  }

  // =====================================================
  // DATOS DEL CLIENTE
  // =====================================================

  const datosForm =
    document.getElementById('datosForm');

  const datosMsg =
    document.getElementById('datosMsg');


  async function cargarDatosCliente() {

    try {

      const res =
        await authFetch(
          `${API_BASE}/api/cliente/datos`
        );


      if (
        res.status === 401 ||
        res.status === 403
      ) {

        clearSession();

        window.location.href = '/';

        return;
      }


      if (!res.ok) {

        throw new Error(
          'No se pudieron cargar tus datos.'
        );
      }


      const cliente =
        await res.json();


      document
        .getElementById('datosNombre')
        .value =
        cliente.nombre || '';


      document
        .getElementById('datosApellido')
        .value =
        cliente.apellido || '';


      document
        .getElementById('datosTelefono')
        .value =
        cliente.telefono || '';


      document
        .getElementById('datosDireccion')
        .value =
        cliente.direccion || '';


      document
        .getElementById('datosEmail')
        .value =
        cliente.email ||
        user.email ||
        '';


      document
        .getElementById('perfilNombre')
        .textContent =
        `Hola, ${
          cliente.nombre ||
          user.nombre ||
          'Cliente'
        }`;


      document
        .getElementById('perfilEmail')
        .textContent =
        cliente.email ||
        user.email ||
        '';


    } catch (error) {

      console.error(
        'Error cargando datos:',
        error
      );

      datosMsg.style.color =
        '#E64980';

      datosMsg.textContent =
        'No pudimos cargar tus datos.';
    }
  }


  // =====================================================
  // GUARDAR DATOS
  // =====================================================

  datosForm.addEventListener(
    'submit',
    async (e) => {

      e.preventDefault();


      const nombre =
        document
          .getElementById('datosNombre')
          .value
          .trim();


      const apellido =
        document
          .getElementById('datosApellido')
          .value
          .trim();


      const telefono =
        document
          .getElementById('datosTelefono')
          .value
          .trim();


      const direccion =
        document
          .getElementById('datosDireccion')
          .value
          .trim();


      if (!nombre) {

        datosMsg.style.color =
          '#E64980';

        datosMsg.textContent =
          'Completá tu nombre.';

        return;
      }


      try {

        datosMsg.style.color =
          '#9AA6A4';

        datosMsg.textContent =
          'Guardando cambios...';


        const res =
          await authFetch(
            `${API_BASE}/api/cliente/datos`,
            {
              method: 'PUT',

              headers: {
                'Content-Type':
                  'application/json'
              },

              body: JSON.stringify({
                nombre,
                apellido,
                telefono,
                direccion
              })
            }
          );


        if (
          res.status === 401 ||
          res.status === 403
        ) {

          clearSession();

          window.location.href = '/';

          return;
        }


        if (!res.ok) {

          throw new Error(
            'No se pudieron guardar los cambios.'
          );
        }


        const cliente =
          await res.json();


        const updatedUser =
          Object.assign(
            {},
            user,
            {
              nombre: cliente.nombre,
              email: cliente.email
            }
          );


        localStorage.setItem(
          AUTH_KEY,
          JSON.stringify(updatedUser)
        );


        document
          .getElementById('perfilNombre')
          .textContent =
          `Hola, ${cliente.nombre}`;


        document
          .getElementById('perfilEmail')
          .textContent =
          cliente.email;


        datosMsg.style.color =
          '#14B8C4';

        datosMsg.textContent =
          'Datos actualizados correctamente.';


      } catch (error) {

        console.error(
          'Error actualizando datos:',
          error
        );

        datosMsg.style.color =
          '#E64980';

        datosMsg.textContent =
          error.message ||
          'No pudimos actualizar tus datos.';
      }

    }
  );


  // =====================================================
  // CAMBIAR CONTRASEÑA
  // =====================================================

  const passForm =
    document.getElementById('passForm');

  const passMsg =
    document.getElementById('passMsg');


  passForm.addEventListener(
    'submit',
    async (e) => {

      e.preventDefault();


      const actual =
        document
          .getElementById('passActual')
          .value;


      const nueva =
        document
          .getElementById('passNueva')
          .value;


      const confirmar =
        document
          .getElementById('passConfirmar')
          .value;


      if (
        !actual ||
        !nueva ||
        !confirmar
      ) {

        passMsg.style.color =
          '#E64980';

        passMsg.textContent =
          'Completá todos los campos.';

        return;
      }


      if (nueva.length < 6) {

        passMsg.style.color =
          '#E64980';

        passMsg.textContent =
          'La nueva contraseña debe tener al menos 6 caracteres.';

        return;
      }


      if (nueva !== confirmar) {

        passMsg.style.color =
          '#E64980';

        passMsg.textContent =
          'Las nuevas contraseñas no coinciden.';

        return;
      }


      if (actual === nueva) {

        passMsg.style.color =
          '#E64980';

        passMsg.textContent =
          'La nueva contraseña debe ser diferente a la actual.';

        return;
      }


      try {

        passMsg.style.color =
          '#9AA6A4';

        passMsg.textContent =
          'Cambiando contraseña...';


        const res =
          await authFetch(
            `${API_BASE}/api/cliente/password`,
            {
              method: 'PUT',

              headers: {
                'Content-Type':
                  'application/json'
              },

              body: JSON.stringify({
                actual: actual,
                nueva: nueva
              })
            }
          );


        if (
          res.status === 401 ||
          res.status === 403
        ) {

          clearSession();

          window.location.href = '/';

          return;
        }


        const data =
          await res.json();


        if (!res.ok) {

          throw new Error(
            data.error ||
            'No se pudo cambiar la contraseña.'
          );
        }


        passMsg.style.color =
          '#14B8C4';

        passMsg.textContent =
          'Contraseña cambiada correctamente.';


        document
          .getElementById('passActual')
          .value = '';

        document
          .getElementById('passNueva')
          .value = '';

        document
          .getElementById('passConfirmar')
          .value = '';


      } catch (error) {

        console.error(
          'Error cambiando contraseña:',
          error
        );

        passMsg.style.color =
          '#E64980';

        passMsg.textContent =
          error.message ||
          'No se pudo cambiar la contraseña.';
      }

    }
  );


  // =====================================================
  // ELIMINAR CUENTA
  // =====================================================

  const deleteOverlay =
    document.getElementById('deleteOverlay');

  const deleteConfirmInput =
    document.getElementById('deleteConfirmInput');

  const deleteAccountBtn =
    document.getElementById('deleteAccountBtn');

  const deleteCancelBtn =
    document.getElementById('deleteCancelBtn');

  const deleteConfirmBtn =
    document.getElementById('deleteConfirmBtn');


  // Abrir modal
  deleteAccountBtn.addEventListener(
    'click',
    () => {

      deleteConfirmInput.value = '';

      deleteConfirmBtn.disabled = false;

      deleteConfirmBtn.textContent =
        'Eliminar cuenta';

      deleteOverlay.hidden = false;

      setTimeout(() => {
        deleteConfirmInput.focus();
      }, 50);
    }
  );


  // Cancelar
  deleteCancelBtn.addEventListener(
    'click',
    () => {

      deleteOverlay.hidden = true;

    }
  );


  // Cerrar haciendo click fuera
  deleteOverlay.addEventListener(
    'click',
    (e) => {

      if (e.target === deleteOverlay) {

        deleteOverlay.hidden = true;

      }

    }
  );


  // Confirmar eliminación
  deleteConfirmBtn.addEventListener(
    'click',
    async () => {

      if (
        deleteConfirmInput.value.trim() !==
        'ELIMINAR'
      ) {

        deleteConfirmInput.focus();

        return;
      }


      try {

        deleteConfirmBtn.disabled = true;

        deleteConfirmBtn.textContent =
          'Eliminando...';


        const res =
          await authFetch(
            `${API_BASE}/api/cliente/cuenta`,
            {
              method: 'DELETE'
            }
          );


        const data =
          await res.json();


        if (
          res.status === 401 ||
          res.status === 403
        ) {

          clearSession();

          window.location.href = '/';

          return;
        }


        if (!res.ok) {

          throw new Error(
            data.error ||
            'No se pudo eliminar la cuenta.'
          );
        }


        // Limpiar sesión
        clearSession();


        // Cerrar modal
        deleteOverlay.hidden = true;


        alert(
          'Tu cuenta fue eliminada correctamente.'
        );


        // Volver a la tienda
        window.location.href = '/';


      } catch (error) {

        console.error(
          'Error eliminando cuenta:',
          error
        );

        deleteConfirmBtn.disabled = false;

        deleteConfirmBtn.textContent =
          'Eliminar cuenta';


        alert(
          error.message ||
          'No se pudo eliminar la cuenta.'
        );
      }

    }
  );


  // =====================================================
  // CARGA INICIAL
  // =====================================================

  cargarDatosCliente();
  cargarPedidos();
  cargarDescargas();

})();