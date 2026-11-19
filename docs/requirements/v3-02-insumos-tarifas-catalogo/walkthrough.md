# Guía de Verificación y Walkthrough de Aceptación — [M02] Insumos Base, Tarifas Oficiales, Catálogo & Consumibles

**Módulo:** `M02` (`v3-02-insumos-tarifas-catalogo`)  
**Documentos Relacionados:**  
- [`requirement.md`](requirement.md)  
- [`atdd.md`](atdd.md)  
- [`implementation-plan.md`](implementation-plan.md)  
- [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Matriz de Aceptación y Checklist de Criterios

| Criterio / Regla | Descripción | Evidencia Implementada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Flyway `V2` & Seed Oficial 3.4 A y 3.4 B | `V2__m02_insumos_tarifas_catalogo.sql` aplicada con éxito sobre `mz_2026` (versión `v2`), creando `insumos_base`, `movimientos_stock`, `tarifas_estampado`, columnas v3.1 en `productos` y las 10 tarifas oficiales en `DECIMAL(12,2)`. | ✅ Verificado |
| **CA-02** | CRUD `InsumoBase`, reposición y auditoría | `InsumoBaseService` + `InsumoBaseController` (`/api/insumos-base`) con `BigDecimal`, reposición bajo bloqueo `PESSIMISTIC_WRITE`, historial `MovimientoStock(REPOSICION)` y soporte de stock negativo ("A Producir"). | ✅ Verificado |
| **CA-03 / RN-03** | Baja manual de consumibles sin exponer costos | `GET /api/insumos-base/consumibles` (`InsumoConsumibleDto` sin `costoUnitario`) y `POST /api/insumos-base/{id}/consumo` para `ADMIN` y `EMPLEADO`; rechaza no-consumibles (`409`) y cantidades/motivos inválidos (`400`). | ✅ Verificado |
| **CA-04 / RN-04** | Alertas separadas `< 0` vs `0 <= stock <= minimo` | `GET /api/insumos-base/alertas` (`ADMIN`) clasifica sin duplicados `requierenReposicion` (`stockActual < 0`) y `bajoMinimo` (`0 <= stockActual <= stockMinimo`). | ✅ Verificado |
| **CA-05 / RN-05 / RN-06** | Tarifas `SUBLIMACION` / `DTF` y consulta pública | `TarifaEstampadoService` + `TarifaEstampadoController` valida `tramo1 >= tramo2 >= tramo3 > 0`, `entranPorMetro >= 1`, unicidad (`409`) y expone `GET /api/publico/tarifas` sin `costoInsumoTotal`. | ✅ Verificado |
| **CA-06 / RN-07** | Productos v3.1 y portadas en Object Storage | `Producto` extendido manteniendo retrocompatibilidad con los 152 tests previos; `AdminProductoController` + `CatalogoProductoService` suben portadas `PNG`/`JPEG` ($\le 5\text{ MB}$) a `ObjectStorageService(PUBLIC, "portadas")` y limpian portada anterior. | ✅ Verificado |
| **CA-07 / RN-06** | Catálogo público filtrable sin fugas | `GET /api/publico/productos` filtra por `?categoria` y `?tipo`, informa `disponibleBajoProduccion` cuando `stockActual <= 0` y omite `costoFijo` y `archivoDigitalKey`. | ✅ Verificado |

---

## 2. Evidencia de Ciclo TDD (RED $\rightarrow$ GREEN $\rightarrow$ Suite Completa)

### Fase 2 — Evidencia RED (antes de implementar `src/main/`)
```powershell
./mvnw.cmd test "-Dtest=InsumoBaseServiceTest,TarifaEstampadoServiceTest,CatalogoProductoServiceTest,PublicCatalogoControllerTest,SecurityAccessTest"
```
* **Resultado:** `exit code 1` (`BUILD FAILURE` en `testCompile`) por contratos de `M02` aún pendientes de implementar (`InsumoBase`, `MovimientoStock`, `TarifaEstampado`, `InsumoBaseService`, `TarifaEstampadoService`, `CatalogoProductoService`, etc.).

### Fase 3 & 4 — Evidencia GREEN y Suite Completa
```powershell
./mvnw.cmd test "-Dtest=InsumoBaseServiceTest,TarifaEstampadoServiceTest,CatalogoProductoServiceTest,PublicCatalogoControllerTest,SecurityAccessTest"
./mvnw.cmd test
```
* **Suite `M02`:** **70 tests ejecutados**, 0 fallos, 0 errores, 0 omitidos (`CatalogoProductoServiceTest`: 6, `InsumoBaseServiceTest`: 8, `PublicCatalogoControllerTest`: 2, `SecurityAccessTest`: 45, `TarifaEstampadoServiceTest`: 9).
* **Suite Completa del Proyecto:** **198 tests ejecutados**, 0 fallos, 0 errores, 0 omitidos (`BUILD SUCCESS` en 17.144 s), validando además la migración `Flyway v2` en `mz_2026` y el seed oficial de las 10 tarifas.

---

## 3. Archivos Creados y Modificados en `M02`

### Migración Flyway, Enums y Entidades
* [`V2__m02_insumos_tarifas_catalogo.sql`](../../../src/main/resources/db/migration/V2__m02_insumos_tarifas_catalogo.sql)
* [`CategoriaInsumo.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/CategoriaInsumo.java) · [`TipoMovimientoStock.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TipoMovimientoStock.java) · [`TecnicaEstampado.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TecnicaEstampado.java) · [`TipoProducto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TipoProducto.java) · [`CategoriaProducto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/CategoriaProducto.java)
* [`InsumoBase.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/InsumoBase.java) · [`MovimientoStock.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/MovimientoStock.java) · [`TarifaEstampado.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TarifaEstampado.java) · [`Producto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Producto.java)

### Repositorios, DTOs, Servicios, Controladores y Seguridad
* [`InsumoBaseRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/InsumoBaseRepository.java) · [`MovimientoStockRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/MovimientoStockRepository.java) · [`TarifaEstampadoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/TarifaEstampadoRepository.java) · [`ProductoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/ProductoRepository.java)
* DTOs: `InsumoBaseRequest`, `InsumoBaseResponse`, `InsumoConsumibleDto`, `ConsumoInsumoRequest`, `ReposicionInsumoRequest`, `MovimientoStockResponse`, `AlertasStockResponse`, `TarifaEstampadoRequest`, `TarifaEstampadoAdminDto`, `TarifaPublicaDto`, `ProductoAdminRequest`, `ProductoAdminResponse`, [`ProductoPublicDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/ProductoPublicDto.java)
* [`InsumoBaseService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/InsumoBaseService.java) · [`TarifaEstampadoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/TarifaEstampadoService.java) · [`CatalogoProductoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/CatalogoProductoService.java)
* [`InsumoBaseController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/InsumoBaseController.java) · [`TarifaEstampadoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/TarifaEstampadoController.java) · [`AdminProductoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/AdminProductoController.java) · [`PublicProductoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PublicProductoController.java)
* [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java)

### Suites de Prueba AAA
* [`InsumoBaseServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/InsumoBaseServiceTest.java)
* [`TarifaEstampadoServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/TarifaEstampadoServiceTest.java)
* [`CatalogoProductoServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/CatalogoProductoServiceTest.java)
* [`PublicCatalogoControllerTest.java`](../../../src/test/java/com/analista/mzsublimaciones/PublicCatalogoControllerTest.java)
* [`SecurityAccessTest.java`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java)
