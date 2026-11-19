# Requerimiento de Negocio — [M04] Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M04` |
| **Module Slug** | `v3-04-packs-digitales-descarga-segura` |
| **Referencias Spec / ADR** | `RF06`, `RF07`, `CU02`, `CU03`, `RNF01`, `RNF04`, `ADR-001.2`, `ADR-001.4` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) · [`PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md`](../../PROPUESTAS-UX-UI-Y-FLUJO-NEGOCIO-V3.md) |
| **Roles Autorizados** | `ADMIN` (CRUD exclusivo de packs digitales y subida por streaming de `.rar`/`.zip`/`.pdf` y portadas) · `CLIENTE` (listado `"Mis Descargas"` y descarga segura anti-IDOR únicamente de packs propios saldados al 100%; `ADMIN` habilitado para verificación) · `EMPLEADO` y anónimo bloqueados (`401`/`403`) |
| **Dependencias** | `M01` (`✅ Completado`) · `M02` (`✅ Completado`) · `M03` (`✅ Completado`) |
| **Módulo Funcional** | Venta, Gestión Privada por Streaming y Descarga Protegida Anti-IDOR de Packs Digitales |

---

## 2. Historias de Usuario

1. **HU-01 — Como Administrador (`ADMIN`) (`RF06`, `CU02`),**  
   **necesito** gestionar un CRUD dedicado para Packs Digitales (`TipoProducto.DIGITAL_PACK`) donde defina nombre, descripción, precio libre en `BigDecimal`, portada pública en `public/portadas/` y suba archivos pesados `.rar`, `.zip` o `.pdf` mediante **streaming directo (`InputStream`)** al prefijo privado `private/packs-digitales/` de `ObjectStorageService`,  
   **para** comercializar packs listos para imprimir con entrega automatizada sin saturar la memoria RAM del servidor ni la base de datos MySQL.

2. **HU-02 — Como Cliente comprador (`CLIENTE`) (`RF07`, `CU03`),**  
   **necesito** descargar en 1 clic mi pack digital comprado (`GET /cliente/packs/descargar/{detalleId}`) autenticándome de forma transparente mediante mi cookie `HttpOnly` (`MZ_AUTH_TOKEN`), recibiendo el archivo por streaming solo cuando sea de mi propiedad y mi pedido esté saldado al 100%,  
   **para** obtener mis archivos de manera rápida e impedir que terceros o compradores impagos accedan a packs ajenos mediante manipulación de IDs (anti-IDOR).

3. **HU-03 — Como Cliente con compra señada al 50% o saldada al 100% (`CU03`),**  
   **necesito** visualizar en mi portal `/perfil` una sección **"Mis Descargas Digitales"** que diferencie los packs en estado `Señado 50%` (con saldo pendiente y acceso a saldar el 50% restante vía Mercado Pago) de los packs `Pagado / Disponible` con descarga directa y contador de descargas,  
   **para** tener total claridad sobre cuándo se habilita la descarga y completar el pago restante si opté por seña inicial del 50%.

---

## 3. Criterios de Aceptación

### `CA-01` — Migración Flyway `V3__m04_packs_digitales_descarga.sql`
1. Migración SQL idempotente compatible con MySQL `mz_2026` existente y base limpia (sin `DELIMITER` ni procedimientos almacenados, usando consultas a `information_schema` y sentencias `PREPARE`/`EXECUTE`).
2. Agrega en `productos`:
   - `archivo_digital_nombre VARCHAR(255) NULL`
   - `archivo_digital_content_type VARCHAR(120) NULL`
   - `archivo_digital_tamano_bytes BIGINT NULL`
   *(complementando la columna `archivo_digital_key` incorporada en `V2`).*
3. Agrega en `pedido_items`:
   - `descarga_habilitada BOOLEAN NOT NULL DEFAULT FALSE`
   - `descargas_realizadas INT NOT NULL DEFAULT 0`
   - `ultima_descarga_en DATETIME NULL`

---

### `CA-02` — CRUD Exclusivo `ADMIN` de Packs Digitales (`/api/admin/packs-digitales`)
1. Rutas protegidas bajo `/api/admin/**` (`ADMIN` exclusivo; `401 Unauthorized` para anónimo, `403 Forbidden` para `CLIENTE` y `EMPLEADO`):
   - `GET /api/admin/packs-digitales`: lista únicamente productos activos donde `tipo == TipoProducto.DIGITAL_PACK`.
   - `GET /api/admin/packs-digitales/{id}`: retorna detalle `PackDigitalAdminResponse` (`404 Not Found` si no existe o si el producto corresponde a un tipo físico).
   - `POST /api/admin/packs-digitales`: crea un pack digital forzando `tipo = DIGITAL_PACK`, `categoriaComercial = DIGITAL`, `tecnicaDefault = NONE`, `insumoBase = null` y `categoria = "Digital"`.
   - `PUT /api/admin/packs-digitales/{id}`: actualiza metadata y precio libre; mantiene bloqueo si el producto no es `DIGITAL_PACK` (`404`).
   - `DELETE /api/admin/packs-digitales/{id}`: realiza baja lógica (`activo = false`, `publicado = false`) **preservando el archivo digital en Object Storage** para garantizar acceso continuo a clientes que ya pagaron el pack.
2. Validaciones obligatorias en alta/edición:
   - `nombre` obligatorio no vacío (`400 Bad Request`).
   - `precioFijo` obligatorio y estrictamente `> 0.00` en `BigDecimal` (`scale = 2`, `RoundingMode.HALF_UP`; `400 Bad Request` si falta o es `<= 0`).
   - `costoFijo` opcional; si se informa no puede ser negativo (`400 Bad Request`), por defecto `0.00`.
3. **Regla de publicación segura:** No permite activar `publicado = true` si `archivoDigitalKey` es nulo o blanco (`409 Conflict`: `"No se puede publicar un pack digital sin archivo adjunto"`). Un pack recién creado sin archivo queda con `publicado = false` hasta adjuntar su `.rar`/`.zip`/`.pdf`.

---

### `CA-03` — Subida por Streaming de `.rar`/`.zip`/`.pdf` a `private/packs-digitales/` y Portada Pública
1. **`POST /api/admin/packs-digitales/{id}/archivo` (`ADMIN` exclusivo):**
   - Verifica que el producto exista y sea `DIGITAL_PACK` (`404 Not Found`).
   - Valida archivo no vacío (`400 Bad Request`) y extensión permitida (`.rar`, `.zip` o `.pdf`, case-insensitive; `400 Bad Request` si otra extensión como `.exe`, `.png`, etc.).
   - **Validación Streaming Sin Heap OOM (`RNF04`):** envuelve `file.getInputStream()` en un `BufferedInputStream`, lee **únicamente los primeros bytes** mediante `mark(16)` + `reset()` (prohibido llamar a `file.getBytes()`) y comprueba la firma binaria (**magic bytes**):
     - **RAR4 (`52 61 72 21 1A 07 00`)** o **RAR5 (`52 61 72 21 1A 07 01 00`)** $\rightarrow$ `application/vnd.rar`
     - **ZIP (`50 4B 03 04`, `50 4B 05 06`, `50 4B 07 08`)** $\rightarrow$ `application/zip`
     - **PDF (`25 50 44 46`)** $\rightarrow$ `application/pdf`
     - Cualquier otra firma $\rightarrow$ **`400 Bad Request`** (`"El archivo del pack debe ser un RAR, ZIP o PDF válido"`).
   - Transfiere el stream directamente a `ObjectStorageService.upload(StorageVisibility.PRIVATE, "packs-digitales", nombreSanitizado, contentType, bufferedStream, file.getSize())`.
   - Guarda `archivoDigitalKey`, `archivoDigitalNombre`, `archivoDigitalContentType` y `archivoDigitalTamanoBytes`. Si el pack ya poseía un archivo previo distinto bajo `private/packs-digitales/`, lo elimina vía `deleteIfExists`.
2. **`POST /api/admin/packs-digitales/{id}/portada` (`ADMIN` exclusivo):**
   - Verifica que el ID pertenezca a un `DIGITAL_PACK` (`404 Not Found`) y delega en `CatalogoProductoService.actualizarPortada(id, file)` (`StorageVisibility.PUBLIC`, carpeta `"portadas"`), retornando `PackDigitalAdminResponse`.

---

### `CA-04` — Descarga Segura Anti-IDOR `GET /cliente/packs/descargar/{detalleId}`
1. Protegida en `SecurityConfig` bajo `hasAnyRole("CLIENTE", "ADMIN")`:
   - Usuario anónimo $\rightarrow$ **`401 Unauthorized`**.
   - Usuario con rol `EMPLEADO` $\rightarrow$ **`403 Forbidden`**.
   - Soporta autenticación vía cookie `HttpOnly` `MZ_AUTH_TOKEN` (enlaces `<a href="/cliente/packs/descargar/{id}">` directos del navegador sin exponer JWT en query params) y vía `Authorization: Bearer`.
2. Cadena de validaciones en `PackDigitalDescargaService.prepararDescargaSegura(detalleId, usuarioEmail)`:
   - Busca el usuario autenticado por email (`401`/`403` si ausente o inactivo).
   - Busca `PedidoItem` por `detalleId` (`404 Not Found` si no existe).
   - Verifica que el producto asociado sea `TipoProducto.DIGITAL_PACK` (`400 Bad Request`: `"El ítem solicitado no corresponde a un pack digital"` si es físico).
   - **Validación Anti-IDOR (`CLIENTE`):** comprueba que el pedido tenga `Cliente` asociado y que pertenezca al usuario autenticado (`cliente.getUsuario() != null ? cliente.getUsuario().getId().equals(usuario.getId()) : cliente.getEmail().equalsIgnoreCase(usuario.getEmail())`). Si `cliente.getUsuario()` apunta a otro usuario o no coincide $\rightarrow$ **`403 Forbidden`** (`"No tenés permiso para descargar este pack digital"`), **antes de tocar Object Storage**.
   - **Resguardo Universal Seña 50% / Total 100% (`saldo_pendiente == 0.00`):** exige que el pedido no esté `"cancelado"`, que `detalle.isDescargaHabilitada() == true` **y** que `saldoPendiente == 0.00` (`!pagado` o `saldoRestante > 0` rechaza). En caso contrario $\rightarrow$ **`409 Conflict`** (`"La descarga se habilita únicamente al saldar el 100% del pedido"`).
   - Verifica que `producto.getArchivoDigitalKey()` exista y pertenezca al prefijo privado `"private/packs-digitales/"` sin traversal (`404`/`400` si ausente).
3. Abre `ObjectStorageService.openStream(key)` y responde mediante `StreamingResponseBody` cerrando el stream al finalizar, con headers seguros:
   - `Content-Type`: tipo real del pack (`application/vnd.rar`, `application/zip`, `application/pdf`)
   - `Content-Disposition`: `attachment; filename="<nombre-sanitizado>"` (protegido contra CRLF / header injection)
   - `Cache-Control: no-store` y `X-Content-Type-Options: nosniff`
   - `Content-Length`: tamaño en bytes si es conocido (`> 0`)
4. Audita cada descarga autorizada incrementando `PedidoItem.descargasRealizadas` en `+1` y actualizando `ultimaDescargaEn = LocalDateTime.now()`.

---

### `CA-05` — Desbloqueo Tras Saldar 50% Restante & Continuidad Tras Baja Lógica
1. Si un pedido digital o mixto fue abonado con seña del 50% (`saldoRestante > 0`, `descargaHabilitada = false`), la descarga responde `409 Conflict`. Una vez completado el saldo restante al 100% (`saldoRestante == 0.00` y `descargaHabilitada = true`), el mismo cliente descarga exitosamente (`200 OK`) sin errores.
2. Si `ADMIN` ejecuta `DELETE /api/admin/packs-digitales/{id}` (`activo = false`), los clientes que ya adquirieron y saldaron ese pack siguen pudiendo descargarlo (`200 OK`) mientras no sean eliminados sus archivos en storage.

---

### `CA-06` — API `"Mis Descargas"` (`GET /api/cliente/descargas`)
1. Endpoint bajo `/api/cliente/**` (`CLIENTE` y `ADMIN` únicamente; `401` anónimo, `403` `EMPLEADO`).
2. Retorna `List<ClienteDescargaDto>` conteniendo exclusivamente líneas de packs digitales (`TipoProducto.DIGITAL_PACK`) pertenecientes al cliente autenticado cuyos pedidos no estén en estado `"cancelado"`.
3. Cada DTO expone: `detalleId`, `pedidoId`, `productoId`, `nombrePack`, `imagenPortadaUrl`, `archivoNombre`, `archivoTamanoBytes`, `estadoPedido`, `totalPedido` (`BigDecimal`), `saldoPendiente` (`BigDecimal`), `descargaHabilitada` (`boolean`), `descargaUrl` (`"/cliente/packs/descargar/" + detalleId` **solo cuando `descargaHabilitada && saldoPendiente == 0.00`**, de lo contrario `null`) y `descargasRealizadas`.
4. **Cero fuga interna:** nunca incluye `archivoDigitalKey` ni `costoFijo`.

---

### `CA-07` — UI Sección `"Mis Descargas Digitales"` en `/perfil`
1. Actualiza [`perfil.js`](../../../src/main/resources/static/js/perfil.js) y [`perfil.css`](../../../src/main/resources/static/css/perfil.css) agregando un bloque dedicado **"Mis Descargas Digitales"** alimentado desde `GET /api/cliente/descargas`:
   - Si el ítem tiene `descargaHabilitada == true`: botón directo de descarga hacia `/cliente/packs/descargar/{detalleId}` (usando cookie `HttpOnly`) + cantidad de descargas realizadas + tamaño formateado.
   - Si el ítem fue señado al 50% (`saldoPendiente > 0`): badge **"Señado 50% — Pendiente de saldo para habilitar descarga"**, monto de saldo pendiente en moneda local y botón **"Pagar Saldo 50% con Mercado Pago"** (que se conectará al flujo de pago de saldo restante de `M05`, mostrando aviso claro si aún está en curso o invocando el endpoint al habilitarse).
2. Mantiene intacta la sintaxis JS y el renderizado `HTTP 200` de `/perfil` en `ViewRenderingTest`.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

* **RN-01 (Streaming Obligatorio Sin RAM):** La carga `.rar`/`.zip`/`.pdf` en admin y su descarga en `/cliente/packs/descargar/{detalleId}` operan por `InputStream` y `StreamingResponseBody` sin `byte[]` completos en memoria (`RNF04`).
* **RN-02 (Anti-IDOR Estricta):** Ningún `CLIENTE` puede listar ni descargar líneas `PedidoItem` de otro cliente; la comprobación se realiza sobre `Pedido.cliente.usuario.id` antes de invocar `ObjectStorageService`.
* **RN-03 (Regla Universal 50% / 100%):** Un `DIGITAL_PACK` adquirido con seña del 50% permanece con `descargaHabilitada = false` y responde `409 Conflict` hasta que `saldo_pendiente == 0.00`.
* **RN-04 (Continuidad para Compradores Históricos):** La baja lógica (`DELETE`) oculta el pack del catálogo sin destruir el archivo en `private/packs-digitales/`.
* **RN-05 (Segregación `private/packs-digitales/`):** `PublicStorageController` (`public/`), `DisenoUploadController` y `TallerDisenoController` (`private/disenos-clientes/`) jamás permiten leer claves bajo `private/packs-digitales/`.
* **RN-06 (Cero Fuga en DTOs):** Ni `/api/publico/productos`, ni `/api/cliente/descargas`, ni `PackDigitalAdminResponse` ante empleados exponen claves privadas al público o cliente.

---

## 5. Requerimientos No Funcionales y Restricciones Técnicas

1. **Límites de Multipart:** `application.properties` ya define `max-file-size=${MAX_UPLOAD_FILE_SIZE:250MB}` y `max-request-size=${MAX_UPLOAD_REQUEST_SIZE:260MB}`, permitiendo packs `.rar` de gran tamaño vía streaming.
2. **Retrocompatibilidad Pre-`M05`:** Los campos monetarios actuales en `Pedido` (`monto`, `saldoRestante`, `pagado`, `estado`) conviven mediante conversión `BigDecimal` de escala 2 mientras `M05` migra el checkout completo a `DECIMAL(12,2)`.
3. **RBAC:** `/api/admin/packs-digitales/**` solo `ADMIN`; `/api/cliente/descargas` y `/cliente/packs/descargar/**` solo `CLIENTE` y `ADMIN`.
