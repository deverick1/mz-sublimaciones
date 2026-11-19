# Walkthrough de Verificación — [M04] Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR

**Módulo:** `M04` (`v3-04-packs-digitales-descarga-segura`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-19`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Esquema SQL Flyway `V3`, Entidades y Repositorios
- [`V3__m04_packs_digitales_descarga.sql`](../../../src/main/resources/db/migration/V3__m04_packs_digitales_descarga.sql): migración idempotente ejecutada sobre `mz_2026` agregando metadatos de packs digitales en `productos` (`archivo_digital_nombre`, `archivo_digital_content_type`, `archivo_digital_tamano_bytes`) y control de acceso/auditoría en `pedido_items` (`descarga_habilitada`, `descargas_realizadas`, `ultima_descarga_en`).
- Evolución de [`Producto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Producto.java), [`PedidoItem.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/PedidoItem.java), [`ProductoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/ProductoRepository.java) y nuevo [`PedidoItemRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/PedidoItemRepository.java).

### CRUD Exclusivo `ADMIN` y Subida Streaming
- DTOs: [`PackDigitalAdminRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PackDigitalAdminRequest.java) y [`PackDigitalAdminResponse.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PackDigitalAdminResponse.java).
- [`PackDigitalAdminService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PackDigitalAdminService.java) y [`AdminPackDigitalController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/AdminPackDigitalController.java) (`/api/admin/packs-digitales`):
  - Alta, edición y baja lógica conservando `archivoDigitalKey` para compradores históricos, con precio libre en `BigDecimal` (`scale = 2`, `HALF_UP`) y bloqueo `409 Conflict` al intentar publicar sin archivo digital adjunto.
  - Subida por **streaming (`BufferedInputStream` + `mark(16)`/`reset()`)** sin cargar `.rar`/`.zip`/`.pdf` en memoria RAM, validando firmas binarias **RAR4, RAR5, ZIP y PDF**, subiendo a `ObjectStorageService` (`StorageVisibility.PRIVATE`, carpeta `"packs-digitales"`) y limpiando claves anteriores reemplazadas.

### Descarga Segura Anti-IDOR y Portal `"Mis Descargas"`
- [`ClienteDescargaDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ClienteDescargaDto.java), [`PackDigitalDescargaService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PackDigitalDescargaService.java) y [`ClientePackDescargaController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/ClientePackDescargaController.java):
  - **`GET /cliente/packs/descargar/{detalleId}`:** autenticación `CLIENTE`/`ADMIN` (incluyendo cookie `HttpOnly` `MZ_AUTH_TOKEN`), verificación anti-IDOR contra `Pedido.cliente.usuario.id` (`403 Forbidden`), bloqueo `409 Conflict` mientras `saldoPendiente > 0.00` (Seña 50%), pedido cancelado o `descargaHabilitada == false`, transmisión por **`StreamingResponseBody`** con `Content-Disposition: attachment`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff` y registro de auditoría (`descargasRealizadas + 1` y `ultimaDescargaEn`).
  - **`GET /api/cliente/descargas`:** lista únicamente los packs propios diferenciando pedidos `Señado 50%` vs `Pagado / Disponible`, sin exponer `archivoDigitalKey` ni `costoFijo`.
- **UI `/perfil`:** actualización de [`perfil.js`](../../../src/main/resources/static/js/perfil.js) y [`perfil.css`](../../../src/main/resources/static/css/perfil.css) agregando la pestaña **"Mis descargas"** con botón de descarga directo por cookie `HttpOnly` o botón de saldo 50% pendiente.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de regresión (`./mvnw.cmd test`):

```text
Tests run: 291, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 21.346 s)
```

- **Flyway:** validó 4 migraciones aplicadas (`V1`, `V2`, `V3`, esquema `mz_2026` en versión `3`).

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| `PackDigitalAdminServiceTest` *(nuevo M04)* | `15` | ✅ 0 fallos | Alta/edición/baja lógica conservando key, bloqueo publicar sin archivo (`409`), streaming RAR4/RAR5/ZIP/PDF (`mark`/`reset`), rechazo extensión/magic falsos (`400`) |
| `PackDigitalDescargaServiceTest` *(nuevo M04)* | `9` | ✅ 0 fallos | Descarga streaming autorizada + auditoría `+1`, continuidad tras baja lógica, Anti-IDOR `403`, bloqueo Seña 50% `409` y desbloqueo al saldar, `Mis Descargas` |
| `ClientePackDescargaControllerTest` *(nuevo M04)* | `2` | ✅ 0 fallos | `StreamingResponseBody` con headers de seguridad y `/api/cliente/descargas` sin `archivoDigitalKey` ni `costoFijo` |
| `SecurityAccessTest` *(ampliado M04)* | `60` | ✅ 0 fallos | RBAC `/api/admin/packs-digitales`, `/api/cliente/descargas`, `/cliente/packs/descargar/{id}` y cookie `HttpOnly` `MZ_AUTH_TOKEN` |
| `ViewRenderingTest` *(ampliado con `perfil.js`)* | `14` | ✅ 0 fallos | Vistas SSR HTTP `200 OK` (`/perfil` incluido) y `node --check` incluyendo `perfil.js` |
| Suites previas (`M01`–`M03` y legado) | `191` | ✅ 0 fallos | Cero regresiones |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` (Flyway `V3`) | ✅ | Migración `V3__m04_packs_digitales_descarga.sql` validada y aplicada sobre `mz_2026`. |
| `CA-02` (CRUD Packs `ADMIN`) | ✅ | `PackDigitalAdminServiceTest` + `SecurityAccessTest` (bloqueo `409` sin archivo, `403` para `EMPLEADO` y `CLIENTE`). |
| `CA-03`, `RN-01` (Streaming Sin RAM) | ✅ | Validación `mark(16)`/`reset()` RAR4/RAR5/ZIP/PDF con preservación íntegra del `InputStream`. |
| `CA-04`, `CA-05`, `RN-02`, `RN-03`, `RN-04` | ✅ | Anti-IDOR `403`, bloqueo Seña 50% `409`, desbloqueo al saldar, continuidad post baja lógica y cookie `HttpOnly`. |
| `CA-06`, `RN-05`, `RN-06` | ✅ | `/api/cliente/descargas` diferencia 50% vs 100% y nunca filtra `archivoDigitalKey` ni `costoFijo`. |
| `CA-07` (`UI /perfil`) | ✅ | Pestaña `"Mis descargas"` implementada en `perfil.js`/`perfil.css` y validada sintácticamente por `ViewRenderingTest`. |
