# Requerimiento de Negocio — [M09] Pulido UX/UI Integral, Responsive & Hardening Producción

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M09` |
| **Module Slug** | `v3-09-pulido-ux-ui-hardening-produccion` |
| **Referencias Spec / ADR** | `RNF01` (Hardening HTTP & Cero Secretos), `RNF02` (Responsive & Accesibilidad), `RNF04`, End-to-End MVP v3.1 |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`guia-despliegue-produccion.md`](guia-despliegue-produccion.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Dependencias** | `M01`–`M08` (`✅ Completado`) |
| **Esquema DB** | Valida Flyway `V1`–`V5` (`ddl-auto=validate` en perfil `prod`; no requiere `V6`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como DevOps / Administrador de Producción (`RNF01`),**  
   **necesito** un endpoint público de health check (`/api/publico/health`), encabezados HTTP defensivos (`X-Content-Type-Options`, `X-Frame-Options`, `Content-Security-Policy: frame-ancestors 'none'`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy`), limpieza de sesión completa (`Clear-Site-Data`) en `/api/auth/logout` y perfil `prod` endurecido sin stacktraces ni secretos hardcodeados,  
   **para** desplegar MZ Sublimaciones v3.1 detrás de HTTPS/Nginx con exposición mínima ante XSS, clickjacking, MIME sniffing o fugas de entorno.

2. **HU-02 — Como Operador y Administrador del Panel Interno (`RNF02`, WCAG AA),**  
   **necesito** que el panel de gestión (`/admin`) disponga de navegación móvil accesible con cajón lateral (`#adminSidebarToggle`), elementos `<button>` nativos sin `<div>` simulados, skip link al contenido principal, contenedores de tablas desplazables por teclado (`role="region"`, `tabindex="0"`) con encabezados sticky y vista completa en `reportes.html` + `reportes.js` para las métricas v3.1 (`BigDecimal` ganancia neta, costos, margen, alertas unificadas y reintento de emails `M08`),  
   **para** operar el taller, caja y dashboard desde escritorio o móvil con accesibilidad teclado/lector de pantalla y cero inyecciones HTML en DOM.

3. **HU-03 — Como Equipo de QA / Ingeniería (`atdd-tdd-aaa-specialist`),**  
   **necesito** verificación automatizada del 100% de las plantillas HTML (idioma `es` + `viewport`), los 16 módulos JavaScript (`node --check`), encabezados de seguridad, perfil `prod` y una Guía de Despliegue a Producción verificable,  
   **para** cerrar el MVP v3.1 con el 100% de la suite Maven en verde y cero regresiones.

---

## 3. Criterios de Aceptación

### `CA-01` — Endpoint de Salud y Cabeceras Defensivas HTTP (`RNF01`)
1. `GET /api/publico/health` responde `200 OK` de manera pública con JSON `{ "status": "UP", "service": "mz-sublimaciones", "version": "3.1", "timestamp": "<ISO-8601>" }`.
2. Todas las respuestas HTTP de `SecurityConfig` incluyen:
   - `X-Content-Type-Options: nosniff`
   - `X-Frame-Options: DENY`
   - `Referrer-Policy: strict-origin-when-cross-origin`
   - `Permissions-Policy: camera=(), geolocation=(), microphone=(), focus-without-user-activation=()`
   - `Content-Security-Policy: frame-ancestors 'none'`
   - `Cross-Origin-Opener-Policy: same-origin-allow-popups` *(protege contra XS-Leaks permitiendo flujos iniciados hacia Mercado Pago Checkout Pro)*.
3. `POST /api/auth/logout` devuelve `204 No Content`, expira `MZ_AUTH_TOKEN` (`Max-Age=0`) e incluye `Clear-Site-Data: "cookies", "storage", "cache"`.

### `CA-02` — Hardening del Perfil `prod` y Auditoría Cero Secretos
1. [`application-prod.properties`](../../../src/main/resources/application-prod.properties) configura obligatoriamente:
   - `spring.jpa.hibernate.ddl-auto=validate`
   - `app.security.cookie-secure=${AUTH_COOKIE_SECURE:true}`
   - `app.storage.provider=${STORAGE_PROVIDER:s3}`
   - `app.mail.enabled=${MAIL_ENABLED:true}`
   - `server.forward-headers-strategy=framework`
   - `server.error.include-stacktrace=never`, `server.error.include-exception=false`, `server.error.include-binding-errors=never`.
2. Cero secretos reales o literales (`APP_USR-`, `TEST-...`, passwords sin `${...}`) en `application*.properties` ni código fuente.

### `CA-03` — Responsive Mobile Drawer y Accesibilidad WCAG en Panel `/admin` (`RNF02`)
1. En [`panel-gestion.html`](../../../src/main/resources/templates/admin/panelGestion/panel-gestion.html) y [`barra-lateral.html`](../../../src/main/resources/templates/admin/componentesAdmin/barra-lateral.html):
   - Skip link `<a href="#adminMainContent" class="visually-hidden skip-link">Saltar al contenido principal</a>` y `<main ... id="adminMainContent" tabindex="-1">`.
   - Botón hamburguesa móvil `#adminSidebarToggle` (`aria-controls="adminSidebar"`, `aria-expanded="false"`, target mínimo $\ge 40\times 40\text{px}$ en móvil), botón cerrar `#adminSidebarClose` y fondo `#sidebarBackdrop` cerrable con `Escape`.
   - Todos los ítems del menú lateral usan `<button type="button" class="nav-item" data-view="...">` nativos en lugar de `<div role="button">`.
2. Tablas de [`pedidos.html`](../../../src/main/resources/templates/admin/secciones/pedidos.html) y [`clientes.html`](../../../src/main/resources/templates/admin/secciones/clientes.html) envueltas en `.table-wrapper` con `role="region"`, `tabindex="0"`, `aria-label` descriptivo y `th[scope="col"]` con encabezado sticky.

### `CA-04` — Integración UI del Dashboard `M08` (`BigDecimal`) sin Riesgo XSS
1. [`reportes.html`](../../../src/main/resources/templates/admin/secciones/reportes.html) incorpora filtros de fecha (`#repDesde`, `#repHasta`, `#repFiltrarBtn`, `#repLimpiarFiltroBtn`, `#repFilterError`), KPIs v3.1 (`#repGananciaNeta`, `#repCostoInsumos`, `#repMargen`, `#repPedidosActivos`), desgloses por técnica/canal (`#repTecnicasList`, `#repCanalesList`), alertas unificadas (`#repAlertasStock`) y bandeja de emails (`#repNotificacionesList`), manteniendo intactos los IDs legados de `FIN-02`.
2. [`reportes.js`](../../../src/main/resources/static/js/reportes.js) consulta `GET /api/reportes/dashboard`, `GET /api/admin/notificaciones-email` y `POST /api/admin/notificaciones-email/{id}/reintentar`, construyendo nodos DOM seguros (`document.createElement` + `textContent`) sin concatenar datos en `innerHTML`.

### `CA-05` — Cobertura Integral JS/Thymeleaf y Guía Operativa de Despliegue
1. `ViewRenderingTest` valida dinámicamente el 100% de los 16 archivos `.js` en `src/main/resources/static/js/` con `node --check`, más `<html lang="es"` y `<meta name="viewport">` en las 7 rutas Thymeleaf.
2. Documento operativo [`guia-despliegue-produccion.md`](guia-despliegue-produccion.md) listo para pase a producción.

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Cero Regresiones Visibles ni Contables):** La vista de reportes preserva 100% de compatibilidad con `FIN-02` (`repIngresos`, `exportCsvBtn`, etc.) y `ReporteControllerTest`.
* **RN-02 (DOM Seguro sin XSS):** Toda inserción de valores externos/DB en nuevos paneles de `M09` usa exclusivamente nodos DOM + `textContent`.
* **RN-03 (COOP Compatible con Checkout Pro):** `Cross-Origin-Opener-Policy` usa `same-origin-allow-popups` para no interferir con redirecciones/ventanas hacia Mercado Pago.
* **RN-04 (Accesibilidad Teclado & Focus):** Se preservan indicadores visibles `:focus-visible` y navegación por `Tab`, `Enter`, `Space` y `Escape` en cajón lateral y tablas desplazables.
* **RN-05 (Validación de Esquema Estática en `prod`):** El perfil `prod` jamás muta tablas automáticamente (`ddl-auto=validate`); depende íntegramente de Flyway `V1`–`V5`.
