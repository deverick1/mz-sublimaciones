# Guía de Verificación y Walkthrough de Aceptación — [PED-02]

**Módulo:** Detalle de Pedido, Control de Estados y Stock (`ped-02-detalle-estados-pedidos`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/ped-02-detalle-estados-pedidos/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/ped-02-detalle-estados-pedidos/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/ped-02-detalle-estados-pedidos/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Evidencia

| Criterio / Regla | Descripción | Evidencia de Prueba Automatizada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Confirmación de pedido pendiente descuenta stock y fija expiración a +7 días. | `PedidoServiceTest.shouldConfirmOrderAndDeductStock_whenOrderIsPendingAndStockIsSufficient`, `shouldConfirmWebOrderAndDeductStock_whenDepositIsVerified` | ✅ Verificado |
| **CA-02** | Avance secuencial de estados (`produccion` -> `terminado` -> `entregado`). | `PedidoServiceTest.shouldTransitionToFinished_whenOrderIsInProduction`, `shouldTransitionToDelivered_whenOrderIsFinished` | ✅ Verificado |
| **CA-03** | Cancelación en producción repone stock; en pendiente/pendiente_pago elimina diseños sin tocar stock. | `PedidoServiceTest.shouldCancelOrderAndRestoreStock_whenOrderIsInProduction`, `shouldCancelOrderAndDeleteDesignsWithoutTouchingStock_whenOrderIsPendingOrPendingPayment` *(x2)* | ✅ Verificado |
| **CA-04** | Confirmación de pago Mercado Pago registra `Pago`, saldo `0.0`, `Pagado` y descuenta stock. | `PedidoServiceTest.shouldConfirmMercadoPagoOrderAndDeductStock_whenPaymentIsValid` | ✅ Verificado |
| **RN-01** | Rechazo `409 CONFLICT` por stock insuficiente. | `PedidoServiceTest.shouldRejectConfirmationWithConflict_whenStockIsInsufficient` | ✅ Verificado |
| **RN-02** | Rechazo `409 CONFLICT` en pedido web sin pago o seña verificada. | `PedidoServiceTest.shouldRejectConfirmationWithConflict_whenWebOrderHasNoVerifiedPayment` | ✅ Verificado |
| **RN-03** | Bloqueo `409 CONFLICT` en transiciones inválidas o repetidas. | `shouldRejectConfirmationWithConflict_whenOrderIsAlreadyInProduction`, `shouldRejectCancellationWithConflict_whenOrderIsAlreadyCancelled`, `shouldRejectMarkFinishedWithConflict_whenOrderIsNotInProduction`, `shouldRejectMarkDeliveredWithConflict_whenOrderIsNotFinished` | ✅ Verificado |
| **RN-04** | Inmutabilidad comercial post-confirmación. | `PedidoServiceTest.shouldRejectCommercialChangesWithConflict_whenOrderIsInProduction` | ✅ Verificado |
| **RN-05** | Bloqueo `409 CONFLICT` al intentar eliminar pedidos que descontaron stock. | `PedidoServiceTest.shouldRejectDeletionWithConflict_whenOrderAlreadyDeductedStock` *(Parametrizado x3: `produccion`, `terminado`, `entregado`)* | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas

```bash
./mvnw.cmd test "-Dtest=PedidoServiceTest"
```

### Salida Observada en Terminal

```text
[INFO] Running com.analista.mzsublimaciones.PedidoServiceTest
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
