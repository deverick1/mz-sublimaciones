# Plan de Implementación Técnica — [M04] Packs Digitales (`.rar`/`.zip`/`.pdf`) & Descarga Segura Anti-IDOR

**Módulo:** `M04` (`v3-04-packs-digitales-descarga-segura`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M04`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M04)

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M04` |
| :--- | :--- | :--- |
| Migraciones Flyway (`db/migration/`) | Llega hasta `V2__m02_insumos_tarifas_catalogo.sql` (que agregó `archivo_digital_key` en `productos`). | Crear **`V3__m04_packs_digitales_descarga.sql`** idempotente agregando metadatos del archivo (`archivo_digital_nombre`, `archivo_digital_content_type`, `archivo_digital_tamano_bytes`) en `productos` y campos de control/auditoría (`descarga_habilitada`, `descargas_realizadas`, `ultima_descarga_en`) en `pedido_items`. |
| [`Producto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Producto.java) & [`AdminProductoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/AdminProductoController.java) | Gestiona catálogo general, pero carece de flujo especializado para subir packs `.rar`/`.zip`/`.pdf` por streaming y regla de bloqueo al publicar sin archivo. | Añadir los 3 campos de metadato en `Producto` y crear `PackDigitalAdminService` + `AdminPackDigitalController` (`/api/admin/packs-digitales`) con validación streaming de magic bytes RAR4/RAR5/ZIP/PDF y subida directa `InputStream` a `StorageVisibility.PRIVATE` (`"packs-digitales"`). |
| [`PedidoItem.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/PedidoItem.java) & repositorios | No existe `PedidoItemRepository` independiente ni bandera `descargaHabilitada` ni auditoría de descargas. | Añadir `descargaHabilitada`, `descargasRealizadas`, `ultimaDescargaEn` a `PedidoItem` y crear `PedidoItemRepository`. |
| Portal del Cliente ([`ClientePerfilController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/ClientePerfilController.java), [`perfil.js`](../../../src/main/resources/static/js/perfil.js)) | `/api/cliente/pedidos` solo lista pedidos físicos heredados; no existe `/api/cliente/descargas` ni `/cliente/packs/descargar/{detalleId}` ni pestaña de packs en `/perfil`. | Crear `PackDigitalDescargaService` + `ClientePackDescargaController` (`GET /api/cliente/descargas` y `GET /cliente/packs/descargar/{detalleId}` con `StreamingResponseBody` + validación Anti-IDOR + regla `saldoPendiente == 0`), e incorporar la sección `"Mis Descargas Digitales"` en `perfil.js`/`perfil.css`. |
| [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) | Ya contempla `/api/admin/**` (`ROLE_ADMIN`) y `"/api/cliente/**", "/cliente/packs/**"` (`CLIENTE`, `ADMIN`) además de cookie `HttpOnly` en `JwtAuthFilter`. | Cubierto estructuralmente desde `M01`; se ampliará `SecurityAccessTest` para certificar cada ruta de `M04` con header y cookie `HttpOnly`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Alta y Subida por Streaming de Pack Digital (`ADMIN`)
```mermaid
sequenceDiagram
    autonumber
    actor Admin as "ADMIN"
    participant Ctrl as "AdminPackDigitalController"
    participant Svc as "PackDigitalAdminService"
    participant Repo as "ProductoRepository"
    participant Store as "ObjectStorageService"

    Admin->>Ctrl: "POST /api/admin/packs-digitales (nombre, precioFijo)"
    Ctrl->>Svc: "crear(request)"
    Svc->>Repo: "save(DIGITAL_PACK, publicado=false)"
    Repo-->>Ctrl: "200 OK (id)"

    Admin->>Ctrl: "POST /api/admin/packs-digitales/{id}/archivo (.rar/.zip/.pdf)"
    Ctrl->>Svc: "subirArchivo(id, multipartFile)"
    Svc->>Svc: "BufferedInputStream mark(16) + validar magic bytes RAR4/RAR5/ZIP/PDF"
    Svc->>Store: "upload(PRIVATE, packs-digitales, nombre, mime, stream, size)"
    Store-->>Svc: "key = private/packs-digitales/uuid.rar"
    Svc->>Repo: "save(archivoDigitalKey, nombre, mime, size)"
    opt "Existia archivo previo bajo private/packs-digitales/"
        Svc->>Store: "deleteIfExists(claveAnterior)"
    end
    Svc-->>Ctrl: "PackDigitalAdminResponse"
```

### 2.2. Pipeline Anti-IDOR y Regla 50%/100% en `GET /cliente/packs/descargar/{detalleId}`
```mermaid
flowchart TD
    REQ["GET /cliente/packs/descargar/{detalleId} (Cookie HttpOnly MZ_AUTH_TOKEN)"] --> AUTH{"Usuario autenticado CLIENTE o ADMIN?"}
    AUTH -->|"No"| E401["401 Unauthorized / 403 Forbidden (EMPLEADO)"]
    AUTH -->|"Si"| FIND["Buscar PedidoItem por detalleId"]
    FIND -->|"No existe"| E404["404 Not Found"]
    FIND -->|"Existe"| TYPE{"Es DIGITAL_PACK?"}
    TYPE -->|"No (fisico)"| E400["400 Bad Request"]
    TYPE -->|"Si"| OWNER{"Anti-IDOR: Pedido pertenece al Usuario autenticado?"}
    OWNER -->|"Ajeno"| E403["403 Forbidden (Sin tocar Storage)"]
    OWNER -->|"Propio o ADMIN"| BAL{"descargaHabilitada == true Y saldoPendiente == 0.00?"}
    BAL -->|"No (Sena 50% o Cancelado)"| E409["409 Conflict: Debe saldar el 100%"]
    BAL -->|"Si (Pagado 100%)"| AUDIT["Incrementar descargasRealizadas y ultimaDescargaEn"]
    AUDIT --> STREAM["ObjectStorageService.openStream -> StreamingResponseBody"]
```

---

## 3. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear exclusivamente pruebas bajo `src/test/java/com/analista/mzsublimaciones/` siguiendo `// ARRANGE`, `// ACT`, `// ASSERT` y `should[ExpectedBehavior]_[WhenSpecificCondition]()`:
1. `PackDigitalAdminServiceTest.java`: CRUD `ADMIN`, validación precio libre `BigDecimal`, bloqueo `409` al publicar sin archivo, subida streaming RAR4/RAR5/ZIP/PDF, limpieza de clave previa, rechazo magic bytes/extensiones falsas sin llamar storage y continuidad de archivo ante baja lógica.
2. `PackDigitalDescargaServiceTest.java`: descarga streaming autorizada y auditoría `+1`, continuidad tras baja lógica, rechazo `403` Anti-IDOR ante otro usuario, bloqueo `409` para `SENADO` (50%) / cancelado / `descargaHabilitada = false`, desbloqueo tras saldar, y filtrado de `GET /api/cliente/descargas` sin `archivoDigitalKey` ni `costoFijo`.
3. `ClientePackDescargaControllerTest.java`: pruebas MockMvc verificando streaming real con headers de seguridad (`Content-Disposition`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`) y payload JSON de `/api/cliente/descargas`.
4. Ampliación de `SecurityAccessTest.java`: cobertura RBAC de `/api/admin/packs-digitales`, `/api/cliente/descargas` y descarga real con cookie `HttpOnly` `MZ_AUTH_TOKEN` en `/cliente/packs/descargar/{detalleId}`.

Comando de verificación RED esperado:
```powershell
./mvnw.cmd test "-Dtest=PackDigitalAdminServiceTest,PackDigitalDescargaServiceTest,ClientePackDescargaControllerTest,SecurityAccessTest"
```

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
Implementar en `src/main/`:
1. Migración Flyway **`V3__m04_packs_digitales_descarga.sql`** + evolución de `Producto`, `PedidoItem` y creación de `PedidoItemRepository`.
2. DTOs (`PackDigitalAdminRequest`, `PackDigitalAdminResponse`, `ClienteDescargaDto`).
3. Servicios (`PackDigitalAdminService`, `PackDigitalDescargaService`).
4. Controladores (`AdminPackDigitalController`, `ClientePackDescargaController`).
5. UI Portal `"Mis Descargas Digitales"` en `perfil.js` + estilos en `perfil.css`.

### Fase 4 — TDD REFACTOR & Walkthrough
1. Limpiar duplicación DRY en validación de magic bytes de archivos comprimidos, resolución de propietario `Cliente`/`Usuario` y mapeo `BigDecimal` de saldos en `Pedido`.
2. Ejecutar suite completa `./mvnw.cmd test` confirmando 100% en verde (incluidos `ViewRenderingTest` verificando `/perfil` y `node --check`).
3. Crear `docs/requirements/v3-04-packs-digitales-descarga-segura/walkthrough.md` y actualizar `docs/ROADMAP-MODULOS-MVP-V3.md` a `✅ Completado`.

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **Cargar `.rar`/`.zip` pesados en RAM (`OutOfMemoryError`)** | Fallo de JVM con archivos de decenas/cientos de MB. | Usar estrictamente `BufferedInputStream` con `mark(16)`/`reset()` para leer solo el encabezado mágico y pasar el stream directo a `ObjectStorageService.upload(...)`; descargar vía `StreamingResponseBody`. |
| **Header Injection / caracteres especiales en `Content-Disposition`** | Respuestas HTTP corruptas al descargar archivos con comillas o caracteres especiales en el nombre. | Sanitizar `archivoNombre` eliminando CR/LF, comillas y rutas antes de construir `Content-Disposition: attachment; filename="..."`. |
| **Aislamiento frente a otros endpoints de storage (`TallerDisenoController` / `PublicStorageController`)** | Un empleado o anónimo podría intentar acceder a `private/packs-digitales/`. | `TallerDisenoController` ya restringe estrictamente al prefijo `private/disenos-clientes/` (`400 Bad Request` para packs) y `PublicStorageController` restringe a `public/`. |
| **Convivencia con pedidos `M05` antes de migrar `Pedido` a `BigDecimal`** | Cálculo impreciso entre `double saldoRestante` actual y la regla `saldo_pendiente == 0.00`. | Normalizar saldos en `PackDigitalDescargaService` a `BigDecimal.valueOf(...).setScale(2, RoundingMode.HALF_UP)` exigiendo tanto `descargaHabilitada == true` como `saldoPendiente.compareTo(BigDecimal.ZERO) <= 0` y `pagado == true` (o estado financiero `Pagado`). |
