# Walkthrough de Verificación — [M03] Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización

**Módulo:** `M03` (`v3-03-motor-precios-carrito-personalizacion`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-19`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Backend Contable, Personalización Privada y Seguridad
- **Enums de dominio (`Model/`):** [`TramoSublimacion`](../../../src/main/java/com/analista/mzsublimaciones/Model/TramoSublimacion.java) (`NINGUNO`, `TRAMO_1_MINORISTA`, `TRAMO_2_SEMI_MAYORISTA`, `TRAMO_3_MAYORISTA`) y [`CaraDiseno`](../../../src/main/java/com/analista/mzsublimaciones/Model/CaraDiseno.java) (`UNICA`, `FRENTE`, `ESPALDA`).
- **DTOs segregados (`Dto/`):**
  - Cotización de entrada: [`CotizacionCarritoRequest`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionCarritoRequest.java), [`CotizacionItemRequest`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionItemRequest.java).
  - Respuesta pública (cero campos de costo ni ganancia): [`CotizacionCarritoPublicaResponse`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionCarritoPublicaResponse.java), [`CotizacionItemPublicoDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionItemPublicoDto.java).
  - Snapshot contable interno para `M05`/`M06`/`M08`: [`CotizacionCarritoInterna`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionCarritoInterna.java), [`CotizacionItemInterno`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CotizacionItemInterno.java).
  - Subida de diseños y variantes públicas: [`DisenoClienteUploadResponse`](../../../src/main/java/com/analista/mzsublimaciones/Dto/DisenoClienteUploadResponse.java), [`DisenoDobleCaraResponse`](../../../src/main/java/com/analista/mzsublimaciones/Dto/DisenoDobleCaraResponse.java), [`InsumoVariantePublicaDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/InsumoVariantePublicaDto.java).
- **Motor Oficial de Precios ([`PricingEngineService`](../../../src/main/java/com/analista/mzsublimaciones/Service/PricingEngineService.java)):**
  - Ejecución en dos pasadas íntegramente en **`BigDecimal`** (escala 2, `RoundingMode.HALF_UP`).
  - **Acumulación $Q_{\text{sub}}$:** suma únicamente prendas `FISICO_PERSONALIZADO` + `TEXTIL` con tarifa `SUBLIMACION` mezclando talles, colores y tamaños de estampa (`1-4`, `5-9`, `10+`), excluyendo estrictamente `DTF`, `TAZA`, `FISICO_LISO` y `DIGITAL_PACK`.
  - Calcula ahorro por línea/tramo, bandera `requiereDosCaras` para `"Frente + espalda"`, `disponibleBajoProduccion` (sin bloquear compras sin stock físico) y Seña 50% universal con suma exacta al total (`montoSena50 + saldoRestanteConSena50 == total`).
- **Subida Privada y Streaming Taller ([`DisenoClienteService`](../../../src/main/java/com/analista/mzsublimaciones/Service/DisenoClienteService.java), [`DisenoUploadController`](../../../src/main/java/com/analista/mzsublimaciones/Controller/DisenoUploadController.java), [`TallerDisenoController`](../../../src/main/java/com/analista/mzsublimaciones/Controller/TallerDisenoController.java)):**
  - Persiste archivos `PNG`, `JPEG` y `PDF` ($\le 10\text{ MB}$, magic bytes reales, límites de píxeles) en `ObjectStorageService` con `StorageVisibility.PRIVATE` bajo `"disenos-clientes"`.
  - Nuevo endpoint `POST /api/publico/disenos/upload-doble-cara` con limpieza automática (`deleteIfExists`) de `FRENTE` si falla `ESPALDA`.
  - Bloquea lecturas `private/` desde `/api/publico/disenos/{clave}` (`403 Forbidden`) y expone `GET /api/pedidos/disenos/privado?storageKey=...` vía `StreamingResponseBody` restringido a `ADMIN`/`EMPLEADO` y exclusivamente al prefijo `private/disenos-clientes/`.
- **Endpoints Públicos de Carrito y Variantes ([`PublicCarritoController`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PublicCarritoController.java), [`InsumoBaseService`](../../../src/main/java/com/analista/mzsublimaciones/Service/InsumoBaseService.java)):**
  - `POST /api/publico/carrito/cotizar` y `GET /api/publico/insumos-disponibles` omiten todo costo, stock numérico y consumibles internos.

### Storefront UI & Vanilla JS Modular (`CA-07`)
- Configurador guiado en [`modal-detalle-producto.html`](../../../src/main/resources/templates/componentes/modal-detalle-producto.html), [`detalle-producto.js`](../../../src/main/resources/static/js/modulos/detalle-producto.js), [`catalogo.js`](../../../src/main/resources/static/js/modulos/catalogo.js) y [`tienda.css`](../../../src/main/resources/static/css/tienda.css): técnica (`SUBLIMACION`/`DTF`), variantes reales/bajo producción, tarifas de estampa, subida simple (`UNICA`) o doble (`FRENTE` + `ESPALDA`) sin Base64 en `localStorage`.
- Carrito dinámico en [`carrito.html`](../../../src/main/resources/templates/tienda/carrito.html), [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js), [`carrito.js`](../../../src/main/resources/static/js/carrito.js) y [`carrito.css`](../../../src/main/resources/static/css/carrito.css): barra dinámica de progreso $Q_{\text{sub}}$, badges aclaratorios de no acumulación y bajo producción, ahorro por tramo y resumen Seña 50% / Total 100%, conservando compatibilidad total en VM Node (`CartStorageQuotaTest`) y sintaxis (`ViewRenderingTest`).

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa tras el último refactor (`./mvnw.cmd test`):

```text
Tests run: 255, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 23.212 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| `PricingEngineServiceTest` *(nuevo M03)* | `30` | ✅ 0 fallos | Matrices 3.4 A y B en límites `1,4,5,9,10,15`, mezcla $Q_{\text{sub}}$, exclusión DTF/Taza/Pack, redondeo `HALF_UP`, errores `400`/`404`/`409` |
| `DisenoClienteServiceTest` *(nuevo M03)* | `15` | ✅ 0 fallos | `PNG`/`JPG`/`PDF` a `PRIVATE/disenos-clientes/`, atomicidad `FRENTE`/`ESPALDA`, rechazo traversal/packs |
| `PublicCarritoControllerTest` *(nuevo M03)* | `3` | ✅ 0 fallos | Cotización y variantes sin costos/stock numérico, streaming `GET /api/pedidos/disenos/privado` |
| `DisenoUploadControllerTest` *(ampliado M03)* | `6` | ✅ 0 fallos | Subida 1/2 caras + bloqueo `403 Forbidden` en prefijo `private/` público |
| `SecurityAccessTest` *(ampliado M03)* | `51` | ✅ 0 fallos | Acceso público `/api/publico/carrito/cotizar` e `/insumos-disponibles`, RBAC taller (`401`/`403`/`400`) |
| `CartStorageQuotaTest` + `ViewRenderingTest` | `15` (`2` + `13`) | ✅ 0 fallos | Cuota `localStorage`, vistas SSR `200 OK` y `node --check` en los 6 scripts storefront |
| Suites previas (`M01`, `M02`, legado) | `135` | ✅ 0 fallos | Cero regresiones sobre seguridad, catálogo, pagos y pedidos |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01`, `RN-01`, `RN-02` | ✅ | Acumulación $Q_{\text{sub}}$ exclusiva para `TEXTIL_SUBLIMACION` en `BigDecimal` verificada en 30 casos de `PricingEngineServiceTest`. |
| `CA-02`, `RN-03` | ✅ | Tarifas fijas DTF 3.4 B, Taza bajo producción sin bloqueo y Digital Pack con costo `0.00` verificados. |
| `CA-03`, `RN-06` | ✅ | DTO público omite `costoUnitarioAplicado`, `costoSubtotal`, `costoTotal` y `gananciaEstimada` (`PublicCarritoControllerTest`). |
| `CA-04` | ✅ | Validaciones de entrada e integridad lanzando `ResponseStatusException` (`400`/`404`/`409`). |
| `CA-05`, `RN-04`, `RN-05` | ✅ | `DisenoClienteService` usa `ObjectStorageService` `PRIVATE`, valida magic bytes y limpia `FRENTE` si falla `ESPALDA`. |
| `CA-06` | ✅ | Prefijo `private/` bloqueado en endpoint público; taller streaming restringido a `ADMIN`/`EMPLEADO` y `private/disenos-clientes/`. |
| `CA-07`, `RN-07` | ✅ | Variantes públicas sin costo/stock, UI configurador/carrito y `CartStorageQuotaTest` + `ViewRenderingTest` al 100%. |
