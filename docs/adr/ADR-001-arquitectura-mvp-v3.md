# ADR-001: Decisiones de Arquitectura para el MVP v3.1 de MZ Sublimaciones

* **Estado:** Propuesto (Sujeto a Control Gate del Usuario)
* **Fecha:** 2026-11-18
* **Contexto Base:** [`docs/especificacion_tecnica_llm_mz_sublimaciones.md`](../especificacion_tecnica_llm_mz_sublimaciones.md) v3.1

---

## Contexto General

El repositorio actual de **MZ Sublimaciones** cuenta con un monolito funcional en Spring Boot 3.5 + Thymeleaf + Bootstrap 5 + Vanilla JS + MySQL, pero presenta brechas críticas para salir a producción bajo la especificación v3.1:
1. No existe separación de `InsumoBase`, `TarifaEstampado`, `DetallePedido` con snapshot de costos (`BigDecimal`), ni `DIGITAL_PACK`.
2. Las imágenes/comprobantes se almacenan parcialmente como Base64 en columnas `@Lob LONGTEXT` de MySQL, lo cual no escala ni soporta packs `.rar` pesados.
3. El carrito y checkout actuales carecen de motor de tramos `TEXTIL_SUBLIMACION` ($Q_{\text{sub}}$), matriz DTF, carrito mixto, política `"A Producir"` con stock negativo y webhook idempotente por `mp_payment_id`.
4. Existen secretos sensibles hardcodeados en `application.properties` y ausencia de migraciones Flyway.

Este ADR deja cerradas las 6 decisiones arquitectónicas estructurales del MVP.

---

## ADR-001.1: Stack Frontend MVP — Thymeleaf + Bootstrap 5 + Vanilla JS Modular

* **Contexto:** La especificación v3.0 mencionaba *"Vanilla JS o si lo ves mejor, Angular"*. El código actual posee **16 plantillas Thymeleaf (`templates/`), 17 módulos JS (`static/js/`), `ViewRenderingTest` y `CartStorageQuotaTest`**, además de un backend Spring Boot 3.5 monolítico.
* **Decisión:** Conservar **Thymeleaf + HTML5 + CSS3 + Bootstrap 5 + Vanilla JS modular** para el MVP v3.1.
* **Motivos por los que se descarta Angular para el MVP:**
  1. **Velocidad hacia una versión estable en producción:** Migrar a Angular implica desechar y reescribir desde cero las 16 vistas HTML, el panel administrativo, la tienda, el carrito y los tests de renderizado, multiplicando el tiempo y riesgo de bugs del MVP (3x–4x más esfuerzo sin cambiar la lógica comercial).
  2. **Complejidad operativa innecesaria (2 aplicaciones en lugar de 1):** Angular exige mantener un proyecto Node/TypeScript separado, configurar CORS, sincronizar contratos DTO duplicados en TypeScript, gestionar autenticación SPA (refresh/guardias) y desplegar dos pipelines/servicios distintos (Nginx/CDN + JVM) en lugar de un único `.jar` desplegable.
  3. **SEO y SSR nativo para e-commerce:** Un catálogo público en Thymeleaf entrega HTML ya renderizado al primer byte para buscadores y enlaces compartidos (WhatsApp/Instagram), mientras que Angular por defecto es CSR y requeriría Angular Universal (SSR en Node.js) para lograr lo mismo.
  4. **Sobredimensionamiento frente al dominio:** Los flujos de tienda, configurador de estampas, mostrador y tablero de taller no requieren gestión compleja de estado reactivo en cliente (RxJS/Signals/NgRx) que justifique el costo de Angular frente a Vanilla JS modular + Bootstrap 5.
* **Consecuencias:**
  * *Positivas:* Entrega incremental por módulos con menor riesgo, reutilización del layout actual, menor costo de infraestructura y renderizado SSR veloz.
  * *Mitigación a futuro:* Todos los endpoints de negocio vivirán bajo `/api/**` con DTOs JSON limpios, dejando abierta una migración gradual a Angular/React/Vue en v2 si el equipo o el negocio crece y lo justifica.

---

## ADR-001.2: Abstracción de Object Storage (`ObjectStorageService` Local / S3) y Streaming

* **Contexto:** Se requiere almacenamiento externo tipo S3 para imágenes de productos, diseños de personalización (`JPG`/`PNG`/`PDF`) y packs digitales (`.rar`/`.zip`/`.pdf`), eliminando Base64 de MySQL.
* **Decisión:** Definir el puerto Java `ObjectStorageService` con dos implementaciones intercambiables por configuración (`app.storage.provider=local|s3`):
  1. `LocalObjectStorageService` para entornos `dev` y `test` (sistema de archivos local sin dependencia de red).
  2. `S3ObjectStorageService` para `prod` usando **AWS SDK v2 (`S3Client`)** con `endpoint`, `region`, `bucket` y credenciales por variables de entorno (compatible con **AWS S3**, **Cloudflare R2**, **DigitalOcean Spaces** y **MinIO**).
* **Separación Público / Privado:**
  * Prefijo `public/` (`public/productos/`, `public/portadas/`): imágenes de catálogo y portadas.
  * Prefijo `private/` (`private/disenos-clientes/`, `private/packs-digitales/`): diseños confidenciales de clientes y packs `.rar`. **Prohibido exponer URLs públicas directas** sobre `private/`.
* **Streaming:** La carga y descarga de `DIGITAL_PACK` debe ejecutarse mediante `InputStream` / `StreamingResponseBody` para evitar cargar archivos `.rar` de decenas o cientos de MB en memoria heap de la JVM.
* **Consecuencias:** Portabilidad total entre desarrollo local y nube sin cambiar la lógica de negocio; obliga a configurar `spring.servlet.multipart.max-file-size` acorde al tamaño máximo definido para packs en `ADMIN` (ej. 250 MB).

---

## ADR-001.3: Seguridad RBAC 3 Roles, JWT + Cookie HttpOnly y Rotación de Secretos

* **Contexto:** El código legado y borradores previos mencionaban un 4.º rol (`CAJERO`), el cual **no es necesario en la etapa actual del negocio** por decisión del dueño. Adicionalmente, `jwt` se maneja en `localStorage` y `application.properties` expone tokens de Mercado Pago y `jwt.secret`.
* **Decisión:**
  1. **RBAC de 3 Roles (`ADMIN`, `EMPLEADO`, `CLIENTE`):** Eliminar el rol `CAJERO` del `enum Rol`, `DataSeeder` y reglas de seguridad. Configurar `SecurityConfig` y anotaciones `@PreAuthorize` para que `EMPLEADO` opere taller, mostrador y caja de cobros, negándole terminantemente acceso a `/api/reportes/**`, `/api/admin/**`, CRUD de tarifas/productos y campos `costo_*`/`ganancia_*` en DTOs.
  2. **Autenticación Dual (`Authorization: Bearer` + Cookie `HttpOnly`):** Al hacer login, emitir cookie `HttpOnly; SameSite=Lax; Path=/` (`Secure=true` en `prod`) además del token JSON, para que las descargas directas del navegador (`GET /cliente/packs/descargar/{detalleId}`) y vistas protegidas envíen la sesión de forma segura sin exponer el token en la URL.
  3. **Vínculo `Usuario` $\leftrightarrow$ `Cliente`:** Agregar `usuario_id` (FK nullable unique) en `Cliente` para garantizar validación anti-IDOR estricta (`detalle.pedido.cliente.usuario.id == principal.id`).
  4. **Hardening de Secretos:** Externalizar 100% de credenciales a variables de entorno y **rotar inmediatamente** las credenciales de Mercado Pago expuestas actualmente en el repositorio.
* **Alternativas Descartadas:** Mantener un rol separado de cajero en esta fase (agrega complejidad operativa sin necesidad real del taller) y pasar el token JWT por query parameter `?token=...` en enlaces de descarga (riesgo de filtración en logs de proxy, historial y Referer headers).

---

## ADR-001.4: Evolución del Modelo de Datos con Flyway, `BigDecimal` y Snapshot de Costos

* **Contexto:** El código actual mezcla `Producto` con `ProductoVariante`, usa `double` para montos y guarda `archivoClave` en `PedidoItemDiseno`, pero no soporta `TarifaEstampado`, `InsumoBase`, `MovimientoStock`, packs digitales ni trazabilidad de costos unitarios.
* **Decisión:**
  1. Introducir **Flyway** (`classpath:db/migraciones` / `db/migration`) con `ddl-auto=validate` en perfil `prod`.
  2. Migrar todos los campos monetarios a **`DECIMAL(12,2)` / `BigDecimal`** (`RoundingMode.HALF_UP`).
  3. Separar claramente **`InsumoBase`** (stock real por categoría/talle/color y consumibles), **`TarifaEstampado`** (matriz Sublimación 3 tramos + matriz DTF), y **`Producto`** (catálogo comercializable: liso, personalizado o digital).
  4. Almacenar en `DetallePedido` un **snapshot** (`precio_unitario_aplicado`, `costo_unitario_aplicado`, `insumo_base_id`, `tarifa_estampado_id`, `descarga_habilitada`) y crear `DetallePedidoArchivo` con `cara` (`UNICA`, `FRENTE`, `ESPALDA`) para soportar estampas de doble cara sin perder compatibilidad.
  5. Registrar toda variación de inventario en **`MovimientoStock`** (`VENTA`, `CANCELACION`, `REPOSICION`, `BAJA_CONSUMIBLE`, `AJUSTE`).
* **Consecuencias:** Reportes financieros históricos exactos aunque el `ADMIN` actualice tarifas o costos de insumos en el futuro; auditoría completa de inventario ante saldos negativos ("A Producir").

---

## ADR-001.5: Mercado Pago Checkout Pro, Idempotencia en Webhook y Seña Universal (50% / 100%)

* **Contexto:** El `MercadoPagoService` actual consume `/v1/orders` en modo manual y exige que el stock sea $\ge$ cantidad solicitada. La regla comercial confirmada permite al cliente elegir libremente **Seña 50% o Total 100% tanto en productos físicos como digitales (y mixtos)**, garantizando idempotencia por `mp_payment_id` y política `"A Producir"`.
* **Decisión:**
  1. Usar **Checkout Pro** (`/checkout/preferences` mediante `PreferenceClient` del SDK oficial `com.mercadopago:sdk-java` o cliente HTTP equivalente) con `external_reference` apuntando al pedido y `notification_url` al webhook.
  2. Validar firma HMAC-SHA256 (`x-signature` + `x-request-id`), consultar el pago real en la API de Mercado Pago (`payment.status == approved`), e imponer restricción **`UNIQUE (mp_payment_id)`** en tabla `pagos` más bloqueo pesimista `PESSIMISTIC_WRITE` sobre el `Pedido` para garantizar idempotencia absoluta ante reintentos concurrentes de webhooks.
  3. **Elección Universal de Pago y Guardrail de Liberación:** Sin restricción por modalidad, todo checkout admite elegir **Seña 50%** (`SENA_50`) o **Total 100%** (`TOTAL_100`). Al acreditarse el pago:
     * Si el pedido incluye ítems físicos, descuenta `InsumoBase` permitiendo stock negativo (`requiere_reposicion = true`) y avanza a `CONFIRMADO`.
     * Si abonó solo el 50% en un pedido con `DIGITAL_PACK`, el pedido queda `SENADO` (o `CONFIRMADO` si es mixto) con la descarga digital bloqueada hasta completar el `SALDO_RESTANTE` (50%) vía Mercado Pago desde `"Mis Pedidos"` o en local; al llegar a `saldo_pendiente == 0.00`, se habilitan tanto la entrega física (`ENTREGADO`) como `descarga_habilitada = true`.

---

## ADR-001.6: Notificaciones Email `@Async` Tolerantes a Fallos SMTP

* **Contexto:** `RF12` exige enviar emails automáticos con `JavaMailSender` al confirmar un pago y cuando un pedido físico pasa a `TERMINADO`. Actualmente `spring-boot-starter-mail` ni siquiera está en `pom.xml`.
* **Decisión:**
  1. Incorporar `spring-boot-starter-mail` y configurar un ejecutor asíncrono (`@EnableAsync` / `@Async`) para que una demora o caída del servidor SMTP **nunca revierta** una transacción crítica de acreditación de pago o cambio de estado en taller.
  2. Persistir cada intento de correo en la tabla **`NotificacionEmail`** (`PENDIENTE`, `ENVIADO`, `ERROR`, `intentos`, `ultimo_error`) para trazabilidad y reintento posterior desde administración.
