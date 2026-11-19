# Requerimiento de Negocio — [M02] Insumos Base, Tarifas Oficiales, Catálogo & Consumibles

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M02` |
| **Module Slug** | `v3-02-insumos-tarifas-catalogo` |
| **Referencias Spec / ADR** | `RF02`, `RF11` (base), `RNF01`, `RNF04`, `ADR-001.2`, `ADR-001.4` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | `ADMIN` (gestión completa), `EMPLEADO` (consumibles sin costos), `CLIENTE` / Público (catálogo y tarifas sin costos) |
| **Dependencias** | `M01` (`✅ Completado`) |
| **Módulo Funcional** | Inventario Real (`InsumoBase`), Tarifas Oficiales de Estampado, Consumibles y Catálogo v3.1 |

---

## 2. Historias de Usuario

1. **Como** Administrador (`ADMIN`) de MZ Sublimaciones,  
   **necesito** gestionar el inventario real en `InsumoBase` (prendas por talle/color, tazas y consumibles), administrar las tarifas oficiales de estampado (`SUBLIMACION` 3 tramos y `DTF`) en `BigDecimal`, gestionar productos v3 (`FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`) y subir sus portadas a `ObjectStorageService` público sin Base64,  
   **para** mantener costos exactos, evitar fugas de información contable y preparar el catálogo para el motor de precios y pedidos.

2. **Como** Empleado de taller (`EMPLEADO`),  
   **necesito** consultar el listado de consumibles (resmas, botellas de tinta, rollos DTF) y registrar bajas manuales por unidad cerrada con trazabilidad en `MovimientoStock`,  
   **para** descontar el uso real de materiales del taller sin visualizar `costoUnitario` ni márgenes financieros.

3. **Como** Cliente (`CLIENTE` / visitante),  
   **necesito** explorar el catálogo público filtrable por categoría (`TEXTIL`, `TAZA`, `DIGITAL`) y tipo (`FISICO_LISO`, `FISICO_PERSONALIZADO`, `DIGITAL_PACK`), así como consultar las tarifas vigentes por técnica (`SUBLIMACION` / `DTF`) sin ver costos internos del taller,  
   **para** conocer opciones, disponibilidad ("A Producir") y precios reales antes de personalizar o agregar al carrito.

---

## 3. Criterios de Aceptación

1. **CA-01 (Esquema Flyway `V2` & Seed Oficial):**
   - Migración SQL idempotente `V2__m02_insumos_tarifas_catalogo.sql` (compatible tanto con base vacía como con `mz_2026` preexistente, sin `DELIMITER` ni procedimientos almacenados).
   - Crea tablas `insumos_base`, `movimientos_stock`, `tarifas_estampado` y añade las columnas v3.1 (`tipo`, `categoria_comercial`, `tecnica_default`, `precio_fijo`, `costo_fijo`, `archivo_digital_key`, `imagen_portada_url`, `insumo_base_id`, `activo`) a `productos`.
   - Siembra de forma idempotente (`INSERT IGNORE`) las **10 filas exactas** de las tablas oficiales 3.4 A y 3.4 B en `DECIMAL(12,2)`:

   **Matriz 3.4 A — Textil Sublimación (`SUBLIMACION`):**
   | Nombre Estampa | Medida (cm) | Costo Insumo Total | Precio 1-4 (`precio_tramo_1`) | Precio 5-9 (`precio_tramo_2`) | Precio 10+ (`precio_tramo_3`) |
   | :--- | :--- | :---: | :---: | :---: | :---: |
   | `Logo bolsillo` | `8 x 8` | `8542.00` | `11000.00` | `9500.00` | `9000.00` |
   | `Logo chico` | `10 x 10` | `8567.00` | `11000.00` | `9500.00` | `9000.00` |
   | `Media hoja` | `21 x 14.8` | `8710.00` | `11200.00` | `9700.00` | `9200.00` |
   | `Hoja A4 completa` | `21 x 29.7` | `8920.00` | `11500.00` | `10000.00` | `9500.00` |
   | `Frente + espalda` | `2 hojas A4` | `11840.00` | `15000.00` | `13500.00` | `12800.00` |

   **Matriz 3.4 B — Textil DTF (`DTF`):**
   | Nombre Estampa | Medida (cm) | `entran_por_metro` | Costo Insumo Total | Precio Final (`precio_tramo_1`) |
   | :--- | :--- | :---: | :---: | :---: |
   | `Logo chico` | `10 x 10` | `12` | `13917.00` | `17375.00` |
   | `Pecho / A4` | `21 x 30` | `6` | `15833.00` | `20250.00` |
   | `Grande` | `28 x 35` | `4` | `17750.00` | `23125.00` |
   | `Espalda` | `40 x 50` | `2` | `23500.00` | `31750.00` |
   | `Pedido mínimo (1 remera = 1m)` | `1m completo` | `1` | `35000.00` | `49000.00` |

2. **CA-02 (CRUD `InsumoBase`, Reposición y Movimientos):**
   - Endpoints `ADMIN` en `/api/insumos-base` (`GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` como baja lógica `activo = false`).
   - Valida `nombre` obligatorio, `categoria` obligatoria, `costoUnitario >= 0.00` y `stockMinimo >= 0`. Admite explícitamente `stockActual < 0` en apoyo a la política `"A Producir"`.
   - Endpoint `POST /api/insumos-base/{id}/reposicion` (`ADMIN`): suma `cantidad > 0` usando bloqueo pesimista `PESSIMISTIC_WRITE`, registra `MovimientoStock` con `tipo = REPOSICION`, `cantidadDelta = +cantidad`, `stockResultante`, `motivo` y usuario autenticado.
   - Endpoint `GET /api/insumos-base/{id}/movimientos` (`ADMIN`): devuelve el historial ordenado de movimientos del insumo.

3. **CA-03 (Baja Manual de Consumibles por `ADMIN` o `EMPLEADO`):**
   - `GET /api/insumos-base/consumibles`: accesible para `ADMIN` y `EMPLEADO`, retorna `List<InsumoConsumibleDto>` con insumos activos donde `esConsumible == true` y **excluyendo el campo `costoUnitario`**.
   - `POST /api/insumos-base/{id}/consumo`: accesible para `ADMIN` y `EMPLEADO`. Valida `cantidad > 0` y `motivo` obligatorio (`400 Bad Request`). Rechaza con `409 Conflict` si el insumo está inactivo o si `esConsumible == false`. Descuenta `stockActual` bajo `PESSIMISTIC_WRITE` y registra `MovimientoStock(BAJA_CONSUMIBLE)` con `cantidadDelta = -cantidad`, `stockResultante` y el `Usuario` responsable.

4. **CA-04 (Alertas de Stock para `ADMIN`):**
   - `GET /api/insumos-base/alertas` (`ADMIN` exclusivo) evalúa únicamente insumos con `activo == true` y devuelve `AlertasStockResponse` dividido en:
     - `requierenReposicion`: insumos con `stockActual < 0` (política `"A Producir"`).
     - `bajoMinimo`: insumos con `0 <= stockActual <= stockMinimo` (condición inclusiva `<=`).

5. **CA-05 (CRUD Tarifas de Estampado y Consulta Pública):**
   - Endpoints `ADMIN` en `/api/admin/tarifas` (`GET`, `POST`, `PUT /{id}`, `DELETE /{id}` baja lógica `activo = false`).
   - Valida: `tecnica != null && tecnica != NONE`, `nombreEstampa` obligatorio, `medidaCm` obligatorio, `costoInsumoTotal > 0`.
   - Para `SUBLIMACION`: exige `precioTramo1 >= precioTramo2 >= precioTramo3 > 0`.
   - Para `DTF`: exige `entranPorMetro != null && entranPorMetro >= 1` y `precioTramo1 > 0`.
   - Unicidad case-insensitive `(tecnica, nombreEstampa)` entre registros activos/existentes $\rightarrow$ `409 Conflict`.
   - Endpoint público `GET /api/publico/tarifas` (filtro opcional `?tecnica=SUBLIMACION|DTF`): retorna `List<TarifaPublicaDto>` solo de tarifas activas **sin `costoInsumoTotal`**.

6. **CA-06 (Evolución de `Producto` v3.1 y Portada en Object Storage):**
   - `Producto` incorpora `tipo` (`TipoProducto`), `categoriaComercial` (`CategoriaProducto`), `tecnicaDefault` (`TecnicaEstampado`), `precioFijo` (`BigDecimal`), `costoFijo` (`BigDecimal`), `archivoDigitalKey`, `imagenPortadaUrl`, `insumoBase` (`@ManyToOne` nullable) y `activo` (`boolean`, default `true`).
   - Preserva retrocompatibilidad total con `InsumoService`, `ProductoRepository`, `Producto.getPrecioEfectivo(int)` y los 152 tests existentes.
   - Endpoints `ADMIN` en `/api/admin/productos` (`GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` baja lógica `activo = false`).
   - Endpoint `POST /api/admin/productos/{id}/portada`: valida archivo no vacío, tamaño $\le 5\text{ MB}$ y magic bytes reales `PNG` o `JPEG` (`400 Bad Request` si es inválido). Almacena vía `ObjectStorageService.upload(StorageVisibility.PUBLIC, "portadas", ...)` y elimina de forma idempotente la portada previa si corresponde a una clave de `public/portadas/`.

7. **CA-07 (Catálogo Público Filtrable):**
   - `GET /api/publico/productos` admite filtros opcionales `?categoria=TEXTIL|TAZA|DIGITAL` y `?tipo=FISICO_LISO|FISICO_PERSONALIZADO|DIGITAL_PACK`.
   - Retorna productos activos y publicados; si `producto.getInsumoBase() != null` y `insumoBase.getStockActual() <= 0`, calcula `disponibleBajoProduccion = true` (alineado a política `"A Producir"` sin ocultar personalizables por falta de stock). Nunca expone `costoFijo` ni `archivoDigitalKey`.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

* **RN-01 (Precisión Contable `BigDecimal`):** Todo campo de precio y costo en `InsumoBase`, `TarifaEstampado` y nuevos campos de `Producto` utiliza `BigDecimal` con escala de 2 decimales (`RoundingMode.HALF_UP`) y `DECIMAL(12,2)` en MySQL.
* **RN-02 (Stock Negativo Permitido / "A Producir"):** `InsumoBase.stockActual` admite valores negativos tanto tras bajas como en reposiciones parciales, permitiendo contabilizar deuda física de stock hasta reponer.
* **RN-03 (Baja Exclusiva de Consumibles en Taller):** Un `EMPLEADO` solo puede registrar bajas manuales sobre insumos marcados `esConsumible == true`; las prendas y tazas se descuentan automáticamente vía flujo de pedidos (`M05`/`M06`) o se ajustan desde `ADMIN`.
* **RN-04 (Condición Inclusiva de Stock Mínimo):** Un insumo con `stockActual == stockMinimo` (y `>= 0`) pertenece a `bajoMinimo`; un insumo con `stockActual < 0` pertenece a `requierenReposicion` (no se duplica en ambas listas).
* **RN-05 (Consistencia de Escalas en Sublimación):** En tarifas `SUBLIMACION`, el precio mayorista no puede superar al semi-mayorista ni éste al minorista (`precioTramo1 >= precioTramo2 >= precioTramo3 > 0`).
* **RN-06 (Cero Fuga de Costos Internos):** Los endpoints accesibles por `EMPLEADO` (`/api/insumos-base/consumibles`) y por público/clientes (`/api/publico/tarifas`, `/api/publico/productos`) utilizan DTOs dedicados que omiten por completo `costoUnitario`, `costoInsumoTotal`, `costoFijo` y `archivoDigitalKey`.
* **RN-07 (Seguridad de Portadas sin Base64):** Las nuevas portadas de catálogo subidas por `/api/admin/productos/{id}/portada` validan firma binaria real (`PNG`/`JPEG`) y se persisten en `ObjectStorageService` bajo `public/portadas/`.

---

## 5. Requerimientos No Funcionales y Restricciones Técnicas

1. **Concurrencia en Inventario:** `InsumoBaseRepository.findByIdForUpdate(Long id)` aplica `@Lock(LockModeType.PESSIMISTIC_WRITE)` para todas las operaciones de reposición y baja de consumibles.
2. **Retrocompatibilidad:** La evolución de `Producto` y `PublicProductoController` debe mantener 100% verdes los **152 tests existentes** (incluidos `InsumoCategoryTest`, `PublicacionInsumoTest`, `ProductoPrecioTest`, `CheckoutServiceTest`, `PedidoServiceTest`, `SecurityAccessTest` y `ViewRenderingTest`).
3. **RBAC:** `/api/insumos-base/consumibles` y `/api/insumos-base/{id}/consumo` permiten `ADMIN` y `EMPLEADO`; el resto de `/api/insumos-base/**` y `/api/admin/**` requieren `ROLE_ADMIN`.
