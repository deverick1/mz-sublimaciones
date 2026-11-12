# Guía de Verificación y Walkthrough de Aceptación — [WEB-04]

**Módulo:** Checkout con API de Mercado Pago y Datos de Transferencia (`web-04-checkout-pagos-transferencia`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-04-checkout-pagos-transferencia/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-04-checkout-pagos-transferencia/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/web-04-checkout-pagos-transferencia/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Registro de pedido con precios de catálogo, variantes y diseños por unidad sin descuento prematuro de stock. | `CheckoutServiceTest.shouldRegisterOrderWithCatalogPrices_whenMultipleUnitsAreRequested`, `shouldSaveDesignAndNotesPerUnit_whenOrderContainsUnitDesigns`, `shouldSaveSizeAndColorInOrderItem_whenVariantAttributesAreProvided`, `shouldAssociateProductVariantEntity_whenVarianteIdExists` | ✅ Verificado |
| **RN-01** | Rechazo `409 CONFLICT` cuando la cantidad supera el stock disponible. | `CheckoutServiceTest.shouldRejectOrderWithConflict_whenRequestedQuantityExceedsAvailableStock` | ✅ Verificado |
| **RN-02** | Cancelación automática de pedidos previos abandonados en `pendiente_pago`. | `CheckoutServiceTest.shouldCancelPreviousPendingPaymentOrders_whenExistingCustomerStartsNewOrder` | ✅ Verificado |
| **RN-03** | Aplicación de precio minorista vs mayorista según umbral configurado. | `CheckoutServiceTest.shouldApplyExpectedUnitPriceAndTotal_whenQuantityIsEvaluatedAgainstWholesaleThreshold` *(Parametrizado x2)* | ✅ Verificado |
| **RN-04** | Rechazo `400 BAD_REQUEST` cuando se solicita envío sin dirección. | `CheckoutServiceTest.shouldRejectOrderWithBadRequest_whenDeliveryIsShippingAndAddressIsBlank` | ✅ Verificado |
| **CA-02, RN-05** | Generación de orden en Mercado Pago al 100% o 50% de seña. | `PublicCheckoutControllerTest.shouldCreateOrderAndGenerateMercadoPagoLink_whenTotalMercadoPagoCheckoutRequested`, `shouldChargeFiftyPercentDepositInMercadoPago_whenDepositOptionSelected` | ✅ Verificado |
| **CA-03** | Transferencia bancaria sin invocar Mercado Pago devolviendo CBU/Alias. | `PublicCheckoutControllerTest.shouldReturnBankTransferInstructionsWithoutCallingMercadoPago_whenTransferMethodSelected` | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=CheckoutServiceTest,PublicCheckoutControllerTest"
```

### Salida Observada en Terminal

```text
[INFO] Running com.analista.mzsublimaciones.CheckoutServiceTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.analista.mzsublimaciones.PublicCheckoutControllerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
