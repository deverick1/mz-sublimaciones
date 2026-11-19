# Plan de Implementación Técnica — [M03] Motor de Precios (`BigDecimal`), Carrito Dinámico & Personalización

**Módulo:** `M03` (`v3-03-motor-precios-carrito-personalizacion`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M03`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M03)

> **Nota de Esquema:** La migración `V2__m02_insumos_tarifas_catalogo.sql` ya creó `insumos_base`, `tarifas_estampado` y las columnas v3.1 de `productos` en MySQL. **`M03` no requiere una nueva migración Flyway.**

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M03` |
| :--- | :--- | :--- |
| Cálculo de precios en tienda ([`Producto.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Producto.java), [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js), [`carrito.js`](../../../src/main/resources/static/js/carrito.js)) | Usa regla legada por `productoId` (`precioMayorista` a partir de `cantidadMinimaMayorista = 10` en `double`), sin conocer `TarifaEstampado`, `SUBLIMACION` (`Q_sub` acumulada `1-4 / 5-9 / 10+`) ni tarifas fijas `DTF`. | Implementar `PricingEngineService` en backend (`BigDecimal` 2 decimales `HALF_UP`), DTOs públicos/internos y `POST /api/publico/carrito/cotizar` como única fuente de verdad compartida entre tienda y mostrador (`M06`). |
| Subida de diseños de cliente ([`DisenoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/DisenoService.java), [`DisenoUploadController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/DisenoUploadController.java)) | Usa la interfaz legada `DisenoStorage` (`./data/designs`), carece de parámetro `cara` (`UNICA` / `FRENTE` / `ESPALDA`), límite de 5 MB sin endpoint doble-cara y `GET /api/publico/disenos/{clave}` sirve archivos sin protección por prefijo `private/`. | Introducir `CaraDiseno` y `DisenoClienteService` respaldado por **`ObjectStorageService`** (`StorageVisibility.PRIVATE`, carpeta `"disenos-clientes"`), añadir `POST /api/publico/disenos/upload-doble-cara` con rollback ante fallo de la segunda cara, bloquear `private/` en endpoints públicos y habilitar streaming autenticado en `/api/pedidos/disenos/privado` (`ADMIN`/`EMPLEADO`). Conservar constructores legados en `DisenoService` para no romper `CheckoutServiceTest` ni `PedidoServiceTest` antes de `M05`. |
| Consulta pública de talles y colores ([`InsumoBaseController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/InsumoBaseController.java)) | Todos los endpoints de `InsumoBase` requieren `ADMIN` (o `EMPLEADO` en consumibles), exponiendo `stockActual` y/o `costoUnitario`. La UI aún usa listas hardcodeadas (`S..XXL`, `Blanco`, `Negro`). | Exponer `GET /api/publico/insumos-disponibles` (`PublicCarritoController`) con `InsumoVariantePublicaDto` (sin costos ni stock numérico, solo booleano `disponibleBajoProduccion`) filtrando activos no consumibles. |
| Configurador y carrito UI ([`modal-detalle-producto.html`](../../../src/main/resources/templates/componentes/modal-detalle-producto.html), [`detalle-producto.js`](../../../src/main/resources/static/js/modulos/detalle-producto.js), [`catalogo.js`](../../../src/main/resources/static/js/modulos/catalogo.js), [`carrito.html`](../../../src/main/resources/templates/tienda/carrito.html)) | El modal no carga tarifas `SUBLIMACION`/`DTF` ni despliega carga doble `FRENTE` + `ESPALDA` para `Frente + espalda`; el carrito no tiene barra dinámica de progreso $Q_{\text{sub}}$ ni distinción de Seña 50% / Total 100%. | Evolucionar el modal y módulos JS conservando el contrato `window.mzCart` y compatibilidad con `CartStorageQuotaTest` (sin `fetch` en Node VM y sin Base64 en `localStorage`) y sintaxis validada por `ViewRenderingTest`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Algoritmo en Dos Pasadas de `PricingEngineService` ($Q_{\text{sub}}$ + Tarifas + Split Público/Interno)
```mermaid
flowchart TD
    REQ["CotizacionCarritoRequest (items)"] --> VAL{"Validar request y items > 0"}
    VAL -->|"Invalido"| ERR400["400 Bad Request / 404 / 409"]
    VAL -->|"Valido"| P1["Pasada 1: Cargar Producto, TarifaEstampado e InsumoBase"]

    P1 --> SUMQ{"Es FISICO_PERSONALIZADO + TEXTIL + SUBLIMACION?"}
    SUMQ -->|"Si"| ADDQ["Acumular cantidad en Q_sub"]
    SUMQ -->|"No (DTF / Taza / Liso / Digital)"| NOQ["No suma a Q_sub"]

    ADDQ --> TRAMO{"Resolver TramoSublimacion segun Q_sub"}
    NOQ --> TRAMO
    TRAMO -->|"0"| T0["NINGUNO"]
    TRAMO -->|"1..4"| T1["TRAMO_1_MINORISTA (precio_tramo_1)"]
    TRAMO -->|"5..9"| T2["TRAMO_2_SEMI_MAYORISTA (precio_tramo_2)"]
    TRAMO -->|"10+"| T3["TRAMO_3_MAYORISTA (precio_tramo_3)"]

    T0 --> P2["Pasada 2: Calcular BigDecimal HALF_UP por linea"]
    T1 --> P2
    T2 --> P2
    T3 --> P2

    P2 --> CALC["Total + Monto Sena 50% + Saldo 50% + Ahorro Sublimacion"]
    CALC --> SPLIT{"Destino de la cotizacion"}
    SPLIT -->|"POST /api/publico/carrito/cotizar"| PUB["CotizacionCarritoPublicaResponse (Cero costos/ganancias)"]
    SPLIT -->|"Uso interno M05 / M06 / M08"| INT["CotizacionCarritoInterna (Con costoTotal y gananciaEstimada)"]
```

### 2.2. Secuencia de Subida Privada de Diseños (`FRENTE`/`ESPALDA`), Cotización y Descarga de Taller
```mermaid
sequenceDiagram
    autonumber
    actor Cli as "Cliente (Browser)"
    participant CtrlD as "DisenoUploadController"
    participant SvcD as "DisenoClienteService"
    participant Store as "ObjectStorageService"
    participant CtrlC as "PublicCarritoController"
    participant Eng as "PricingEngineService"
    actor Taller as "EMPLEADO / ADMIN"
    participant PedCtrl as "PedidoController"

    Cli->>CtrlD: "POST /api/publico/disenos/upload-doble-cara (frente, espalda)"
    CtrlD->>SvcD: "subirDisenoDobleCara(frente, espalda)"
    SvcD->>SvcD: "Validar <=10MB, magic bytes PNG/JPG/PDF, dimensiones"
    SvcD->>Store: "upload(PRIVATE, disenos-clientes, frente)"
    Store-->>SvcD: "keyFrente = private/disenos-clientes/uuid1.png"
    SvcD->>Store: "upload(PRIVATE, disenos-clientes, espalda)"
    alt "Falla archivo espalda"
        SvcD->>Store: "deleteIfExists(keyFrente)"
        SvcD-->>CtrlD: "400 Bad Request"
    else "Ambos validos"
        SvcD-->>CtrlD: "200 OK (storageKey frente y espalda)"
    end

    Cli->>CtrlC: "POST /api/publico/carrito/cotizar (items en BigDecimal)"
    CtrlC->>Eng: "cotizarPublico(request)"
    Eng-->>CtrlC: "CotizacionCarritoPublicaResponse (Q_sub, tramo, ahorro, total, sena 50%)"
    CtrlC-->>Cli: "200 OK JSON sin costos internos"

    Taller->>PedCtrl: "GET /api/pedidos/disenos/privado?storageKey=private/disenos-clientes/uuid1.png"
    PedCtrl->>SvcD: "abrirStreamPrivado(storageKey)"
    SvcD->>Store: "openStream(storageKey)"
    Store-->>PedCtrl: "StoredObject (InputStream)"
    PedCtrl-->>Taller: "200 OK StreamingResponseBody"
```

---

## 3. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear exclusivamente archivos de prueba bajo `src/test/java/com/analista/mzsublimaciones/` siguiendo la nomenclatura `should[ExpectedBehavior]_[WhenSpecificCondition]()` y bloques `// ARRANGE`, `// ACT`, `// ASSERT`:
1. `PricingEngineServiceTest.java`: pruebas unitarias y `@ParameterizedTest` cubriendo las 10 filas oficiales de Matrices 3.4 A y 3.4 B en límites de tramo (`1, 4, 5, 9, 10, 15`), mezcla de estampas en Sublimación, exclusión de DTF/Taza/Digital en $Q_{\text{sub}}$, productos "A Producir", cálculo `HALF_UP` de seña 50% y errores `400`/`404`/`409`.
2. `DisenoClienteServiceTest.java`: pruebas unitarias y `@ParameterizedTest` de subida a `ObjectStorageService` con `StorageVisibility.PRIVATE`, validación de magic bytes `PNG`/`JPG`/`PDF`, límite `10 MB`, `CaraDiseno` (`UNICA`/`FRENTE`/`ESPALDA`), limpieza automática del archivo `FRENTE` cuando falla `ESPALDA` y rechazo de claves privadas ajenas a `private/disenos-clientes/`.
3. `PublicCarritoControllerTest.java`: integración `MockMvc` para `POST /api/publico/carrito/cotizar` (verificando ausencia absoluta de campos de costo/ganancia), `GET /api/publico/insumos-disponibles` y seguridad del streaming en `GET /api/pedidos/disenos/privado` (`401`, `403`, `400`, `200`).
4. Ampliación de `DisenoUploadControllerTest.java` y `SecurityAccessTest.java`: verificar bloqueo de `private/` en `/api/publico/disenos/**`, endpoints `/upload` con `cara` y `/upload-doble-cara`, y permisos de taller.

Ejecutar verificación RED obligatoria antes de tocar `src/main/`:
```powershell
./mvnw.cmd test "-Dtest=PricingEngineServiceTest,DisenoClienteServiceTest,PublicCarritoControllerTest,DisenoUploadControllerTest,SecurityAccessTest"
```

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
Implementar en `src/main/`:
1. **Enums & DTOs:** `TramoSublimacion`, `CaraDiseno`, DTOs de cotización pública/interna, `DisenoClienteUploadResponse`, `DisenoDobleCaraResponse`, `InsumoVariantePublicaDto`.
2. **Servicios:** `PricingEngineService`, `DisenoClienteService` (inyectando `ObjectStorageService`).
3. **Controladores:** `PublicCarritoController`, actualización de `DisenoUploadController` (manteniendo constructor legado para tests previos y migrando subidas nuevas a `DisenoClienteService`), endpoint `GET /api/pedidos/disenos/privado` en `PedidoController` (cubierto por la regla `ADMIN`/`EMPLEADO` de `/api/pedidos/**`).
4. **UI Storefront & JS Modular:** actualización de `modal-detalle-producto.html`, `tienda/carrito.html`, `catalogo.js`, `detalle-producto.js`, `carrito-estado.js` y `carrito.js` con configurador técnico, carga simple/doble cara sin Base64 y barra de progreso $Q_{\text{sub}}$.

### Fase 4 — TDD REFACTOR & Walkthrough
1. Extraer validadores y helpers comunes entre cotización por técnica y validación binaria de archivos (`DRY`, métodos cortos y cohesivos).
2. Ejecutar suite completa de regresión:
   ```powershell
   ./mvnw.cmd test
   ```
   Verificando `100%` en verde (incluidos los **198 tests heredados**, `CartStorageQuotaTest` y `ViewRenderingTest` con `node --check`).
3. Crear `docs/requirements/v3-03-motor-precios-carrito-personalizacion/walkthrough.md` y actualizar el estado a `✅ Completado` en [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md).

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **`CartStorageQuotaTest` ejecuta en VM Node sin `fetch` ni `DOM` completo** | Un llamado directo a `fetch('/api/publico/carrito/cotizar')` sin guardas rompería los tests JS unitarios existentes. | Encapsular las llamadas remotas detrás de `if (typeof fetch === 'function')` manteniendo cálculo fallback local y preservando intacta la firma pública de `window.mzCart.addToCart(...)` y `window.saveCartToStorage(...)`. |
| **Sintaxis JS moderna rechazada por `ViewRenderingTest` (`node --check`)** | Falla de build en CI o Maven ante cualquier error sintáctico en los scripts actualizados. | Mantener Vanilla JS estándar ES2020 limpio y validar con `node --check` sobre todos los archivos en `static/js/`. |
| **Exposición accidental de `private/packs-digitales/` desde el endpoint de taller** | Un empleado podría intentar pasar una clave de un pack vendible `.rar` en lugar de un diseño de cliente. | Validar estrictamente que `storageKey` inicie con `"private/disenos-clientes/"` en `DisenoClienteService.abrirStreamPrivado(...)` rechazando cualquier otro prefijo con `400 Bad Request`. |
| **Compatibilidad con `CheckoutServiceTest` y `PedidoServiceTest` antes de `M05`** | El checkout heredado sigue usando `DisenoService` y `CheckoutService` hasta ser reemplazado en `M05`/`M07`. | Mantener intactos los contratos actuales de `DisenoService`, `CheckoutService` y `PedidoService`, agregando `DisenoClienteService` como servicio v3 dedicado para nuevas subidas privadas. |
