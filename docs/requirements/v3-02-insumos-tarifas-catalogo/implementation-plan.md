# Plan de Implementación Técnica — [M02] Insumos Base, Tarifas Oficiales, Catálogo & Consumibles

**Módulo:** `M02` (`v3-02-insumos-tarifas-catalogo`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M02`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M02)

| Componente | Estado Actual Inspeccionado | Brecha a Resolver en `M02` |
| :--- | :--- | :--- |
| Migraciones Flyway (`db/migration/`) | Solo existe `V1__m01_fundacion_seguridad_cliente_usuario.sql`. | Crear `V2__m02_insumos_tarifas_catalogo.sql` idempotente creando `insumos_base`, `movimientos_stock`, `tarifas_estampado`, columnas v3.1 en `productos` y el seed `INSERT IGNORE` de las 10 tarifas oficiales (Matrices 3.4 A y 3.4 B). |
| Inventario (`InsumoBase` / `MovimientoStock`) | No existen las entidades ni repositorios separados; todo vivía mezclado en `Producto`. | Crear enums (`CategoriaInsumo`, `TipoMovimientoStock`), entidades `InsumoBase` (`BigDecimal`) y `MovimientoStock`, repositorios con `PESSIMISTIC_WRITE`, servicio `InsumoBaseService` y `InsumoBaseController` (`/api/insumos-base/**`). |
| Tarifas Oficiales (`TarifaEstampado`) | No existe tabla ni CRUD de tarifas por técnica (`SUBLIMACION` 3 tramos y `DTF`). | Crear enum `TecnicaEstampado`, entidad `TarifaEstampado`, `TarifaEstampadoRepository`, `TarifaEstampadoService` y `TarifaEstampadoController` (`/api/admin/tarifas` y `/api/publico/tarifas` sin costos). |
| [`Producto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Producto.java) & [`ProductoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/ProductoRepository.java) | Solo tiene flags booleanos (`personalizable`, `basico`, `disenoListo`, `remera`, `taza`), `precio` (`double`) y `foto` Base64. | Añadir enums/campos v3 (`tipo`, `categoriaComercial`, `tecnicaDefault`, `precioFijo`, `costoFijo`, `archivoDigitalKey`, `imagenPortadaUrl`, `insumoBase`, `activo`) conservando constructores/getters previos para no romper tests legados; añadir query filtrable en `ProductoRepository`. |
| [`InsumoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/InsumoService.java) | Gestiona únicamente el flujo legado `Producto` + `InsumoRequest`. | Mantener `InsumoService` intacto por retrocompatibilidad y agregar `CatalogoProductoService` + `AdminProductoController` (`/api/admin/productos`) con subida segura de portadas a `ObjectStorageService` (`PUBLIC / portadas`). |
| [`PublicProductoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PublicProductoController.java) & [`ProductoPublicDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/ProductoPublicDto.java) | `GET /api/publico/productos` no filtra por categoría/tipo y oculta productos sin stock (`stock > 0`). | Añadir filtros opcionales `?categoria` y `?tipo`, delegar en `CatalogoProductoService` (manteniendo constructor compatible o fallback limpio), exponer `disponibleBajoProduccion` y ocultar costos. |
| [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) | No contempla `/api/insumos-base/**`. | Autorizar `GET /api/insumos-base/consumibles` y `POST /api/insumos-base/*/consumo` para `hasAnyRole("ADMIN", "EMPLEADO")`, y el resto de `/api/insumos-base/**` exclusivamente para `hasRole("ADMIN")`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Modelo Entidad-Relación de `M02`
```mermaid
erDiagram
    INSUMOS_BASE ||--o{ MOVIMIENTOS_STOCK : "registra"
    USUARIOS ||--o{ MOVIMIENTOS_STOCK : "ejecuta"
    INSUMOS_BASE ||--o{ PRODUCTOS : "respalda stock"

    INSUMOS_BASE {
        bigint id PK
        string nombre
        string categoria
        string talle
        string color
        int stock_actual "Permite negativos (A Producir)"
        int stock_minimo
        decimal costo_unitario "DECIMAL(12,2)"
        boolean es_consumible
        boolean activo
    }

    MOVIMIENTOS_STOCK {
        bigint id PK
        bigint insumo_base_id FK
        string tipo "VENTA | CANCELACION | REPOSICION | BAJA_CONSUMIBLE | AJUSTE"
        int cantidad_delta
        int stock_resultante
        int pedido_id "Nullable"
        string motivo
        bigint usuario_id FK
        datetime fecha
    }

    TARIFAS_ESTAMPADO {
        bigint id PK
        string tecnica "SUBLIMACION | DTF"
        string nombre_estampa
        string medida_cm
        int entran_por_metro "Nullable"
        decimal costo_insumo_total "DECIMAL(12,2)"
        decimal precio_tramo_1 "DECIMAL(12,2)"
        decimal precio_tramo_2 "Nullable"
        decimal precio_tramo_3 "Nullable"
        boolean activo
    }

    PRODUCTOS {
        int id PK
        string nombre
        string tipo "FISICO_LISO | FISICO_PERSONALIZADO | DIGITAL_PACK"
        string categoria_comercial "TEXTIL | TAZA | DIGITAL"
        string tecnica_default "SUBLIMACION | DTF | NONE"
        decimal precio_fijo "DECIMAL(12,2)"
        decimal costo_fijo "DECIMAL(12,2)"
        string archivo_digital_key
        string imagen_portada_url
        bigint insumo_base_id FK
        boolean activo
    }
```

### 2.2. Flujos Críticos de `M02` (Baja de Consumible y Subida de Portada)
```mermaid
sequenceDiagram
    autonumber
    actor Emp as "EMPLEADO"
    participant Ctrl as "InsumoBaseController"
    participant Svc as "InsumoBaseService"
    participant Repo as "InsumoBaseRepository (PESSIMISTIC_WRITE)"
    participant Mov as "MovimientoStockRepository"

    Emp->>Ctrl: "POST /api/insumos-base/{id}/consumo (cantidad, motivo)"
    Ctrl->>Svc: "registrarBajaConsumible(id, req, email)"
    Svc->>Repo: "findByIdForUpdate(id)"
    Repo-->>Svc: "InsumoBase bloqueado"
    Svc->>Svc: "Validar esConsumible == true, activo, cantidad > 0"
    Svc->>Repo: "save(stockActual - cantidad)"
    Svc->>Mov: "save(MovimientoStock BAJA_CONSUMIBLE, -cantidad, usuario)"
    Svc-->>Ctrl: "InsumoConsumibleDto (sin costoUnitario)"
    Ctrl-->>Emp: "200 OK"
```

```mermaid
sequenceDiagram
    autonumber
    actor Adm as "ADMIN"
    participant PCtrl as "AdminProductoController"
    participant PSvc as "CatalogoProductoService"
    participant Store as "ObjectStorageService"
    participant PRepo as "ProductoRepository"

    Adm->>PCtrl: "POST /api/admin/productos/{id}/portada (MultipartFile)"
    PCtrl->>PSvc: "actualizarPortada(id, file)"
    PSvc->>PSvc: "Validar tamaño <= 5MB y magic bytes PNG/JPEG"
    PSvc->>Store: "upload(PUBLIC, portadas, ...)"
    Store-->>PSvc: "ObjectUploadResult(key, publicUrl)"
    PSvc->>PRepo: "save(imagenPortadaUrl = publicUrl)"
    PSvc->>Store: "deleteIfExists(clavePortadaAnterior)"
    PSvc-->>PCtrl: "ProductoAdminResponse"
    PCtrl-->>Adm: "200 OK"
```

---

## 3. Plan de Ejecución TDD por Fases (Post-Aprobación)

### Fase 2: TDD RED (Tests Primero bajo Patrón AAA)
Antes de editar código de producción en `src/main/`, se escribirán/actualizarán los tests bajo estructura `// ARRANGE`, `// ACT`, `// ASSERT`, nomenclatura `should..._when...()`, `@ParameterizedTest` y `assertThrows` con `HttpStatus` + mensaje exacto:
1. `src/test/java/com/analista/mzsublimaciones/InsumoBaseServiceTest.java` (alta, reposición, baja de consumible, rechazo `409` en no-consumibles, validaciones `400`, clasificación alertas `< 0` vs `<=`).
2. `src/test/java/com/analista/mzsublimaciones/TarifaEstampadoServiceTest.java` (validación del seed oficial 3.4 A/B, alta/edición Sublimación y DTF, rechazo de tramos invertidos `400`, duplicado `409`).
3. `src/test/java/com/analista/mzsublimaciones/CatalogoProductoServiceTest.java` (CRUD producto v3, subida de portada PNG/JPEG válida a `PUBLIC/portadas`, borrado idempotente de portada previa, rechazo `400` formato/tamaño, filtrado público y bandera `disponibleBajoProduccion`).
4. `src/test/java/com/analista/mzsublimaciones/PublicCatalogoControllerTest.java` (`MockMvc` validando `GET /api/publico/tarifas` sin `costoInsumoTotal` y `GET /api/publico/productos?categoria=...&tipo=...` sin `costoFijo` ni `archivoDigitalKey`).
5. Ampliación de `src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java` con matriz RBAC de `/api/insumos-base/**`, `/api/admin/tarifas`, `/api/admin/productos` y aserción de que `GET /api/insumos-base/consumibles` como `EMPLEADO` omite `"costoUnitario"`.

* **Comando de Evidencia RED:**
  ```powershell
  ./mvnw.cmd test "-Dtest=InsumoBaseServiceTest,TarifaEstampadoServiceTest,CatalogoProductoServiceTest,PublicCatalogoControllerTest,SecurityAccessTest"
  ```

### Fase 3: TDD GREEN (Implementación Mínima Viable)
1. **Flyway `V2`:** Crear `src/main/resources/db/migration/V2__m02_insumos_tarifas_catalogo.sql` idempotente + seed oficial 3.4 A/B.
2. **Modelos y Repositorios:** Enums (`CategoriaInsumo`, `TipoMovimientoStock`, `TecnicaEstampado`, `TipoProducto`, `CategoriaProducto`), `InsumoBase`, `MovimientoStock`, `TarifaEstampado`, evolución retrocompatible de `Producto` y sus repositorios.
3. **DTOs y Servicios:** `InsumoBaseService`, `TarifaEstampadoService`, `CatalogoProductoService` y sus DTOs separados (Admin vs Empleado/Público).
4. **Controladores y Seguridad:** `InsumoBaseController`, `TarifaEstampadoController`, `AdminProductoController`, evolución de `PublicProductoController` y reglas `SecurityConfig`.

### Fase 4: TDD REFACTOR & Cierre de Módulo
1. Revisar eliminación de código duplicado (DRY en validadores de magic bytes de imagen reutilizable con `M03`/`DisenoService`, helpers de mapeo a DTO).
2. Ejecutar suite completa `./mvnw.cmd test` verificando 0 fallos (y verificar migración `V2` + 10 tarifas oficiales en `mz_2026`).
3. Generar `docs/requirements/v3-02-insumos-tarifas-catalogo/walkthrough.md`.
4. Actualizar [`docs/ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) marcando `M02` como `✅ Completado`.

---

## 4. Riesgos y Mitigaciones

| Riesgo | Impacto | Mitigación |
| :--- | :--- | :--- |
| Cambios en `Producto` o `PublicProductoController` rompen tests o pantallas actuales (`stock.js`, `catalogo.js`) | Fallos en `InsumoCategoryTest`, `PublicacionInsumoTest`, `ProductoPrecioTest` o catálogo actual. | Mantener todos los campos/métodos previos de `Producto` y `InsumoService`; la evolución del DTO público agrega campos opcionales sin eliminar los existentes. |
| Flyway `V2` sobre esquema `mz_2026` existente | Error de DDL o duplicación de seed al reiniciar contexto de tests. | Consultas a `information_schema` antes de `ALTER TABLE`, índice único en `(tecnica, nombre_estampa)` y `INSERT IGNORE` en el seed oficial. |
| Exposición accidental de `costoUnitario` o `costoFijo` en serialización Jackson | Fuga de márgenes a `EMPLEADO` o público. | Usar records DTO independientes (`InsumoConsumibleDto`, `TarifaPublicaDto`, `ProductoPublicDto`) que no declaran propiedades de costo, validado por tests JSON. |
