# Plan Maestro de Refactorización e Implementación (ATDD + TDD + Patrón AAA)

**Proyecto:** MZ Sublimaciones  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist` & [`AGENTS.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/AGENTS.md)  
**Estado:** ⏸️ **EN ESPERA DE APROBACIÓN (CONTROL GATE / STOP GATE)** — *Ningún archivo de producción en `src/main/` ha sido modificado.*

---

## 1. Propiedades del Estándar `atdd-tdd-aaa-specialist` Aplicadas

| Propiedad de la Skill | Regla de Ingeniería Exigida | Aplicación Concreta en MZ Sublimaciones |
| :--- | :--- | :--- |
| **1. Test-First Discipline** | Prohibido escribir código de producción sin un test automatizado previo que falle por el motivo esperado (**RED Phase**). | Para cada nuevo contrato, endpoint o brecha funcional detectada, primero se codifica el test en `src/test/`, se ejecuta `./mvnw.cmd test -Dtest=...` comprobando el fallo esperado, y recién entonces se pasa a `src/main/`. |
| **2. Dual-Lifecycle (ATDD + TDD)** | **Macro (ATDD):** Gherkin ejecutable + Contratos.<br>**Micro (TDD):** Ciclo estricto `Red -> Green -> Refactor`. | Cada módulo de Trello tendrá su carpeta `docs/requirements/<module-slug>/` (`requirement.md`, `atdd.md`, `implementation-plan.md`, `walkthrough.md`) vinculada 1:1 con su suite JUnit 5. |
| **3. Estructura AAA Innegociable** | Segregación visual y lógica mediante comentarios explícitos `// ARRANGE`, `// ACT`, `// ASSERT`. | Se refactorizarán las **11 clases de test pendientes** que hoy carecen de bloques AAA o mezclan múltiples llamadas `ACT` y `ASSERT`. |
| **4. Contexto Bilingüe** | Requisitos y `.feature` en español (`# language: es`); identificadores de test, métodos y bloques AAA en inglés. | Métodos renombrados a `should[ExpectedBehavior]_[WhenSpecificCondition]()` acompañados de `@DisplayName("CA-xx / RN-xx: Descripción en español")`. |
| **5. Aserción Conceptual Única** | Cada método de prueba debe verificar un único concepto lógico o comportamiento de negocio. | Se dividirán los tests acoplados (ej. en `PedidoServiceTest` y `SecurityAccessTest`) donde un mismo `@Test` ejecuta múltiples transiciones o llamadas HTTP independientes. |
| **6. Tests Parametrizados** | Uso de `@ParameterizedTest` (`@ValueSource`, `@CsvSource`, `@MethodSource`) al evaluar múltiples entradas sobre la misma regla. | Se aplicará en umbrales mayoristas/minoristas (`ProductoPrecioTest`), matrices de permisos por rol (`SecurityAccessTest`), rutas de vistas (`ViewRenderingTest`) y estados inválidos (`PedidoServiceTest`). |
| **7. Aserciones Lazy de Excepciones** | Uso de `assertThrows` con lambdas verificando **tanto el tipo de excepción/código HTTP como el mensaje exacto**. | Se corregirán los 13 bloques `assertThrows` actuales que solo verifican `ResponseStatusException.class` sin validar `getStatusCode()` ni `getReason()`. |
| **8. Determinismo y Aislamiento** | Ejecución independiente sin estado mutable compartido; inicialización limpia en `@BeforeEach`. | Se limpiará el `@BeforeEach` sobrecargado de `CheckoutServiceTest` y se agregará `@BeforeEach` en `InsumoCategoryTest`. |

---

## 2. Diagnóstico Técnico de la Suite Actual (`src/test/`)

Tras auditar las **13 clases de prueba** existentes en [`src/test/java/com/analista/mzsublimaciones/`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/), este es el estado frente a la skill:

| Clase de Prueba | Módulo Trello | Estado AAA | Nomenclatura `should..._when...` | Violaciones Detectadas contra `atdd-tdd-aaa-specialist` |
| :--- | :---: | :---: | :---: | :--- |
| [`PagoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PagoServiceTest.java) | `[FIN-01]` | ✅ Cumple | ✅ Cumple | **Modelo de referencia (Golden Standard).** 16/16 tests bajo estándar. |
| [`PagoControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PagoControllerTest.java) | `[FIN-01]` | ✅ Cumple | ✅ Cumple | **Modelo de referencia (Golden Standard).** 7/7 tests bajo estándar. |
| [`CheckoutServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/CheckoutServiceTest.java) | `[WEB-04]` / `[WEB-01]` | ❌ No cumple | ❌ Español | • Sin comentarios `// ARRANGE`, `// ACT`, `// ASSERT`.<br>• `@BeforeEach` acoplado con stubs específicos de un caso.<br>• Línea 120: `assertThrows` no verifica `HttpStatus` ni mensaje.<br>• Líneas 153: ternario innecesario dentro de `assertEquals`. |
| [`PublicCheckoutControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicCheckoutControllerTest.java) | `[WEB-04]` | ❌ No cumple | ❌ Español | • Sin bloques `// ARRANGE`, `// ACT`, `// ASSERT`.<br>• Nombres en español (`crearPedidoRegistraPedido...`).<br>• Falta caso de borde para opciones inválidas de pago/seña. |
| [`ReporteServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ReporteServiceTest.java) | `[FIN-02]` | ❌ No cumple | ❌ Español | • Sin bloques `// ARRANGE`, `// ACT`, `// ASSERT`.<br>• Nombres en español.<br>• Falta `ReporteControllerTest` para cubrir el contrato REST `/api/reportes/financiero`. |
| [`PedidoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PedidoServiceTest.java) | `[PED-01]` / `[PED-02]` | ❌ No cumple | ❌ Español | • **Violación doble ACT-ASSERT** en líneas 54-63 (`confirmaPedido...`) y 126-135 (`cancelarPedido...`).<br>• Línea 157-158: ejecuta 2 acciones (`marcarTerminado` y `marcarEntregado`) dentro del mismo test.<br>• 8 llamadas `assertThrows` sin validar código HTTP ni mensaje de error. |
| [`SecurityAccessTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) | `[SEG-01]` | ❌ No cumple | ⚠️ Parcial | • Encadena 5 llamadas `mockMvc.perform()` por método sin estructura AAA.<br>• Debe refactorizarse a `@ParameterizedTest` con `@CsvSource` / `@ValueSource`. |
| [`InsumoCategoryTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/InsumoCategoryTest.java) | `[STK-01]` | ❌ No cumple | ❌ Español | • Carece de `@BeforeEach` (repite `mock(ProductoRepository.class)` en cada test).<br>• Sin bloques AAA.<br>• Línea 78: `assertThrows(IllegalArgumentException.class)` sin validar mensaje. |
| [`PublicacionInsumoTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicacionInsumoTest.java) | `[STK-01]` / `[WEB-01]` | ❌ No cumple | ❌ Español | • Oculta el `verify(productoRepository).save()` dentro de un helper `productoGuardado()` llamado en el `assertTrue`, difuminando la frontera `ACT` vs `ASSERT`. |
| [`ProductoPrecioTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ProductoPrecioTest.java) | `[WEB-01]` | ❌ No cumple | ❌ Español | • Muta el objeto `producto` entre dos `assertEquals` (líneas 39-42).<br>• Candidato directo a `@ParameterizedTest` con `@ValueSource` y `@NullSource`. |
| [`DisenoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoServiceTest.java) | `[WEB-03]` | ❌ No cumple | ❌ Español | • Sin bloques AAA.<br>• Línea 72: `assertThrows(RuntimeException.class)` demasiado genérico y sin verificar mensaje. |
| [`DisenoUploadControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoUploadControllerTest.java) | `[WEB-03]` | ❌ No cumple | ❌ Español | • Sin bloques AAA.<br>• Nombres en español. |
| [`ViewRenderingTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java) | `[RNF-01]` | ❌ No cumple | ❌ Genérico | • Nombre `testRenderAllViews()` viola nomenclatura.<br>• Encadena 7 rutas en un solo método; debe ser `@ParameterizedTest`. |

---

## 3. Arquitectura del Ciclo Dual (ATDD + TDD) por Fase

```mermaid
flowchart TD
    subgraph Macro ["Nivel Macro: ATDD (Docs-as-Code)"]
        R["1. requirement.md<br/>(Trello CA + Reglas RN)"] --> A["2. atdd.md<br/>(Gherkin # language: es + Contratos)"]
        A --> P["3. implementation-plan.md<br/>(Gap Analysis + Mermaid)"]
    end

    P --> CG{"CONTROL GATE<br/>(Aprobación del Usuario)"}

    subgraph Micro ["Nivel Micro: TDD (Red -> Green -> Refactor)"]
        CG -->|Aprobado| RED["Fase 2: TDD RED<br/>Escribir/Refactorizar Test AAA<br/>should[Behavior]_[WhenCondition]()"]
        RED --> GREEN["Fase 3: TDD GREEN<br/>Implementación Mínima Viable<br/>(si aplica brecha en src/main)"]
        GREEN --> REF["Fase 4: TDD REFACTOR<br/>Limpieza DRY, Aislamiento @BeforeEach<br/>100% Suite en Verde"]
    end

    REF --> W["5. walkthrough.md<br/>(Evidencia Maven + Trazabilidad)"]
```

---

## 4. Plan de Ejecución Detallado por Fases

### Fase 0: Consolidación del Estándar Base (`[FIN-01]` y Gobernanza)
* **Objetivo:** Fijar en Git el estándar dorado ya completado en `feature/prueba-clase-skills` y limpiar archivos redundantes.
* **Acciones Documentales y de Repositorio:**
  1. Conservar [`AGENTS.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/AGENTS.md) y [`docs/requirements/fin-01-formulario-registro-pagos/`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/).
  2. Eliminar los documentos duplicados antiguos en la raíz de `docs/`:
     - `docs/PLAN-FIN-01-formulario-registro-pagos.md`
     - `docs/WALKTHROUGH-FIN-01-formulario-registro-pagos.md`
  3. Ejecutar `./mvnw.cmd test "-Dtest=PagoServiceTest,PagoControllerTest"` y realizar el commit base.

---

### Fase 1: Módulo de Finanzas, Reportes y Checkout (`[FIN-02]` y `[WEB-04]`)

#### 1.1. Submódulo `[FIN-02]` — Reportes Financieros y Estadísticas (`fin-02-reportes-financieros`)
* **Fase 1 (ATDD & Contratos):**
  - Crear `docs/requirements/fin-02-reportes-financieros/{requirement.md, atdd.md, implementation-plan.md}`.
  - Escenarios Gherkin (`# language: es`):
    - `@happy-path`: Cálculo exacto de ingresos cobrados, señas recibidas (pedidos con `saldoRestante > 0`), saldos pendientes y facturación total.
    - `@happy-path`: Desglose de cobros por método (`Efectivo`, `Transferencia`, `Mercado Pago`) y series temporales (7 días, 4 semanas, 12 meses).
    - `@edge-case`: Exclusión estricta de pedidos en estado `"cancelado"` y `"pendiente_pago"` (abandonos web) de los saldos por cobrar.
    - `@edge-case`: Reporte en cero cuando no existen pedidos ni pagos registrados.
* **Fase 2 a 4 (TDD & Refactor AAA):**
  - Refactorizar [`ReporteServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ReporteServiceTest.java):
    - `shouldCalculateFinancialTotalsAndTimeSeries_whenActiveAndCancelledOrdersExist()`
    - `shouldExcludeCancelledAndUnpaidWebOrders_whenCalculatingPendingBalances()`
    - `shouldReturnZeroedFinancialReport_whenNoOrdersOrPaymentsExist()` *(Nuevo Edge Case)*
  - Crear `ReporteControllerTest.java` bajo patrón AAA:
    - `shouldReturnFinancialReportDto_whenObtenerReporteFinancieroCalled()`

#### 1.2. Submódulo `[WEB-04]` — Checkout, Seña 50% y Transferencia (`web-04-checkout-pagos-transferencia`)
* **Fase 1 (ATDD & Contratos):**
  - Crear `docs/requirements/web-04-checkout-pagos-transferencia/{requirement.md, atdd.md, implementation-plan.md}`.
  - Escenarios Gherkin (`# language: es`):
    - `@happy-path`: Registro de pedido con Mercado Pago al 100% (`total`) y al 50% (`senia`).
    - `@happy-path`: Registro de pedido por transferencia bancaria retornando CBU/Alias sin invocar API de Mercado Pago.
    - `@happy-path`: Limpieza automática de pedidos previos abandonados (`pendiente_pago`) del mismo cliente.
    - `@edge-case`: Rechazo cuando la cantidad solicitada supera el stock disponible (verificando estado `400 BAD_REQUEST` y mensaje exacto).
    - `@edge-case`: Rechazo cuando el producto no existe o no está publicado en tienda.
* **Fase 2 a 4 (TDD & Refactor AAA):**
  - Refactorizar [`CheckoutServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/CheckoutServiceTest.java):
    - Limpiar `@BeforeEach` dejando solo la creación de mocks e instancia de `CheckoutService`.
    - Renombrar los 8 tests a `should[ExpectedBehavior]_[WhenSpecificCondition]()` con bloques `// ARRANGE`, `// ACT`, `// ASSERT`.
    - En `shouldRejectOrder_whenRequestedQuantityExceedsAvailableStock()`, capturar `ResponseStatusException` y asertar `HttpStatus.BAD_REQUEST` y el mensaje de error.
  - Refactorizar [`PublicCheckoutControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicCheckoutControllerTest.java) con estructura AAA y nomenclatura en inglés.

---

### Fase 2: Módulo de Gestión de Pedidos y Ciclo Operativo (`[PED-01]` y `[PED-02]`)

* **Fase 1 (ATDD & Contratos):**
  - Crear `docs/requirements/ped-02-detalle-estados-pedidos/{requirement.md, atdd.md, implementation-plan.md}`.
  - Contrato de Máquina de Estados Operativos (`pendiente_pago` / `pendiente` -> `produccion` -> `terminado` -> `entregado` | `cancelado`).
* **Fase 2 a 4 (TDD & Refactor AAA en [`PedidoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PedidoServiceTest.java)):**
  - **Desacoplamiento de Aserción Conceptual Única (Regla 3.2 de la skill):**
    1. Dividir `confirmaPedidoYDescuentaStockUnaSolaVez` en dos tests independientes:
       - `shouldConfirmOrderAndDeductStock_whenOrderIsPendingAndStockIsSufficient()`
       - `shouldRejectConfirmation_whenOrderIsAlreadyInProduction()`
    2. Dividir `cancelarPedidoEnProduccionReponeStock` en dos tests independientes:
       - `shouldCancelOrderAndRestoreStock_whenOrderIsInProduction()`
       - `shouldRejectCancellation_whenOrderIsAlreadyCancelled()`
    3. Dividir `avanzaProduccionATerminadoYLuegoAEntregado` en dos tests independientes:
       - `shouldTransitionToFinished_whenOrderIsInProduction()`
       - `shouldTransitionToDelivered_whenOrderIsFinished()`
    4. Parametrizar `noPermiteSaltarTransicionesDelCiclo` y `noPermiteEliminarPedidoQueYaDescontoStock` usando `@ParameterizedTest` con `@ValueSource(strings = {"produccion", "terminado", "entregado"})`.
    5. Añadir verificación explícita de `HttpStatus` y `getReason()` en todos los `assertThrows`.

---

### Fase 3: Módulo de Catálogo, Stock y Algoritmo Mayorista (`[STK-01]`, `[STK-02]`, `[WEB-01]`)

* **Fase 1 (ATDD & Contratos):**
  - Crear `docs/requirements/stk-01-control-stock-variantes/` y `docs/requirements/web-01-catalogo-precios-mayoristas/`.
* **Fase 2 a 4 (TDD & Refactor AAA):**
  - [`ProductoPrecioTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ProductoPrecioTest.java):
    - Convertir en tests parametrizados puros con estructura AAA:
      - `@ParameterizedTest @ValueSource(ints = {1, 5, 9}) void shouldReturnRetailPrice_whenQuantityIsBelowWholesaleMinimum(int quantity)`
      - `@ParameterizedTest @ValueSource(ints = {10, 15, 50}) void shouldReturnWholesalePrice_whenQuantityMeetsOrExceedsMinimum(int quantity)`
      - `@ParameterizedTest @NullSource @ValueSource(doubles = {0.0, -500.0}) void shouldReturnRetailPrice_whenWholesalePriceIsNotConfiguredOrInvalid(Double invalidWholesalePrice)`
  - [`InsumoCategoryTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/InsumoCategoryTest.java) y [`PublicacionInsumoTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicacionInsumoTest.java):
    - Incorporar `@BeforeEach` en `InsumoCategoryTest`.
    - Extraer la captura del `ArgumentCaptor` al bloque `// ASSERT` explícito en `PublicacionInsumoTest`.
    - Verificar mensaje exacto en `shouldRejectProductCreation_whenAllCategoryTagsAreFalse()`.

---

### Fase 4: Módulo de Seguridad, Diseños y Vistas (`[SEG-01]`, `[WEB-03]`, `[RNF-01]`)

* **Fase 1 (ATDD & Contratos):**
  - Crear `docs/requirements/seg-01-control-acceso-roles/` y `docs/requirements/web-03-carga-archivos-diseno/`.
* **Fase 2 a 4 (TDD & Refactor AAA):**
  - [`SecurityAccessTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java):
    - Refactorizar las llamadas múltiples en `@ParameterizedTest` con `@ValueSource` / `@CsvSource` para evaluar cada endpoint de manera atómica bajo `// ARRANGE`, `// ACT`, `// ASSERT`.
  - [`DisenoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoServiceTest.java) y [`DisenoUploadControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/DisenoUploadControllerTest.java):
    - Estandarizar bloques AAA, nombres `should..._when...` y validación de mensajes en excepciones de archivos corruptos o PDFs inválidos.
  - [`ViewRenderingTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/ViewRenderingTest.java):
    - Transformar a `@ParameterizedTest @ValueSource(strings = {"/", "/catalogo-personalizado", "/catalogo-general", "/carrito", "/editor", "/perfil", "/admin"})` en `shouldRenderViewWithOkStatus_whenRouteIsRequested(String route)`.

---

## 5. Plantilla de Código Estándar a Aplicar (AAA + Parameterized + Exception Check)

Todo test refactorizado o nuevo seguirá estrictamente este contrato estructural:

```java
@Test
@DisplayName("RN-02: Rechaza el pedido cuando la cantidad solicitada supera el stock disponible")
void shouldRejectOrder_whenRequestedQuantityExceedsAvailableStock() {
    // ARRANGE
    Producto producto = crearProductoPublicado(7, "Taza", 5000.0, 20);
    when(productoRepository.findById(7)).thenReturn(Optional.of(producto));

    CheckoutPedidoRequest request = crearRequestConItem(7, 21);

    // ACT & ASSERT
    ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
            checkoutService.registrarPedido(request));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    assertNotNull(ex.getReason());
    verify(pedidoRepository, never()).save(any(Pedido.class));
}
```
