# Roadmap Vivo de Implementación Modular — MZ Sublimaciones v3.1

Este documento registra el plan de implementación **módulo por módulo** hacia el MVP estable de producción v3.1, aplicando estrictamente [`AGENTS.md`](../AGENTS.md) y el ciclo dual de la skill `atdd-tdd-aaa-specialist` (**ATDD $\rightarrow$ STOP GATE $\rightarrow$ TDD RED $\rightarrow$ TDD GREEN $\rightarrow$ TDD REFACTOR $\rightarrow$ Walkthrough**).

> **Regla de Control:** Ningún módulo pasa a código fuente en `src/` sin contar primero con su carpeta `docs/requirements/<module-slug>/` (`requirement.md`, `atdd.md`, `implementation-plan.md`) y aprobación explícita del usuario.

---

## 1. Tablero de Progreso Global

| Orden | ID | Módulo | Carpeta ATDD (`docs/requirements/...`) | RF / CU Cubiertos | Dependencias | Estado | Tests | Commit |
| :---: | :---: | :--- | :--- | :--- | :---: | :---: | :---: | :---: |
| 1 | `M01` | Fundación, Seguridad RBAC, Flyway & Object Storage | `v3-01-fundacion-seguridad-storage` | `RNF01`, `RNF04`, `RF01` (base) | — | ✅ Completado | `47/47 M01 (152/152 total)` | `refactor/mvp-v3` |
| 2 | `M02` | Insumos Base, Tarifas Oficiales, Catálogo & Consumibles | `v3-02-insumos-tarifas-catalogo` | `RF02`, `RF11` (base) | `M01` | ✅ Completado | `70/70 M02 (198/198 total)` | `refactor/mvp-v3` |
| 3 | `M03` | Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización | `v3-03-motor-precios-carrito-personalizacion` | `RF03`, `RF04`, `CU01` (parcial) | `M01`, `M02` | ✅ Completado | `105/105 M03 (255/255 total)` | `refactor/mvp-v3` |
| 4 | `M04` | Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR | `v3-04-packs-digitales-descarga-segura` | `RF06`, `RF07`, `CU02`, `CU03` | `M01`, `M02` | ✅ Completado | `86/86 M04 (291/291 total)` | `refactor/mvp-v3` |
| 5 | `M05` | Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir" | `v3-05-checkout-mercadopago-webhooks` | `RF05`, `RF11`, `RNF03`, `CU01` | `M01`–`M04` | ✅ Completado | `96/96 M05 (327/327 total)` | `refactor/mvp-v3` |
| 6 | `M06` | Pedidos Presenciales (Mostrador) & Caja de Saldos | `v3-06-pedidos-presenciales-caja` | `RF08`, `RF10`, `CU04`, `CU06` | `M03`, `M05` | ✅ Completado | `101/101 M06 (361/361 total)` | `refactor/mvp-v3` |
| 7 | `M07` | Gestión de Taller & Máquina de Estados Operativos | `v3-07-gestion-taller-maquina-estados` | `RF09`, `RF10`, `RF11`, `CU05` | `M05`, `M06` | ✅ Completado | `102/102 M07 (390/390 total)` | `refactor/mvp-v3` |
| 8 | `M08` | Notificaciones Email `@Async`, Reportes Financieros & Dashboard | `v3-08-notificaciones-reportes-dashboard` | `RF12`, `RF11` (alertas) | `M05`–`M07` | ✅ Completado | `111/111 M08 (417/417 total)` | `refactor/mvp-v3` |
| 9 | `M09` | Pulido UX/UI Integral, Responsive Bootstrap 5 & Hardening Producción | `v3-09-pulido-ux-ui-hardening-produccion` | `RNF02`, End-to-End MVP | `M01`–`M08` | ✅ Completado | `120/120 M09 (438/438 total)` | `refactor/mvp-v3` |
| 10 | `M10` | Editor Gelato: Motor Canvas, Escalas Bloqueadas por Tarifa & Rotación | `v3-10-editor-gelato-motor-canvas-escalas` | Gelato v3.2 (`CA-01`–`CA-06`) | `M02`, `M03`, `M09` | ✅ Completado | `16/16 M10 (455/455 total)` | `refactor/mvp-v3` |
| 11 | `M11` | Flujo Catálogo $\rightarrow$ Editor Gelato $\rightarrow$ Catálogo / Carrito & Cantidades `+`/`-` | `v3-11-flujo-catalogo-editor-carrito` | Gelato v3.2 (Flujo & Carrito) | `M10` | ✅ Completado | `14/14 M11 (470/470 total)` | `refactor/mvp-v3` |
| 12 | `M12` | Persistencia Geometría de Estampa (`V6`) & Integración Cola de Taller | `v3-12-persistencia-posicion-taller-v6` | Gelato v3.2 (Taller `M07`) | `M11` | ✅ Completado | `14/14 M12 (484/484 total)` | `refactor/mvp-v3` |
| 13 | `M13` | Accesibilidad Táctil/Teclado & Regresión Integral Editor Gelato v3.2 | `v3-13-verificacion-e2e-responsive-editor` | Gelato v3.2 (Cierre QA) | `M10`–`M12` | ✅ Completado | `12/12 M13 (496/496 total)` | `refactor/mvp-v3` |

**Leyenda de Estados:** `⬜ Pendiente` | `📝 En ATDD (Esperando Aprobación)` | `🔄 En TDD (Red/Green/Refactor)` | `✅ Completado`

---

## 2. Alcance y Criterios de Cierre por Módulo

### `M01` — Fundación, Seguridad RBAC, Flyway & Object Storage (`v3-01-fundacion-seguridad-storage`)
* **Alcance:**
  * Externalización de todos los secretos a variables de entorno y separación de perfiles (`dev`, `test`, `prod`).
  * Incorporación de Flyway + migración base segura y `ddl-auto=validate` en `prod`.
  * Puerto `ObjectStorageService` con `LocalObjectStorageService` (`dev`/`test`) y `S3ObjectStorageService` (`prod`, AWS SDK v2 S3) con soporte streaming y prefijos `public/` y `private/`.
  * RBAC estricto de **3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`)**, removiendo el rol `CAJERO` heredado de `Rol.java`, `DataSeeder` y `SecurityConfig` (asignando mostrador/caja al `EMPLEADO` sin acceso a costos/ganancias). Autenticación dual JWT + Cookie `HttpOnly`, registro completo de cliente (`nombre`, `apellido`, `telefono`, `email`, `direccion`) y vínculo `Cliente.usuario_id` para control anti-IDOR.
* **Criterio de Cierre (DoD):** ATDD aprobado, tests AAA en verde (`SecurityAccessTest`, `ObjectStorageServiceTest`, `AuthControllerTest`), cero secretos en `application.properties` y actualización de este roadmap.

### `M02` — Insumos Base, Tarifas Oficiales, Catálogo & Consumibles (`v3-02-insumos-tarifas-catalogo`)
* **Alcance:**
  * Entidades `InsumoBase`, `MovimientoStock`, `TarifaEstampado` y actualización de `Producto` (`FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`, `BigDecimal`).
  * `DataSeeder` idempotente con las matrices oficiales **3.4 A (Sublimación)** y **3.4 B (DTF)** exactas en `BigDecimal`.
  * CRUD `ADMIN` para `InsumoBase`, `TarifaEstampado` y `Producto` (subiendo fotos de portada a `public/` de `ObjectStorageService` en lugar de Base64).
  * Baja manual de consumibles (`EMPLEADO`/`ADMIN`) con registro en `MovimientoStock` y alertas `stock_actual <= stock_minimo`.
  * Catálogo público filtrable por categoría y tipo (`RF02`).
* **Criterio de Cierre (DoD):** Seed exacto verificado por tests, CRUD y catálogo en verde con AAA.

### `M03` — Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización (`v3-03-motor-precios-carrito-personalizacion`)
* **Alcance:**
  * Servicio `PricingEngineService` en `BigDecimal`: cálculo de $Q_{\text{sub}}$ acumulando únicamente `TEXTIL_SUBLIMACION` (tramos 1-4, 5-9, 10+), precios fijos DTF (incluyendo `Pedido mínimo 1m`), precios fijos de `TAZA`/`FISICO_LISO` y `DIGITAL_PACK`, devolviendo también `costo_unitario_aplicado`.
  * Endpoint público de cotización de carrito (`POST /api/publico/carrito/cotizar`) compartido por tienda web y mostrador.
  * Subida de archivos de diseño (`JPG`/`PNG`/`PDF`) a `private/disenos-clientes/` soportando 1 cara (`UNICA`) o 2 caras (`FRENTE` + `ESPALDA`).
  * UI configurador guiado y barra dinámica de progreso de tramos en carrito sin Base64 en `localStorage`.
* **Criterio de Cierre (DoD):** Tests parametrizados cubriendo todas las filas de las tablas 3.4 A y 3.4 B + casos límite de carrito mixto.

### `M04` — Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR (`v3-04-packs-digitales-descarga-segura`)
* **Alcance:**
  * CRUD exclusivo `ADMIN` para `DIGITAL_PACK` con subida streaming de archivos comprimidos `.rar`/`.zip`/`.pdf` a `private/packs-digitales/` y portada a `public/portadas/`, con `precio_fijo` libre.
  * Endpoint protegido `GET /cliente/packs/descargar/{detalleId}` validando sesión autenticada, propiedad (`Pedido.cliente.usuario.id == principal.id`) y `DetallePedido.descarga_habilitada == true` (`saldo_pendiente == 0.00`), sirviendo por streaming.
  * Sección `"Mis Descargas"` en `/perfil`, mostrando estado `SENADO` (con botón directo para abonar el 50% restante vía Mercado Pago) o botón de descarga en 1 clic al completar el 100%.
* **Criterio de Cierre (DoD):** Tests de seguridad anti-IDOR (`403`/`404`), bloqueo mientras `saldo_pendiente > 0` (`409`), desbloqueo tras saldar y descarga streaming exitosa en verde.

### `M05` — Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir" (`v3-05-checkout-mercadopago-webhooks`)
* **Alcance:**
  * Entidades `Pedido`, `DetallePedido`, `DetallePedidoArchivo` y `Pago` en `BigDecimal` con `mp_payment_id` `UNIQUE`.
  * Checkout Web Mercado Pago Checkout Pro con elección libre de **Seña 50% o Total 100%** en todas las modalidades (físicos, digitales y mixtos), más generación de preferencia MP para cobrar `SALDO_RESTANTE` desde `"Mis Pedidos"`.
  * Webhook `/api/publico/mercadopago/webhook` con validación HMAC-SHA256, consulta a API MP, bloqueo pesimista `PESSIMISTIC_WRITE`, idempotencia por `mp_payment_id`, habilitación de descargas digitales cuando `saldo_pendiente == 0.00` y descuento de `InsumoBase` permitiendo stock negativo (`requiere_reposicion = true`, `MovimientoStock`).
* **Criterio de Cierre (DoD):** Tests de concurrencia/idempotencia, pago 50%/100% universal + saldo restante, y stock negativo "A Producir" en verde.

### `M06` — Pedidos Presenciales (Mostrador) & Caja de Saldos (`v3-06-pedidos-presenciales-caja`)
* **Alcance:**
  * Creación rápida de pedidos `PRESENCIAL` por `ADMIN` o `EMPLEADO` usando `PricingEngineService`, registro de pago inicial (50% o 100%, `EFECTIVO`/`MERCADO_PAGO`), descuento de stock y paso a `CONFIRMADO` (o `SENADO`/`PAGADO_DISPONIBLE`).
  * Cobro de `SALDO_RESTANTE` en Caja por `ADMIN` o `EMPLEADO` con `PESSIMISTIC_WRITE`, trazabilidad de `registrado_por_id`, recálculo exacto de `monto_pagado` / `saldo_pendiente`, ocultando costos y ganancias al `EMPLEADO` y habilitando descarga/entrega al llegar a `saldo_pendiente == 0.00`.
* **Criterio de Cierre (DoD):** Tests AAA de mostrador, validaciones de seña $\ge 50\%$ / no sobrepago, ocultamiento de costos al `EMPLEADO` y caja en verde.

### `M07` — Gestión de Taller & Máquina de Estados Operativos (`v3-07-gestion-taller-maquina-estados`)
* **Alcance:**
  * Cola de taller filtrable por estado y alerta `"A Producir"` (`requiere_reposicion`), vista de detalle con archivos `UNICA`/`FRENTE`/`ESPALDA` y descarga directa desde `ObjectStorageService`.
  * Transiciones estrictas (`CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO`) y bloqueo inquebrantable de `ENTREGADO` si `saldo_pendiente > 0.00`.
  * Cancelación con restitución automática de `InsumoBase` y registro en `MovimientoStock(CANCELACION)` si el pedido ya había descontado stock.
* **Criterio de Cierre (DoD):** Tests parametrizados de transiciones válidas/inválidas, bloqueo por saldo pendiente y restitución de stock en verde.

### `M08` — Notificaciones Email `@Async`, Reportes Financieros & Dashboard (`v3-08-notificaciones-reportes-dashboard`)
* **Alcance:**
  * Integración de `spring-boot-starter-mail` (`JavaMailSender`) + `@Async` + entidad `NotificacionEmail` al acreditar pago y al pasar pedido a `TERMINADO`, garantizando que un error SMTP nunca haga rollback de caja o taller.
  * Dashboard y reportes `ADMIN` usando `total`, `costo_total` y **ganancia neta real (`total - costo_total`)** desde los snapshots de `DetallePedido`, desglose por técnica/canal/método de pago y centro unificado de alertas de stock negativo/bajo mínimo.
* **Criterio de Cierre (DoD):** Tests de tolerancia a fallos SMTP, precisión contable en reportes y restricción `403` a `EMPLEADO` y `CLIENTE` en verde.

### `M09` — Pulido UX/UI Integral, Responsive Bootstrap 5 & Hardening Producción (`v3-09-pulido-ux-ui-hardening-produccion`)
* **Alcance:**
  * Revisión visual y responsive (`RNF02`) en escritorio y móvil de tienda pública, configurador, carrito, checkout, perfil/descargas y panel interno.
  * Verificación integral de sintaxis JS, suite completa Maven (`./mvnw.cmd test`), pruebas de humo end-to-end y checklist final de despliegue a producción (variables de entorno, Flyway, S3, SMTP, Webhook MP).
* **Criterio de Cierre (DoD):** 100% de la suite de pruebas en verde sin advertencias críticas y guía de despliegue lista.

### `M10` — Editor Gelato: Motor Canvas, Escalas Bloqueadas por Tarifa & Rotación (`v3-10-editor-gelato-motor-canvas-escalas`)
* **Alcance:**
  * Selector `"Tamaño de estampa"` (`TarifaEstampado` desde `GET /api/publico/tarifas`) integrado en la barra lateral de `/editor`.
  * Módulo puro `editor-escalas.js` que convierte `medidaCm` en escala uniforme estrictamente bloqueada (`lockScalingX/Y: true`, ocultando tiradores `tl..mb` y eliminando `#btnAjustar`), acota el movimiento dentro del área imprimible, expone controles de rotación (`-90°`, `+90°`, `0°`, `<input type="range">`) y recalcula DPI físico en tiempo real.
* **Criterio de Cierre (DoD):** ATDD aprobado, `EditorDisenoGelatoM10Test` + `ViewRenderingTest` + suite Maven completa en verde y `walkthrough.md` generado.

### `M11` — Flujo Catálogo $\rightarrow$ Editor Gelato $\rightarrow$ Catálogo / Carrito & Cantidades `+`/`-` (`v3-11-flujo-catalogo-editor-carrito`)
* **Alcance:**
  * Selector de cantidad inicial (`#productCantidad`) y borrador previo al carrito (`mz_editor_draft`) para `FISICO_PERSONALIZADO` sin ensuciar `mz_cart`.
  * Doble salida explícita en `/editor` (`"Guardar e Ir al Carrito"` $\rightarrow$ `/carrito` y `"Guardar y Seguir Comprando"` $\rightarrow$ catálogo de origen), preservación de caras `FRENTE`/`ESPALDA`, subida de 1 o 2 caras a `DisenoUploadController`, captura de geometría normalizada y ajuste `+`/`-` en `/carrito` compartiendo diseño sin bloat Base64 y recalculando $Q_{\text{sub}}$.
* **Criterio de Cierre (DoD):** ATDD aprobado, `EditorDisenoGelatoM11Test` + `EditorDisenoGelatoM10Test` + `CartStorageQuotaTest` + `ViewRenderingTest` + suite Maven completa en verde y `walkthrough.md` generado.

### `M12` — Persistencia Geometría de Estampa (`V6`) & Taller (`v3-12-persistencia-posicion-taller-v6`)
* **Alcance:**
  * Migración Flyway `V6__m12_editor_geometria_estampa.sql` sobre `detalle_pedido_archivos` (`pos_x_pct`, `pos_y_pct`, `angulo_grados`, `ancho_cm`, `alto_cm`, `dpi_calculado`), validación estricta de rangos en checkout/mostrador (`400 BAD_REQUEST`), extensión de `CheckoutArchivoRequest`/`TallerArchivoDto`, mapeo frontend desde `carrito-estado.js` y visualización segura de guía de taller en `pedidos.js` sin exponer costos al `EMPLEADO`.
* **Criterio de Cierre (DoD):** ATDD aprobado, Flyway `V6` aplicado limpiamente, `EditorGeometriaTallerM12Test` + suites completas Maven en verde (`484/484`) y `walkthrough.md` generado.

### `M13` — Accesibilidad Táctil/Teclado & Regresión Integral v3.2 (`v3-13-verificacion-e2e-responsive-editor`)
* **Alcance:** Lienzo enfocable (`#editorCanvasStage`) con descripción programática y región viva (`#editorA11yStatus`, `aria-live="polite"`), desplazamiento por flechas (`2 px` / `Shift 10 px`), atajos (`Home`, `[`/`]`, `0`) y navegación `ArrowLeft`/`ArrowRight` en pestañas `FRENTE`/`ESPALDA`; tiradores Fabric.js ampliados dinámicamente en `pointer: coarse`; CSS responsive con `@container editor-sidebar`, `touch-action: none` aislado al lienzo, `env(safe-area-inset-bottom)` y remoción de `overflow-x: hidden` en móvil; pipeline E2E v3.2 completo en `EditorDisenoGelatoM13Test`.
* **Criterio de Cierre (DoD):** ATDD aprobado, `EditorDisenoGelatoM13Test` (`12/12`) + suite completa `./mvnw.cmd test` (`496/496`) en verde sin advertencias ni regresiones y `walkthrough.md` generado. **Extensión Editor Gelato v3.2 completa (`13/13` módulos).**

---

## 3. Protocolo de Trabajo por Módulo

Para cada módulo `M0X`:
1. Cambiar estado en la tabla del punto 1 a `📝 En ATDD (Esperando Aprobación)`.
2. Crear `docs/requirements/<module-slug>/{requirement.md, atdd.md, implementation-plan.md}` siguiendo [`AGENTS.md`](../AGENTS.md) y `atdd-tdd-aaa-specialist`.
3. **STOP GATE:** Solicitar confirmación del usuario antes de modificar `src/`.
4. Ejecutar **TDD RED $\rightarrow$ TDD GREEN $\rightarrow$ TDD REFACTOR** verificando `./mvnw.cmd test`.
5. Generar `docs/requirements/<module-slug>/walkthrough.md` con evidencia real de pruebas.
6. Actualizar la tabla de este archivo marcando el módulo como `✅ Completado`, registrando cantidad de tests, commit y agregando una entrada en la Bitácora inferior.

---

## 4. Bitácora de Avance (Changelog)

| Fecha | Módulo | Resumen de Implementación y Verificación | Estado |
| :--- | :--- | :--- | :---: |
| `2026-11-18` | Planificación v3.1 | Actualización de especificación técnica v3.1, creación de `ADR-001`, propuestas UX/UI y definición del Roadmap modular `M01`–`M09`. | ✅ Documentado |
| `2026-11-18` | Ajuste v3.1.1 | Elección libre de seña 50% o total 100% tanto en físicos como en digitales/mixtos; eliminación del rol `CAJERO` (RBAC de 3 roles: `ADMIN`, `EMPLEADO`, `CLIENTE`). | ✅ Documentado |
| `2026-11-18` | `M01` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-01-fundacion-seguridad-storage/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-18` | `M01` (Fase 2 TDD RED) | Tests AAA creados/actualizados en `src/test/` (`SecurityAccessTest`, `AuthServiceTest`, `AuthControllerTest`, `LocalObjectStorageServiceTest`, `S3ObjectStorageServiceTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-18` | `M01` (Fase 3-4 GREEN/REFACTOR) | Implementados Flyway (`V1`), perfiles/env vars, `ObjectStorageService` (Local + AWS SDK v2 S3), RBAC 3 roles sin `CAJERO`, Cookie `HttpOnly` y vínculo `Cliente.usuario_id`. Suite completa `./mvnw.cmd test`: **152/152 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M02` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-02-insumos-tarifas-catalogo/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M02` (Fase 2 TDD RED) | Tests AAA creados/actualizados en `src/test/` (`InsumoBaseServiceTest`, `TarifaEstampadoServiceTest`, `CatalogoProductoServiceTest`, `PublicCatalogoControllerTest` y `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M02` (Fase 3-4 GREEN/REFACTOR) | Implementados Flyway `V2` + seed oficial 3.4 A/B (10 tarifas), `InsumoBase`, `MovimientoStock`, `TarifaEstampado`, `Producto` v3.1 con portadas en `ObjectStorageService`, consumibles sin costos para `EMPLEADO` y catálogo filtrable. Suite completa `./mvnw.cmd test`: **198/198 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M03` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-03-motor-precios-carrito-personalizacion/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M03` (Fase 2 TDD RED) | Tests AAA creados/actualizados en `src/test/` (`PricingEngineServiceTest`, `DisenoClienteServiceTest`, `PublicCarritoControllerTest`, `DisenoUploadControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M03` (Fase 3-4 GREEN/REFACTOR) | Implementados `PricingEngineService` (`BigDecimal` $Q_{\text{sub}}$ + DTF + Seña 50%), `DisenoClienteService` (`ObjectStorageService` privado 1/2 caras con rollback), streaming taller (`/api/pedidos/disenos/privado`), endpoints públicos sin costos (`/api/publico/carrito/cotizar`, `/insumos-disponibles`) y configurador/barra $Q_{\text{sub}}$ storefront sin Base64. Suite completa `./mvnw.cmd test`: **255/255 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M04` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-04-packs-digitales-descarga-segura/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M04` (Fase 2 TDD RED) | Tests AAA creados/actualizados en `src/test/` (`PackDigitalAdminServiceTest`, `PackDigitalDescargaServiceTest`, `ClientePackDescargaControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M04` (Fase 3-4 GREEN/REFACTOR) | Implementados Flyway `V3`, `PackDigitalAdminService` (streaming `mark/reset` RAR4/RAR5/ZIP/PDF a `private/packs-digitales/`), `PackDigitalDescargaService` (Anti-IDOR, bloqueo Seña 50%, streaming `StreamingResponseBody` + auditoría), `GET /api/cliente/descargas` y UI `"Mis descargas"` en `perfil.js`. Suite completa `./mvnw.cmd test`: **291/291 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M05` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md`, `implementation-plan.md` y la guía independiente `guia-integracion-mercado-pago.md` en `docs/requirements/v3-05-checkout-mercadopago-webhooks/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M05` (Fase 2 TDD RED) | Tests AAA creados/ampliados en `src/test/` (`CheckoutProServiceTest`, `MercadoPagoWebhookServiceTest`, `MercadoPagoWebhookControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M05` (Fase 3-4 GREEN/REFACTOR) | Implementados Flyway `V4`, entidades/enums v3.1 (`DetallePedidoArchivo`, `Pedido`/`PedidoItem`/`Pago`), `HttpMercadoPagoCheckoutProClient`, `CheckoutProService`, `MercadoPagoWebhookService` (idempotencia `mp_payment_id`, stock "A Producir", desbloqueo digital 100%), `CheckoutWebController`, Webhook HMAC JSON/query param e integración storefront. Suite completa `./mvnw.cmd test`: **327/327 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M06` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-06-pedidos-presenciales-caja/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M06` (Fase 2 TDD RED) | Tests AAA creados/ampliados en `src/test/` (`PedidoPresencialServiceTest`, `CajaSaldoServiceTest`, `MostradorYCajaControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M06` (Fase 3-4 GREEN/REFACTOR) | Implementados `PedidoPresencialService` (`POST /api/pedidos/presencial`), `CajaSaldoService` (`POST /api/pagos/caja/saldo`, `GET /api/pagos/caja/pedido/{id}`), DTOs `@JsonInclude(NON_NULL)` ocultando costos al `EMPLEADO` y helper DRY `PedidoAcreditacionSupport`. Suite completa `./mvnw.cmd test`: **361/361 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-19` | `M07` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-07-gestion-taller-maquina-estados/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-19` | `M07` (Fase 2 TDD RED) | Tests AAA creados/ampliados en `src/test/` (`TallerPedidoServiceTest`, `TallerPedidoControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-19` | `M07` (Fases 3-4 GREEN/REFACTOR) | Implementados DTOs, `PedidoRepository.findColaTaller`, `TallerPedidoService` y `TallerPedidoController` (`/api/pedidos/taller/**`); verificado `./mvnw.cmd test` (`102/102` M07, `390/390` total) y generado `walkthrough.md`. | ✅ Completado |
| `2026-11-21` | `M08` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md` e `implementation-plan.md` en `docs/requirements/v3-08-notificaciones-reportes-dashboard/` (en espera de aprobación STOP GATE). | 📝 En ATDD |
| `2026-11-21` | `M08` (Fase 2 TDD RED) | Añadido `spring-boot-starter-mail` en `pom.xml` y creadas/ampliadas suites AAA (`NotificacionEmailServiceTest`, `DashboardFinancieroServiceTest`, `DashboardYNotificacionesControllerTest`, `SecurityAccessTest`) con fallo RED verificado. | 🔄 TDD RED |
| `2026-11-21` | `M08` (Fases 3-4 GREEN/REFACTOR) | Implementados Flyway `V5`, `AsyncConfig`, `NotificacionEmail` (`@Async` post-commit tolerante a fallos SMTP), `DashboardFinancieroService` (`BigDecimal` desde snapshots + centro de alertas), `DashboardFinancieroController`, `NotificacionAdminController` y publicación de eventos desde `M05`–`M07`; verificado `./mvnw.cmd test` (`111/111` foco M08, `417/417` total) y generado `walkthrough.md`. | ✅ Completado |
| `2026-11-21` | `M09` (Fase 1 ATDD) | Generados `requirement.md`, `atdd.md`, `implementation-plan.md` y `guia-despliegue-produccion.md` en `docs/requirements/v3-09-pulido-ux-ui-hardening-produccion/`. | 📝 En ATDD |
| `2026-11-21` | `M09` (Fase 2 TDD RED) | Creado `ProductionHardeningTest` y ampliado `ViewRenderingTest` (`16` scripts JS + `lang="es"`/viewport) con fallo RED verificado en `ProductionHardeningTest`. | 🔄 TDD RED |
| `2026-11-21` | `M09` (Fases 3-4 GREEN/REFACTOR) | Implementados `PublicHealthController`, cabeceras defensivas en `SecurityConfig`, `Clear-Site-Data` en `AuthController`, hardening `application-prod.properties`, pulido responsive/WCAG en panel `/admin` e integración segura XSS-free de `reportes.js`/`reportes.html` (`M08`); verificado `./mvnw.cmd test` (`120/120` foco M09, `438/438` total) y generado `walkthrough.md`. **MVP v3.1 completo (9/9 módulos).** | ✅ Completado |
| `2026-11-21` | Planificación v3.2 (`M10`–`M13`) | Definición arquitectónica e incorporación del Editor Online estilo Gelato al roadmap en cuatro módulos incrementales (`M10`–`M13`). | ✅ Documentado |
| `2026-11-21` | `M10` (Fases 0-3 ATDD/TDD/REFACTOR) | Generados docs ATDD en `docs/requirements/v3-10-editor-gelato-motor-canvas-escalas/`, creado módulo puro `editor-escalas.js`, evolucionados `editor-diseno.html`, `editor-diseno.css` y `editor-diseno.js` (selector `"Tamaño de estampa"`, escala bloqueada `scaleX/Y`, ocultamiento `tl..mb`, movimiento acotado, rotación con `<input type="range">` y compatibilidad `storageKey` `M03`). Suite completa `./mvnw.cmd test`: **455/455 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-21` | `M11` (Fases 0-3 ATDD/TDD/REFACTOR) | Generados docs ATDD en `docs/requirements/v3-11-flujo-catalogo-editor-carrito/`, creado módulo puro `editor-flujo.js`, implementado flujo de borrador `mz_editor_draft` desde modal (`#productCantidad`), pestañas `FRENTE`/`ESPALDA` no destructivas, doble salida (`#btnGuardarEIrAlCarrito` / `#btnGuardarYSeguir`), upload 1/2 caras `M03`, geometría normalizada y ajuste `+`/`-` compartido sin bloat Base64 en `/carrito` recalculando $Q_{\text{sub}}$. Suite completa `./mvnw.cmd test`: **470/470 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-21` | `M12` (Fases 0-3 ATDD/TDD/REFACTOR) | Generados docs ATDD en `docs/requirements/v3-12-persistencia-posicion-taller-v6/`, creada migración Flyway `V6__m12_editor_geometria_estampa.sql` aplicada a `mz_2026`, extendidos `DetallePedidoArchivo`, `CheckoutArchivoRequest`, `TallerArchivoDto`, `PedidoAcreditacionSupport`, `CheckoutProService`, `PedidoPresencialService`, `TallerPedidoService`, `carrito-estado.js` y `pedidos.js`. Suite completa `./mvnw.cmd test`: **484/484 en verde**. Creado `walkthrough.md`. | ✅ Completado |
| `2026-11-21` | `M13` (Fases 0-3 ATDD/TDD/REFACTOR) | Generados docs ATDD en `docs/requirements/v3-13-verificacion-e2e-responsive-editor/`, añadidos `calcularDesplazamientoTeclado` y `obtenerConfigControlesCanvas` en `editor-escalas.js`, implementada accesibilidad por teclado, live region `#editorA11yStatus`, tiradores táctiles Fabric `pointer: coarse`, CSS `@container editor-sidebar`, `touch-action: none` acotado y E2E v3.2 en `EditorDisenoGelatoM13Test` (`12/12`). Suite completa `./mvnw.cmd test`: **496/496 en verde (`0` fallos)**. Creado `walkthrough.md`. **Editor Gelato v3.2 completo (13/13 módulos).** | ✅ Completado |
