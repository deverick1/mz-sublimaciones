# Walkthrough de Verificación — [M12] Persistencia de Posición/Rotación (`V6`) + Taller (`M07`)

**Módulo:** `M12` (`v3-12-persistencia-posicion-taller-v6`)  
**Estado:** ✅ **Completado (TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR verificado — esperando aprobación para `M13`)**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md`](../../GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Migración Flyway `V6` y Entidad JPA (`CA-01`)
- [**`V6__m12_editor_geometria_estampa.sql`**](../../../src/main/resources/db/migration/V6__m12_editor_geometria_estampa.sql): migración MySQL idempotente (`information_schema.COLUMNS`) que añade las 6 columnas anulables `pos_x_pct DECIMAL(6,2)`, `pos_y_pct DECIMAL(6,2)`, `angulo_grados DECIMAL(6,2) DEFAULT 0.00`, `ancho_cm DECIMAL(6,2)`, `alto_cm DECIMAL(6,2)` y `dpi_calculado INT` sobre `detalle_pedido_archivos` (aplicada correctamente sobre `mz_2026` a versión `v6`).
- [**`DetallePedidoArchivo.java`**](../../../src/main/java/com/analista/mzsublimaciones/Model/DetallePedidoArchivo.java): mapea los 6 nuevos campos con precisión `6` y escala `2`.

### Validación, Checkout y Cola de Taller sin Fuga Financiera (`CA-02`, `CA-03`)
- [**`CheckoutArchivoRequest.java`**](../../../src/main/java/com/analista/mzsublimaciones/Dto/CheckoutArchivoRequest.java) & [**`TallerArchivoDto.java`**](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerArchivoDto.java): records ampliados con constructores sobrecargados retrocompatibles de `5` y `7` parámetros respectivamente (más `@JsonInclude(NON_NULL)` en `TallerArchivoDto`).
- [**`PedidoAcreditacionSupport.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoAcreditacionSupport.java), [**`CheckoutProService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/CheckoutProService.java) & [**`PedidoPresencialService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoPresencialService.java): validan límites geométricos (`posXPct/Y ∈ [0,100]`, `anguloGrados ∈ [-180,180]`, `anchoCm/altoCm ∈ (0,200]`, `dpiCalculado ∈ [0,10000]`) devolviendo `400 BAD_REQUEST` si están fuera de rango, y persisten valores normalizados (`scale=2`, `HALF_UP`).
- [**`TallerPedidoService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java): mapea la geometría escalada dentro de `TallerArchivoDto` en `GET /api/pedidos/taller/{id}` manteniendo estrictamente ocultos los costos al `Rol.EMPLEADO` (`RNF01`).

### Checkout Frontend y Cajón de Taller `/admin` (`CA-04`, `CA-05`)
- [**`carrito-estado.js`**](../../../src/main/resources/static/js/modulos/carrito-estado.js): `extraerArchivosV3Item` extrae `contentType*`, `tamanoBytes*` y `geometria*` (`posXPct`, `posYPct`, `anguloGrados`, `anchoCm`, `altoCm`, `dpiCalculado`) hacia el payload de `POST /api/publico/checkout/mercadopago`, conservando compatibilidad íntegra con `CartStorageQuotaTest`.
- [**`pedidos.js`**](../../../src/main/resources/static/js/pedidos.js): añade `cargarEspecificacionesTaller(p.id)` en el cajón del pedido para mostrar `Cara`, `Posición X/Y %`, `Rotación °`, `Medida cm`, `DPI` y enlace seguro de descarga mediante creación pura de nodos DOM + `textContent`.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de la suite Maven tras todos los cambios (`./mvnw.cmd test`, validando `7` migraciones Flyway hasta `v6`):

```text
Tests run: 484, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 20.812 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`EditorGeometriaTallerM12Test`](../../../src/test/java/com/analista/mzsublimaciones/EditorGeometriaTallerM12Test.java) *(nuevo M12)* | `14` | ✅ 0 fallos | Persistencia normalizada en `CheckoutProService`, rechazo parametrizado (`9` casos) `400 BAD_REQUEST`, exposición en `TallerPedidoService` + `TallerPedidoController` sin costos al `EMPLEADO`, extracción en `carrito-estado.js`, presencia SQL `V6` y `pedidos.js` XSS-safe. |
| [`CheckoutProServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/CheckoutProServiceTest.java) + [`PedidoPresencialServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/PedidoPresencialServiceTest.java) | `26` | ✅ 0 fallos | Retrocompatibilidad total en checkout online y mostrador presencial. |
| [`TallerPedidoServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/TallerPedidoServiceTest.java) + [`TallerPedidoControllerTest`](../../../src/test/java/com/analista/mzsublimaciones/TallerPedidoControllerTest.java) | `25` | ✅ 0 fallos | Máquina de estados de taller, bloqueo saldo pendiente y contratos JSON. |
| [`CartStorageQuotaTest`](../../../src/test/java/com/analista/mzsublimaciones/CartStorageQuotaTest.java) + [`ViewRenderingTest`](../../../src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) | `34` | ✅ 0 fallos | Cuota `localStorage`, vistas Thymeleaf y `node --check` sobre los **`18`** scripts JS. |
| Resto de suites (`M01`–`M11` y legado) | `385` | ✅ 0 fallos | Cero regresiones globales (`484/484` en verde). |

---

## 3. Criterio de Aceptación y Stop Gate

| Criterio | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` Flyway `V6` y JPA `DetallePedidoArchivo` | ✅ | `V6__m12_editor_geometria_estampa.sql` aplicado en `mz_2026` (`v6`) + `DetallePedidoArchivo.java` |
| `CA-02` Validación rangos y persistencia Checkout | ✅ | `PedidoAcreditacionSupport.validarGeometriaArchivo` + `toDetalleArchivoEntity` |
| `CA-03` Taller DTO/Service sin fuga financiera (`RNF01`) | ✅ | `TallerArchivoDto` (`NON_NULL`) + `TallerPedidoService` |
| `CA-04` Payload Frontend Checkout (`carrito-estado.js`) | ✅ | `extraerArchivosV3Item` + `EditorGeometriaTallerM12Test` + `CartStorageQuotaTest` |
| `CA-05` Panel `/admin` Guía de Taller (`pedidos.js`) | ✅ | `cargarEspecificacionesTaller` con DOM seguro (`textContent`) |

⏸️ **STOP GATE:** Módulo `M12` finalizado al 100%. En espera de confirmación explícita del usuario para iniciar el módulo **`M13` (`v3-13-verificacion-e2e-responsive-editor`)**.
