# Especificación ATDD y Contratos de Prueba — [WEB-04]

**Módulo:** Checkout Público, Mercado Pago (Total / Seña 50%) y Transferencia Bancaria  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [WEB-04] Checkout Web con Mercado Pago, Seña del 50% y Transferencia Bancaria
  Como Cliente de la tienda online de MZ Sublimaciones
  Quiero confirmar mi pedido eligiendo forma de entrega, variantes, diseños y modalidad de pago
  Para iniciar la compra de productos personalizados con cálculo transparente de importes

  Antecedentes:
    Dado que existe en el catálogo público el producto "Taza" con ID 7, precio minorista 5000.00, stock 20 y estado publicado

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @checkout @catalogo
  Escenario: Registro de pedido web con múltiples unidades, variantes y diseños por unidad
    Cuando el cliente "Ana Pérez" registra un pedido para "retiro" con 3 unidades del producto 7
    Entonces el sistema persiste el pedido en estado "pendiente_pago" por un total de 15000.00 pesos
    Y no descuenta el stock del producto durante el registro inicial

  @happy-path @mercadopago @senia-50
  Escenario: Creación de orden en Mercado Pago cobrando el 50% de seña
    Dado que el pedido registrado tiene ID 303 y monto total de 10000.00 pesos
    Cuando el cliente solicita el checkout con método "mercadopago" y tipo de cobro "senia"
    Entonces el controlador solicita a Mercado Pago una orden por 5000.00 pesos
    Y responde con estado HTTP 201, monto a cobrar 5000.00, total 10000.00 y la URL de pago

  @happy-path @transferencia @cbu
  Escenario: Creación de pedido por transferencia bancaria sin invocar Mercado Pago
    Dado que el pedido registrado tiene ID 202 y monto total de 12000.00 pesos
    Cuando el cliente solicita el checkout con método "transferencia" y tipo de cobro "total"
    Entonces el controlador no interactúa con el servicio de Mercado Pago
    Y responde con estado HTTP 201 e instrucciones que incluyen el CBU y el Alias "MZ.SUBLIMACIONES.MP"

  @happy-path @limpieza-abandonos
  Escenario: Cancelación automática de pedidos previos abandonados en pendiente_pago
    Dado que el cliente "cliente@example.com" posee un pedido previo con ID 99 en estado "pendiente_pago"
    Cuando el cliente inicia un nuevo pedido en el checkout
    Entonces el sistema elimina los diseños del pedido 99 y actualiza su estado a "cancelado"

  # ============================================================================
  # CASOS DE BORDE Y REGLAS DE NEGOCIO (EDGE CASES)
  # ============================================================================

  @edge-case @regla-negocio @mayorista-minorista
  Esquema del escenario: Aplicación de precio mayorista o minorista según umbral de cantidad
    Dado que el producto 7 tiene precio minorista 5000.00, precio mayorista 4000.00 y mínimo mayorista de 10 unidades
    Cuando el cliente solicita <cantidad> unidades del producto 7
    Entonces el precio unitario aplicado debe ser <precio_esperado> y el monto total <total_esperado>

    Ejemplos:
      | cantidad | precio_esperado | total_esperado |
      | 5        | 5000.00         | 25000.00       |
      | 10       | 4000.00         | 40000.00       |

  @edge-case @stock-insuficiente
  Escenario: Rechazo de checkout cuando la cantidad solicitada supera el stock disponible
    Dado que el producto 7 cuenta con un stock disponible de 20 unidades
    Cuando el cliente intenta registrar un pedido por 21 unidades del producto 7
    Entonces el sistema rechaza la operación con estado HTTP 409 CONFLICT
    Y el mensaje de error indica "No hay stock suficiente de Taza. Disponible: 20."
    Y no se guarda ningún pedido en la base de datos

  @edge-case @envio-sin-direccion
  Escenario: Rechazo de checkout con envío a domicilio cuando no se especifica dirección
    Cuando el cliente intenta registrar un pedido con forma de entrega "envio" y dirección en blanco
    Entonces el sistema rechaza la operación con estado HTTP 400 BAD_REQUEST
    Y el mensaje de error indica "La dirección es obligatoria para el envío."
```

---

## 2. Contratos de Interfaz y Excepciones

- **Servicio:** `public CheckoutPedidoResponse registrarPedido(CheckoutPedidoRequest request)` en [`CheckoutService.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Service/CheckoutService.java)
  - Excepción de validación de entrada: `ResponseStatusException(HttpStatus.BAD_REQUEST, reason)`
  - Excepción de conflicto de stock/disponibilidad: `ResponseStatusException(HttpStatus.CONFLICT, reason)`
  - Excepción de producto inexistente: `ResponseStatusException(HttpStatus.NOT_FOUND, reason)`
- **Controlador:** `POST /api/publico/pedidos` -> `public ResponseEntity<CheckoutPagoResponse> crearPedido(@RequestBody CheckoutPedidoRequest request)` en [`PublicCheckoutController.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/main/java/com/analista/mzsublimaciones/Controller/PublicCheckoutController.java)

---

## 3. Matriz de Trazabilidad ATDD -> Tests Unitarios (AAA)

| Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01** | `CheckoutServiceTest` | `shouldRegisterOrderWithCatalogPrices_whenMultipleUnitsAreRequested()` |
| **RN-01** | `CheckoutServiceTest` | `shouldRejectOrderWithConflict_whenRequestedQuantityExceedsAvailableStock()` |
| **CA-01** | `CheckoutServiceTest` | `shouldSaveDesignAndNotesPerUnit_whenOrderContainsUnitDesigns()` |
| **CA-01** | `CheckoutServiceTest` | `shouldSaveSizeAndColorInOrderItem_whenVariantAttributesAreProvided()` |
| **RN-02** | `CheckoutServiceTest` | `shouldCancelPreviousPendingPaymentOrders_whenExistingCustomerStartsNewOrder()` |
| **CA-01** | `CheckoutServiceTest` | `shouldAssociateProductVariantEntity_whenVarianteIdExists()` |
| **RN-03** | `CheckoutServiceTest` | `shouldApplyExpectedUnitPriceAndTotal_whenQuantityIsEvaluatedAgainstWholesaleThreshold(int quantity, double expectedUnitPrice, double expectedTotal)` *(Parametrizado con `@CsvSource`)* |
| **RN-04** | `CheckoutServiceTest` | `shouldRejectOrderWithBadRequest_whenDeliveryIsShippingAndAddressIsBlank()` |
| **CA-02** | `PublicCheckoutControllerTest` | `shouldCreateOrderAndGenerateMercadoPagoLink_whenTotalMercadoPagoCheckoutRequested()` |
| **CA-03** | `PublicCheckoutControllerTest` | `shouldReturnBankTransferInstructionsWithoutCallingMercadoPago_whenTransferMethodSelected()` |
| **CA-02, RN-05** | `PublicCheckoutControllerTest` | `shouldChargeFiftyPercentDepositInMercadoPago_whenDepositOptionSelected()` |
