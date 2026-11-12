# Plan de Implementación y Refactorización TDD — [WEB-04] Checkout y Pagos Web

**Módulo:** Checkout con API de Mercado Pago, Seña 50% y Transferencia (`web-04-checkout-pagos-transferencia`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-04-checkout-pagos-transferencia/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-04-checkout-pagos-transferencia/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist` (Patrón AAA + Tests Parametrizados + Verificación de Tipo/Mensaje en Excepciones)

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Clase de Prueba | Problemas Detectados frente a `atdd-tdd-aaa-specialist` | Refactorización Planificada |
| :--- | :--- | :--- |
| [`CheckoutServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/CheckoutServiceTest.java) | 1. `@BeforeEach` configura stubs de un cliente y producto particular (`7`), ocultando el `// ARRANGE` real.<br>2. Ningún test tiene bloques `// ARRANGE`, `// ACT`, `// ASSERT`.<br>3. `rechazaPedidoQueSuperaElStockSinGuardarlo()` usa `assertThrows` sin validar `HttpStatus.CONFLICT` ni el mensaje.<br>4. Dos métodos duplicados para probar precio mayorista vs minorista. | 1. Dejar `@BeforeEach` limpio solo con instanciación de mocks y `CheckoutService`.<br>2. Agregar bloques `// ARRANGE`, `// ACT`, `// ASSERT` y nombres `should..._when...`.<br>3. Verificar `HttpStatus.CONFLICT` y mensaje exacto en falta de stock.<br>4. Unificar precio mayorista/minorista en un `@ParameterizedTest` con `@CsvSource`.<br>5. Agregar test de borde para envío sin dirección (**RN-04**). |
| [`PublicCheckoutControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicCheckoutControllerTest.java) | 1. Sin bloques `// ARRANGE`, `// ACT`, `// ASSERT`.<br>2. Nombres de método en español. | 1. Estructurar bajo patrón AAA explícito.<br>2. Renombrar a convención semántica en inglés (`should..._when...`) manteniendo `@DisplayName` trazable a `[WEB-04]`. |

---

## 2. Diagrama de Secuencia del Checkout (`POST /api/publico/pedidos`)

```mermaid
sequenceDiagram
    autonumber
    actor Cliente as Cliente Web
    participant Ctrl as PublicCheckoutController
    participant Svc as CheckoutService
    participant MP as MercadoPagoService
    participant Repo as PedidoRepository / ProductoRepository

    Cliente->>Ctrl: POST /api/publico/pedidos (CheckoutPedidoRequest)
    Ctrl->>Svc: registrarPedido(request)
    Svc->>Repo: Verifica producto publicado, stock y calcula precio (RN-01, RN-03)
    Svc->>Repo: Cancela pedidos previos en pendiente_pago (RN-02)
    Svc->>Repo: save(Pedido)
    Svc-->>Ctrl: CheckoutPedidoResponse (pedidoId, total)

    alt metodoPago == "transferencia" (CA-03)
        Ctrl-->>Cliente: 201 CREATED (instrucciones CBU/Alias, initPoint = null)
    else metodoPago == "mercadopago" (CA-02)
        Note over Ctrl: Calcula montoACobrar (100% total o 50% seña - RN-05)
        Ctrl->>MP: crearOrder(pedidoId, montoACobrar, email)
        MP-->>Ctrl: OrdenCreada (initPoint)
        Ctrl-->>Cliente: 201 CREATED (montoACobrar, initPoint)
    end
```

---

## 3. Fases de Ejecución TDD

1. **Fase RED / Refactor de Tests:**
   - Refactorizar [`CheckoutServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/CheckoutServiceTest.java) con aislamiento en `@BeforeEach`, bloques AAA, `@ParameterizedTest` para umbral mayorista y verificación completa de `ResponseStatusException` (status + reason).
   - Refactorizar [`PublicCheckoutControllerTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PublicCheckoutControllerTest.java) al estándar AAA y nomenclatura `should..._when...`.
2. **Fase GREEN:**
   - Ejecutar `./mvnw.cmd test "-Dtest=CheckoutServiceTest,PublicCheckoutControllerTest"` comprobando que todos los escenarios pasen al 100%.
3. **Fase REFACTOR & Cierre:**
   - Documentar resultados en `docs/requirements/web-04-checkout-pagos-transferencia/walkthrough.md`.
