# Plan de Implementación por Fases — Modernización UI & Frontend (MZ Sublimaciones)

> **Rol:** Senior FrontEnd Engineer  
> **Alcance:** Tienda pública (`templates/tienda/`, `templates/componentes/`), Panel de Gestión Admin (`templates/admin/`), hojas de estilo (`static/css/`), módulos JavaScript (`static/js/`), assets (`static/img/`) y cabeceras HTTP de seguridad (`SecurityConfig.java`).  
> **Estado:** Todas las fases (**Fase 1 a Fase 6**) completadas y verificadas (suite completa Maven **624/624 PASS**, `0` hallazgos `legacy-scan`, sin commits de Git).  
> **Servidor local de pruebas:** `http://localhost:8080` (ejecutándose en segundo plano con recarga directa de templates y estáticos).

---

## 1. Principios de Ingeniería y Reglas de Ejecución

1. **Sin commits automáticos:** No se creará ningún commit de Git durante las fases hasta indicación explícita.
2. **Aprobación fase por fase (STOP GATE):** Al finalizar cada fase se entregarán resultados de pruebas automatizadas y una guía exacta de verificación manual en `http://localhost:8080`, esperando confirmación antes de avanzar a la siguiente.
3. **Disciplina ATDD / TDD (Red-Green-Refactor + AAA):** Cada fase agregará o actualizará tests automatizados (JUnit 5 + MockMvc + validación JS en Node.js siguiendo el patrón de `FrontendDesignSystemYPerfilTest` y `ViewRenderingTest`) con fases explícitas `// ARRANGE`, `// ACT`, `// ASSERT` y nomenclatura semántica.
4. **Cero regresiones sobre lo que ya está bien:** Se preservarán íntegramente las piezas modernas ya validadas (ver §2) y los IDs/contratos verificados por la suite actual.

---

## 2. Qué NO se va a reescribir (Base Sólida a Preservar)

| Área | Archivos | Motivo para mantener |
| :--- | :--- | :--- |
| **Sistema de Design Tokens & Tema Claro/Oscuro** | `static/css/tokens.css`, `static/js/core/tema.js` | Ya implementa `<meta name="color-scheme" content="light dark">`, `:root { color-scheme: light dark }`, `light-dark()` con `@supports` + fallback `@media (prefers-color-scheme: dark)`, `accent-color`, `scrollbar-color` con fallback WebKit, `@media (forced-colors: active)` y sincronización multi-pestaña (`storage` + `matchMedia.change`). |
| **Tipografía fluida y movimiento accesible** | `tokens.css`, `tienda.css`, `perfil.css`, `editor-diseno.css` | Ya aplica `clamp()`, `text-wrap: balance` / `pretty`, `tabular-nums`, `100dvh`, `font-size: max(1rem, 1em)` en controles de perfil/calculadora y `@media (prefers-reduced-motion: no-preference)`. *(Nota: mantener sin `@view-transition` global según contrato de `FrontendDesignSystemYPerfilTest`.)* |
| **Cabecera y menús Popover + Anchor Positioning** | `templates/componentes/cabecera.html`, `static/js/core/navegacion.js` | Implementa `popover="auto"`, `position-area` con `@supports`, `commandfor`/`command`, `focusgroup`, `@starting-style`, `transition-behavior: allow-discrete`, `aria-current="page"` y fallbacks reales por *feature detection*. |
| **Diálogos nativos ya migrados** | `modal-checkout.html`, `mi-perfil.html` (`#deleteOverlay`), `modales-gestion.html` (`#tarifaDialog`) | Usan `<dialog closedby="any">`, `showModal()`, `autofocus` y fallback de clic fuera por coordenadas. Se toman como molde de referencia. |
| **Editor de Diseño interactivo** | `editor-diseno.html`, `editor-diseno.css` | Operable por teclado (flechas, `Shift`, `Inicio`, `[` `]`), región viva `#editorA11yStatus`, `<output>`, `@container editor-sidebar`, `safe-area-inset-bottom` y objetivos táctiles `44px` en `pointer: coarse`. |
| **Mapa del taller (OSM + Leaflet)** | `static/js/modulos/mapa-taller.js` | Carga diferida vía `IntersectionObserver`, `scrollWheelZoom: false`, DOM seguro sin `innerHTML` y tarjeta fallback estática. |
| **Cabeceras base de seguridad** | `SecurityConfig.java` | Ya sirve `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy` y `COOP: same-origin-allow-popups`. |

---

## 3. Mapa de Fases

```mermaid
flowchart LR
    F1["Fase 1: Bugs Críticos\nCarrito, Packs, Dark Mode y Auth"]
    F2["Fase 2: Teclado Admin,\nDiálogos Nativos y Confirmaciones"]
    F3["Fase 3: Toasts Top-Layer,\nFocus Visible y Ergonomía Táctil"]
    F4["Fase 4: Performance,\nImágenes AVIF/WebP y Carga"]
    F5["Fase 5: Seguridad SRI/CSP,\nLegacy-Scan JS y Bug UTC"]
    F6["Fase 6: Modularización Head,\nCopy y Limpieza de Deuda"]

    F1 --> F2 --> F3 --> F4 --> F5 --> F6
```

| Fase | Foco Principal | Riesgo | Impacto en Usuario |
| :---: | :--- | :---: | :---: |
| **1** | Bugs visuales (`/carrito`, `pack-status-pill`, `.flow-step`) y UX/autofill de Auth | Bajo | Muy Alto |
| **2** | Accesibilidad por teclado en `/admin`, migración completa a `<dialog>` y eliminación de `alert()`/`confirm()` | Medio | Muy Alto |
| **3** | Toasts en Top Layer (`popover="manual"`), `:focus-visible` sólido, targets táctiles 44px y a11y fina | Bajo | Alto |
| **4** | Compresión/formatos modernos de imágenes (~3,8 MB menos), diferir `leaflet.css`/`defer` scripts y skeleton en `/perfil` | Bajo | Muy Alto |
| **5** | SRI en 9 tags CDN, 0 hallazgos `legacy-scan` (`replaceChildren`, IME, `toSorted`), bug UTC en pagos y hardening CSP | Medio | Alto |
| **6** | Fragmento Thymeleaf `<head>` único, SEO meta description, copy/Bento `inicio.html` y limpieza de código huérfano | Bajo | Medio |

---

## 4. Detalle de Fases

---

### Fase 1 — Correcciones Visuales Críticas: Carrito, Packs PDF, Dark Mode y Flujo de Autenticación

**Objetivo:** Reparar los defectos visibles inmediatos y los bloqueos de UX en el flujo de compra e inicio de sesión.

#### Tareas técnicas
1. **Alineación CSS + eventos limpios en `/carrito`:**
   - En `static/js/carrito.js` y `static/css/carrito.css`: unificar clases de cantidad (`.qty-input` / `.qty-val`), precio unitario (`.cart-item-price-col`, `.cart-item-unit-label`) y botón eliminar (`.btn-delete-item` / `.cart-item-remove`).
   - Reemplazar los atributos `onclick="mzCart.updateQuantity(...)"` y `onclick="mzCart.removeFromCart(...)"` por delegación de eventos en `#cartItemsList` usando `data-action` y `data-item-id` (seguro frente a comillas y compatible con CSP).
   - Agregar `aria-label="Cantidad"` al input de cantidad y `aria-hidden="true"` al `<svg>` de eliminar.
   - En `templates/tienda/carrito.html`: corregir el enlace `"Ver prendas lisas y catálogo general"` para apuntar a `/catalogo-basicos` (o ajustar el copy al catálogo destino real).
2. **Tokens rotos en Admin Packs PDF:**
   - En `static/css/admin.css` (`.pack-status-pill.is-published` y `.is-draft`): reemplazar las variables inexistentes `--ok-soft`/`--ok`/`--warn-soft`/`--warn` por `--success-soft`/`--success`/`--warning-soft`/`--warning`.
3. **Consistencia Dark Mode automático del SO:**
   - En `static/css/tienda.css`: agregar soporte para `.flow-step` dentro de `@media (prefers-color-scheme: dark)` (con `:root:not(:has(> head > meta[name="color-scheme"][content="light"]))`) o centralizar los colores en tokens `light-dark()`.
4. **Flujo y autofill de Autenticación:**
   - En `templates/componentes/modal-autenticacion.html` y `static/js/modulos/autenticacion.js`:
     - Alternar `autocomplete="new-password"` en modo registro y `autocomplete="current-password"` en modo login sobre `#regPass`.
     - Configurar `autocomplete="username"` y `spellcheck="false"` en `#regEmail`.
     - Incorporar un botón accesible **Mostrar / ocultar contraseña** (`<button type="button" aria-pressed="false">`) dentro del grupo de contraseña.
     - Reemplazar `<a href="#" id="switchAuthMode">` inyectado por `innerHTML` por un `<button type="button" id="switchAuthMode">` estable en el DOM.
     - Agregar `aria-live="polite"` a `#registerMsg` y usar clases CSS (`.is-error` / `.is-ok`) en vez de `style.color` inline.
     - Conservar la ruta actual tras login/registro (no redirigir forzosamente a `/` cuando el usuario está en `/carrito`, `/catalogo-*` o `/perfil`; re-renderizar estado y actualizar checkout/perfil en sitio).
   - En `templates/componentes/modal-checkout.html` y `static/js/modulos/carrito-estado.js`: cambiar el link `"iniciar sesión"` dentro de `#mpLoginNotice` por un botón que cierre/pause el checkout y abra `#registerOverlay` en modo login, devolviendo al usuario a `/carrito` autenticado.

#### Pruebas automatizadas (TDD / AAA)
- Agregar casos en una nueva suite `FrontendModernizacionFase1Test` (o extender `FrontendDesignSystemYPerfilTest`):
  - Verificar que `carrito.js` no emite `onclick=` inline y que todas las clases emitidas existen en `carrito.css`.
  - Verificar que `admin.css` no referencia `--ok`, `--ok-soft`, `--warn`, `--warn-soft`.
  - Validar en Node.js el helper de cambio de modo de `autenticacion.js` (`new-password` vs `current-password`).
  - Ejecutar `.\mvnw.cmd test "-Dtest=ViewRenderingTest,FrontendDesignSystemYPerfilTest,FrontendModernizacionFase1Test"`.

#### Qué podrás probar manualmente al terminar la Fase 1
- Entrar a `http://localhost:8080/carrito` con 1+ productos: verificar que el selector de cantidad (`- 1 +`), la etiqueta `por unidad` y el botón de papelera se ven bien alineados en modo claro y oscuro, y funcionan sin errores de consola.
- Desde `/carrito` sin sesión, abrir **Finalizar pedido**, elegir **Mercado Pago** y hacer clic en **iniciar sesión**: comprobar que abre el modal ahí mismo, que el botón **Mostrar contraseña** funciona, que al cambiar a *Creá tu cuenta* el input cambia a `autocomplete="new-password"` y que tras iniciar sesión permaneces en `/carrito` sin ser expulsado a `/`.
- En `http://localhost:8080/` con el SO en modo oscuro (sin tocar el toggle), bajar a *"Del boceto a tus manos en 3 pasos"* y verificar contraste correcto de las 3 tarjetas `.flow-step`.
- En `http://localhost:8080/admin` → **Packs PDFs**, verificar que las píldoras *Publicado* y *Borrador* muestran sus colores verde/ámbar correctamente.

---

### Fase 2 — Accesibilidad de Teclado en Admin, Diálogos Nativos (`<dialog>`) y Confirmaciones

**Objetivo:** Eliminar barreras de teclado en `/admin`, estandarizar todos los modales sobre `<dialog closedby="any">` y reemplazar los `alert()`/`confirm()` nativos del navegador.

#### Tareas técnicas
1. **Accesibilidad de teclado en controles y tablas Admin:**
   - En `templates/admin/secciones/pedidos.html` y `static/js/pedidos.js`: convertir los 7 `<div class="pill">` de `#pedidosFilters` en `<button type="button" class="pill" aria-pressed="...">` y sincronizar `aria-pressed` al filtrar.
   - En `templates/admin/secciones/tarifas.html` y `static/js/tarifas.js`: añadir y sincronizar `aria-pressed` en los filtros de técnica.
   - En `static/js/pedidos.js` y `static/js/clientes.js`: hacer las filas operables por teclado (`tabindex="0"` + `Enter`/`Space` o botón semántico en la celda principal) manteniendo el clic en toda la fila.
2. **Migración unificada a `<dialog closedby="any">`:**
   - Crear un utilitario reutilizable para fallback de `closedby="any"` (`pointerdown`/`pointerup` fuera del rectángulo) compartido entre Tienda y Admin.
   - Migrar a `<dialog closedby="any">` conservando exactamente los IDs existentes:
     - Tienda: `#registerOverlay` (`modal-autenticacion.html`), `#productOverlay` (`modal-detalle-producto.html`).
     - Admin: `#addInsumoOverlay`, `#addClienteOverlay`, `#addPedidoOverlay`, `#addPackPdfOverlay` (`modales-gestion.html`) y `#lightboxOverlay` (`paneles-detalle.html`, evitando `src=""` inicial).
   - Añadir `overflow: hidden; overscroll-behavior: contain;` a `dialog::backdrop` en `carrito.css`, `tienda.css` y `admin.css` para bloquear el *scroll chaining* sobre el fondo.
   - En los 4 drawers de detalle (`clientDrawer`, `pedidoDrawer`, `insumoDrawer`, `packPdfDrawer` en `paneles-detalle.html` + JS): agregar `role="dialog"`, `aria-modal="true"`, cierre con `Escape`, gestión de `inert` en `.app`, foco inicial al abrir y retorno del foco al elemento invocador al cerrar.
   - En `static/js/core/navegacion.js`: agregar cierre por `Escape` y clic fuera para el menú hamburguesa móvil (`#mainNav`).
3. **Diálogo nativo de confirmación y alertas no bloqueantes en Admin / Editor:**
   - Incorporar `<dialog id="adminConfirmDialog" class="admin-native-dialog">` en `modales-gestion.html` con `window.confirmarAccionAdmin({ titulo, mensaje, textoConfirmar, peligro })` (`autofocus` siempre en **Cancelar** para acciones destructivas) y un helper `window.mostrarAvisoAdmin(mensaje, tipo)`.
   - Reemplazar todos los `window.confirm(...)` y `alert(...)` de `clientes.js`, `dashboard.js`, `packs-pdf.js`, `pagos.js`, `pedidos.js` y `stock.js`.
   - En `editor-diseno.html` / `editor-diseno.js`: reemplazar `window.confirm('Tenés cambios sin guardar...')` por un `<dialog>` nativo de confirmación al salir.

#### Pruebas automatizadas (TDD / AAA)
- Verificar por MockMvc que `pedidos.html` usa `<button` en `#pedidosFilters` con `aria-pressed`, que `modal-autenticacion.html`, `modal-detalle-producto.html` y los 4 modales de `modales-gestion.html` renderizan `<dialog`, y que `carrito.css`/`admin.css` declaran `overflow: hidden` + `overscroll-behavior: contain` en `::backdrop`.
- Verificar que ningún archivo JS en `static/js/` llama a `alert(` o `window.confirm(`.
- Ejecutar suite completa de vistas + nuevos tests de Fase 2.

#### Qué podrás probar manualmente al terminar la Fase 2
- En `http://localhost:8080/admin`: navegar solo con `Tab`, `Shift+Tab`, `Enter`, `Espacio` y `Esc`:
  - Filtrar pedidos por estado usando únicamente el teclado.
  - Abrir el detalle de un pedido y de un cliente con `Enter` y cerrarlos con `Esc` (verificando que el foco vuelve a la fila).
  - Abrir cualquier modal (*Agregar producto*, *Nuevo cliente*, *Nuevo pedido*, *Agregar Pack PDF*, *Lightbox de foto*) y cerrarlo con `Esc` o clic fuera del cuadro.
  - Probar una acción destructiva (ej. *Eliminar* o *Cancelar pedido*) y comprobar que aparece el `<dialog>` estilizado con foco inicial en **Cancelar** (sin popups nativos del navegador).
- En la Tienda (`/` y `/catalogo-personalizado`): abrir el modal de **Iniciar sesión** y el **Detalle de producto**, comprobar foco atrapado dentro del diálogo, cierre por `Esc`/clic fuera y que el fondo no scrollea al girar la rueda sobre el backdrop.
- En vista móvil (<980 px), abrir el menú hamburguesa y comprobar que cierra al pulsar `Esc` o tocar fuera.

---

### Fase 3 — Toasts en Top Layer (`popover="manual"`), Foco Visible y Ergonomía Táctil

**Objetivo:** Garantizar que los toasts nunca queden ocultos detrás de `<dialog>`, recuperar anillos de foco de alto contraste y mejorar la usabilidad móvil y de lectores de pantalla.

#### Tareas técnicas
1. **Sistema de Toasts en Top Layer (`popover="manual"`):**
   - Actualizar `templates/componentes/notificacion-toast.html`, `static/js/core/utilidades.js` y `static/css/tienda.css`:
     - Envolver las notificaciones en una región accesible (`role="region" aria-label="Notificaciones"`), usando `popover="manual"` (con *feature detection* `Object.hasOwn(HTMLElement.prototype, 'popover')` y fallback de clase).
     - Agregar botón explícito de cierre (`popovertargetaction="hide"`) accesible por teclado, pausar el temporizador si el usuario enfoca o pasa el cursor sobre el toast, y animar entrada/salida con `@starting-style` + `transition-behavior: allow-discrete` (respetando `prefers-reduced-motion`).
     - En modales abiertos, priorizar los mensajes inline (`#orderMsg`, `#registerMsg`, `#tarifaFormError`) y no ocultar feedback detrás del `::backdrop`.
   - En `modales-gestion.html` y `pagos.html`: agregar `role="status" aria-live="polite"` a `insumoToast`, `clienteToast`, `pedidoToast` y `pagoToast`.
2. **Anillos de foco `:focus-visible` de alto contraste:**
   - En `tienda.css`, `carrito.css` y `admin.css`: reemplazar las reglas `:focus` con `outline` al 24% por `:focus-visible` sólido (`outline: 2px solid var(--color-primary); outline-offset: 2px;`), evitando que el clic de ratón muestre bordes innecesarios y asegurando contraste ≥3:1 en teclado.
3. **Ergonomía táctil y accesibilidad fina en HTML:**
   - Añadir bloques `@media (pointer: coarse)` en `tienda.css`, `carrito.css`, `perfil.css` y `admin.css` para asegurar objetivos táctiles mínimos de `44×44 px` en controles pequeños (`.qty-btn`, `.modal-close`, `.drawer-close`, `.icon-btn`, `.calc-dtf-remove-btn`, `.foto-remove`, `.btn-var-del-foto`, `.talle-pill__remove`).
   - Agregar *skip link* (`<a href="#top" class="visually-hidden skip-link">Saltar al contenido principal</a>`) en `cabecera.html` (con estilos visibles al recibir foco en `tienda.css`, igual que en `/admin`).
   - Corregir `<label for="...">` duplicados en `modales-gestion.html` (`#insPublicar`, `#packPublicar`) y `paneles-detalle.html` (`#insumoPublicarToggle`, `#packPdfPublicarToggle`) convirtiendo el encabezado del grupo en `<span class="field-group-label">`, y corregir `<label>` sin `for` en `modales-gestion.html:389`.
   - En `cabecera.html` y `carrito-estado.js`: actualizar el nombre accesible de `#cartBtn` dinámicamente (ej. `Carrito, 3 artículos` en lugar de `aria-label="Carrito"` estático) y añadir `aria-controls="mainNav"` a `#navToggle`.
   - Unificar íconos de cierre `✕` por `<i data-lucide="x" aria-hidden="true"></i>` en `modal-checkout.html`, `modal-detalle-producto.html`, `modales-gestion.html` y `pagos.html`.

#### Pruebas automatizadas (TDD / AAA)
- Verificar `popover="manual"` y `role="region"` en `notificacion-toast.html`, skip link en páginas públicas, ausencia de `<label for="...">` duplicados por ID, `aria-controls="mainNav"` en `#navToggle` y ausencia de `:focus { ... 24% }` degradando `:focus-visible`.

#### Qué podrás probar manualmente al terminar la Fase 3
- Abrir la tienda y presionar `Tab` al cargar la página: debe aparecer el botón **"Saltar al contenido principal"** arriba a la izquierda.
- En `/carrito`, `/catalogo-personalizado` y `/admin`: tabular por inputs y botones comprobando que el anillo de foco se ve nítido (contraste alto) con teclado y discreto con ratón.
- Disparar un toast (ej. agregar producto, cerrar sesión o copiar dato) y comprobar que se puede cerrar con su botón `×`, que no desaparece si el foco/mouse está encima y que aparece siempre por encima de cualquier capa.
- En modo dispositivo móvil (DevTools `pointer: coarse` / emulación táctil), verificar que los botones `+`/`-` del carrito, cerrar modal y quitar imagen tienen tamaño cómodo (`≥ 44px`).

---

### Fase 4 — Rendimiento, Optimización de Imágenes (LCP/CLS) y Carga No Bloqueante

**Objetivo:** Reducir en >75% el peso de imágenes en Home y Editor, eliminar CSS/JS bloqueantes y evitar pantallas en blanco en `/perfil`.

#### Tareas técnicas
1. **Optimización de imágenes y entrega responsive (`<picture>`):**
   - Generar variantes WebP (y AVIF si hay herramienta disponible en el entorno, manteniendo fallback JPEG optimizado) y redimensionar:
     - `listos.jpg` (`2,84 MB`, `1536×2752`) → recortada/optimizada para tarjeta horizontal (`~800w` y `~1400w`, `<150 KB`).
     - `mockups/mug_isolated_on_background.jpg` (`1,01 MB`, `4667×4096`) → redimensionada a `1200×1053` (`<120 KB`) + actualizar referencia manteniendo fallback compatible con `editor-escalas.js`.
     - `mockups/remera.jpg`, `remera_espalda.jpg`, `taza.jpg` → compresión optimizada manteniendo nitidez para el canvas (`1024×1024`, `<120 KB` c/u).
     - `personalizar.jpg` (`1000×1778`) y `basicos.jpg` / `basicos-tazas.jpg` → versiones WebP responsive (`480w`, `800w`) servidas con `<picture>` + `srcset` + `sizes` en `inicio.html` (`fetchpriority="high"` solo en LCP del hero; `loading="lazy"` + `decoding="async"` debajo del pliegue).
     - `logo-mz.jpg` (`520×540`) → generar versión dedicada `logo-mz-96.webp` / `96×96` para la cabecera `38×38` (retiene nitidez 2x en pantallas Retina con <4 KB).
2. **Desbloqueo del Critical Rendering Path:**
   - En `inicio.html`: diferir `leaflet.css` usando `<link rel="preload" as="style">` + activación no bloqueante (o carga desde `mapa-taller.js` conservando el `<link>` esperado por `FrontendDesignSystemYPerfilTest` en `<noscript>`/`preload` — se validará contra `UI-HOME-03`).
   - Agregar `defer` a los `<script>` locales en `inicio.html`, `catalogo.html`, `carrito.html`, `mi-perfil.html`, `editor-diseno.html` (incluyendo `fabric.min.js`) y `panel-gestion.html`, preservando estrictamente su orden secuencial de ejecución (garantizado por la especificación HTML para `defer`).
   - Verificar que el snippet anti-FOUC del tema en `<head>` sigue corriendo antes del primer paint sin parpadeo blanco.
3. **Skeleton de carga inicial en `/perfil`:**
   - En `templates/tienda/mi-perfil.html` y `static/css/perfil.css`: renderizar un esqueleto ligero (hero + 3 KPI placeholders) dentro de `<main id="perfilRoot">` para evitar salto de layout (CLS) mientras `perfil.js` hidrata la sesión.

#### Pruebas automatizadas (TDD / AAA)
- Test de presupuesto de peso de imágenes en `static/img/` (asegurar que ninguna imagen estática supere 300 KB) y verificación de `defer`, `<picture>` y skeleton en `/perfil`.
- Ejecutar `.\mvnw.cmd test "-Dtest=ViewRenderingTest,FrontendDesignSystemYPerfilTest,EditorDisenoGelatoM10Test,EditorDisenoGelatoM11Test,EditorDisenoGelatoM13Test"`.

#### Qué podrás probar manualmente al terminar la Fase 4
- Abrir `http://localhost:8080/` con DevTools → pestaña **Network** (caché deshabilitada): comprobar que el peso total de imágenes bajó drásticamente (de >3,1 MB a <400 KB), que se sirven `.webp`/`.avif` y que `leaflet.css` no bloquea el primer render.
- Abrir `http://localhost:8080/editor` con una taza y una remera: verificar que los mockups cargan instantáneamente y mantienen la escala real en centímetros intacta.
- Abrir `http://localhost:8080/perfil` con throttling *Slow 3G* en DevTools: verificar que aparece el skeleton estable en vez de una pantalla vacía antes de cargar los datos.
- Correr una auditoría rápida de **Lighthouse** en `/` y comprobar la mejora de **LCP** y **CLS**.

---

### Fase 5 — Seguridad Frontend (SRI / CSP), Limpieza `legacy-scan` JS y Bug de Fecha UTC

**Objetivo:** Dejar en 0 los hallazgos aplicables de `modern-web-guidance legacy-scan`, proteger las dependencias CDN con SRI y corregir el bug horario de pagos.

#### Tareas técnicas
1. **Subresource Integrity (SRI) en los 9 tags CDN versionados:**
   - Calcular digest `sha384-...` real de cada versión exacta:
     - `https://unpkg.com/lucide@0.469.0/dist/umd/lucide.min.js` (6 plantillas)
     - `https://cdnjs.cloudflare.com/ajax/libs/fabric.js/5.3.1/fabric.min.js` (`editor-diseno.html`)
     - `https://unpkg.com/leaflet@1.9.4/dist/leaflet.css` y `leaflet.js` (`inicio.html`)
   - Añadir `integrity="sha384-..."`, `crossorigin="anonymous"` y `referrerpolicy="no-referrer"` en los 9 tags.
2. **Resolución de todos los hallazgos JS de `legacy-scan`:**
   - Reemplazar los **22 `.innerHTML = ''`** en `calculadora-admin.js`, `clientes.js`, `editor-diseno.js`, `carrito-estado.js`, `catalogo.js`, `detalle-producto.js`, `packs-pdf.js`, `pagos.js`, `pedidos.js`, `stock.js` y `tarifas.js` por `.replaceChildren()`.
   - Añadir guarda IME `if (e.isComposing || e.keyCode === 229) return;` en los 2 handlers `Enter` de `stock.js` (líneas 744 y 756).
   - Reemplazar `lista.slice().sort(...)` por `lista.toSorted(...)` en `calculadora-admin.js` (línea 278).
3. **Corrección del bug de fecha UTC en Registro de Pagos:**
   - En `static/js/dashboard.js:538`: reemplazar `new Date().toISOString().slice(0, 10)` por un helper `obtenerFechaLocalIso()` que use año/mes/día local (`getFullYear()`, `getMonth() + 1`, `getDate()`), testeado en Node.js con horarios posteriores a las 21:00 UTC-3.
4. **Hardening de scripts inline y CSP gradual:**
   - Extraer el bloque `<script>` inline de `cabecera.html` (pre-ocultado del botón login) a un pequeño script inicial síncrono externo (`js/core/boot-ui.js`, que combine anti-FOUC de tema + estado inicial de chip de sesión), eliminando scripts inline repetidos en todas las vistas.
   - En `SecurityConfig.java`: ampliar `Content-Security-Policy` con `object-src 'none'; base-uri 'none'; frame-ancestors 'none'` y evaluar agregar `Content-Security-Policy-Report-Only` (o `script-src` estricto sin romper Mercado Pago / Leaflet / Fabric / DevTools), además de documentar HSTS para perfil `prod`.

#### Pruebas automatizadas (TDD / AAA)
- Ejecutar `npx.cmd -y modern-web-guidance@latest legacy-scan src/main/resources --json` y verificar **0 hallazgos** en archivos activos.
- Test en Node.js para `obtenerFechaLocalIso()` y guarda IME de `stock.js`.
- Ejecutar `.\mvnw.cmd test "-Dtest=SecurityAccessTest,ProductionHardeningTest,ViewRenderingTest,FrontendDesignSystemYPerfilTest"`.

#### Qué podrás probar manualmente al terminar la Fase 5
- Abrir **DevTools → Consola** y **Issues** en `/`, `/catalogo-personalizado`, `/editor`, `/carrito`, `/perfil` y `/admin`: confirmar que Lucide, Leaflet y Fabric.js cargan sin errores de SRI/CORS y sin violaciones CSP.
- En `/admin` → **Registro de pagos**, comprobar que el campo **Fecha** muestra la fecha local real de Argentina incluso después de las 21:00 hs.
- En `/admin` → **Productos → Agregar producto**, añadir variantes y talles presionando `Enter` confirmando que funciona normalmente.
- En `/admin` → **Calculadora de costos (DTF)**, alternar Frente/Espalda y validar el orden correcto con `toSorted()`.

---

### Fase 6 — Modularización Thymeleaf, Pulido Editorial y Limpieza de Deuda Técnica

**Objetivo:** Reducir duplicación de plantillas, pulir el SEO y copy de la Home y retirar código muerto del panel admin.

#### Tareas técnicas
1. **Fragmento compartido de `<head>` y SEO básico:**
   - Crear `templates/componentes/head-comun.html` con el fragmento reutilizable que incluya `<meta charset>`, `<meta name="viewport">`, `<meta name="description">`, `<meta name="color-scheme">`, `boot-ui.js`, preconnect/Google Fonts, `tokens.css` y favicon.
   - Adoptarlo en las 6 páginas (`inicio.html`, `catalogo.html`, `carrito.html`, `editor-diseno.html`, `mi-perfil.html`, `panel-gestion.html`), agregando `<meta name="description">` único y descriptivo en cada vista pública.
2. **Pulido de `inicio.html`, semántica `<search>` y limpieza de estilos inline:**
   - En `inicio.html`: eliminar `<div class="techniques-grid"></div>` vacío y corregir el typo `"para usar estampar"` → `"para estampar"`. Revisar con el usuario si reemplazar las imágenes repetidas entre Hero y Bento Grid o diferenciar la composición visual del Bento.
   - Reemplazar `style="display:none;"` y estilos inline en `pagos.html`, `pedidos.html` y `barra-lateral.html` por atributo `hidden` y clases utilitarias en `admin.css`.
   - Adoptar `<search class="search-box">` consistentemente en `pedidos.html`, `stock.html` y `clientes.html` (igualando `packs-pdf.html`).
3. **Limpieza de código huérfano (previa confirmación puntual):**
   - Remover referencias muertas en `dashboard.js` (`titles.reportes`, `renderReportChart`, `renderFinanzas`, `renderRanking`, `wireFotoPreview('pedFotoDiseno', ...)`).
   - Confirmar si conservar o eliminar `templates/admin/secciones/reportes.html` y `static/js/reportes.js` (y sus estilos exclusivos en `admin.css`), validando que ningún test backend (`ReporteControllerTest`) se vea afectado.

#### Pruebas automatizadas (TDD / AAA)
- Verificar `<meta name="description">` en todas las vistas públicas, ausencia de `techniques-grid` vacío y typo en `inicio.html`, uso de `<search>` en las 4 barras de búsqueda de `/admin`.
- Ejecutar la **suite completa de Maven**: `.\mvnw.cmd test` (0 fallos).

#### Qué podrás probar manualmente al terminar la Fase 6
- Recorrer todas las vistas (`/`, `/catalogo-personalizado`, `/catalogo-basicos`, `/catalogo-tazas`, `/catalogo-disenos-listos`, `/editor`, `/carrito`, `/perfil`, `/admin`) en modo claro y modo oscuro, desktop y móvil.
- Inspeccionar `<head>` en DevTools verificando `<meta name="description">`, títulos únicos y carga limpia sin duplicaciones ni warnings en consola.

---

## 5. Registro de Progreso

| Fase | Estado | Confirmación Usuario | Pruebas Automatizadas |
| :---: | :--- | :---: | :---: |
| **Fase 1** | Completada (+ Opción 1 contraseña LibreWolf y ajuste texto checkout) | Confirmada por usuario | 6/6 PASS (`FrontendModernizacionFase1Test`) |
| **Fase 2** | Completada | Confirmada por usuario | 110/110 PASS (`FrontendModernizacionFase2Test` + regresión) |
| **Fase 3** | Completada | Confirmada por usuario | 124/124 PASS (`FrontendModernizacionFase3Test` + regresión) |
| **Fase 4** | Completada | Confirmada por usuario | 150/150 PASS (`FrontendModernizacionFase4Test` + regresión) |
| **Fase 5** | Completada (SRI, `0 legacy-scan`, fecha local, `boot-ui.js`, CSP estricto) | Autorizada en lote final | 14/14 PASS (`FrontendModernizacionFase5Test`) + `0` hallazgos `legacy-scan` |
| **Fase 6** | Completada (`head-comun.html`, SEO, `<search>`, sin `style` inline, limpieza `dashboard.js` + baja de `reportes.html`/`reportes.js` y su CSS muerto) | Confirmada por usuario | 624/624 PASS (suite completa Maven + `FrontendModernizacionFase6Test`) |
