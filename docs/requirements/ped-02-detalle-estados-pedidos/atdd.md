# Especificación ATDD y Contratos de Prueba — [PED-02]

**Módulo:** Detalle de Pedido, Control de Estados y Stock (`ped-02-detalle-estados-pedidos`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [PED-02] Ciclo Operativo de Pedidos y Control Transaccional de Stock
  Como Administrador o Empleado de MZ Sublimaciones
  Quiero gestionar las transiciones de estado y validaciones de stock de cada pedido
  Para asegurar la trazabilidad de producción e inventario del taller

  Antecedentes:
    Dado que existe un pedido con ID 42 que solicita 3 unidades del producto 7 ("Taza")

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @confirmacion @stock
  Escenario: Confirmación de pedido pendiente descuenta stock y fija expiración de diseños
    Dado que el pedido 42 está en estado "pendiente" y posee un diseño adjunto
    Y el producto 7 tiene stock 10
    Cuando se confirma el pedido 42
    Entonces el pedido pasa a estado "produccion"
    Y el stock del producto 7 disminuye a 7 unidades
    Y la fecha de expiración del diseño se establece 7 días después del inicio de producción

  @happy-path @web-senia
  Escenario: Confirmación de pedido web habilitado con seña del 50%
    Dado que el pedido web 42 tiene estado "pendiente", monto 15000.00, saldoRestante 7500.00 y estadoFinanciero "Señado"
    Y el producto 7 tiene stock 10
    Cuando se confirma el pedido 42
    Entonces el pedido pasa a estado "produccion" y el stock disminuye a 7 unidades

  @happy-path @ciclo-operativo
  Escenario: Transición válida de producción a terminado y de terminado a entregado
    Dado que el pedido 42 está en estado "produccion"
    Cuando se marca como terminado pasa a "terminado"
    Y cuando se marca como entregado desde "terminado" pasa a "entregado"

  @happy-path @cancelacion @stock
  Escenario: Cancelación de pedido en producción repone stock descontado
    Dado que el pedido 42 está en estado "produccion" y el producto 7 tiene stock 7
    Cuando se cancela el pedido 42
    Entonces el pedido pasa a estado "cancelado" y el stock del producto 7 se repone a 10 unidades

  @happy-path @cancelacion @pendiente
  Escenario: Cancelación de pedido pendiente o pendiente_pago elimina diseños sin tocar stock
    Dado que el pedido 42 está en estado "<estado_inicial>"
    Cuando se cancela el pedido 42
    Entonces el pedido pasa a estado "cancelado", se eliminan sus diseños y no se consulta ni modifica el stock

    Ejemplos:
      | estado_inicial |
      | pendiente      |
      | pendiente_pago |

  @happy-path @mercadopago @webhook
  Escenario: Confirmación de pago verificado de Mercado Pago descuenta stock e inicia producción
    Dado que el pedido web 42 está en "pendiente_pago" con orden "order-mp-42" y monto 15000.00
    Y el producto 7 tiene stock 10
    Cuando Mercado Pago confirma el cobro de 15000.00 pesos
    Entonces el pedido pasa a "produccion", pagado=true, saldoRestante=0.00 y stock=7
    Y se registra el movimiento en PagoRepository

  # ============================================================================
  # CASOS DE BORDE Y REGLAS DE NEGOCIO (EDGE CASES)
  # ============================================================================

  @edge-case @stock-insuficiente
  Escenario: Rechazo de confirmación por stock insuficiente
    Dado que el pedido 42 está en "pendiente" y requiere 3 unidades
    Y el producto 7 tiene stock 2
    Cuando se intenta confirmar el pedido 42
    Entonces el sistema lanza HTTP 409 CONFLICT con mensaje "No hay stock suficiente de Taza. Disponible: 2."

  @edge-case @pedido-web-sin-pago
  Escenario: Rechazo de confirmación de pedido web sin pago ni seña
    Dado que el pedido web 42 está en "pendiente" con estadoFinanciero "Pendiente de pago" y pagado=false
    Cuando se intenta confirmar el pedido 42
    Entonces el sistema lanza HTTP 409 CONFLICT con mensaje "No se puede confirmar el pedido web sin un pago o seña verificado."

  @edge-case @transiciones-invalidas
  Escenario: Rechazo de saltos o repeticiones en la máquina de estados
    Dado que el pedido 42 está en estado "<estado_actual>"
    Cuando se intenta ejecutar la acción "<accion>"
    Entonces el sistema lanza HTTP 409 CONFLICT con el mensaje "<mensaje>"

    Ejemplos:
      | estado_actual | accion          | mensaje                                                        |
      | produccion    | confirmar       | Solo se pueden confirmar pedidos pendientes.                   |
      | cancelado     | cancelar        | Solo se pueden cancelar pedidos pendientes o en producción.    |
      | pendiente     | marcarTerminado | Solo se pueden terminar pedidos en producción.                 |
      | pendiente     | marcarEntregado | Solo se pueden entregar pedidos terminados.                    |

  @edge-case @proteccion-eliminacion
  Esquema del escenario: Bloqueo de eliminación directa cuando el pedido ya descontó stock
    Dado que el pedido 42 está en estado "<estado_bloqueado>"
    Cuando se intenta eliminar el pedido 42
    Entonces el sistema lanza HTTP 409 CONFLICT indicando que no se puede eliminar un pedido que ya descontó stock

    Ejemplos:
      | estado_bloqueado |
      | produccion       |
      | terminado        |
      | entregado        |

  @edge-case @inmutabilidad-comercial
  Escenario: Bloqueo de modificación de importes en pedido ya en producción
    Dado que el pedido 42 está en estado "produccion" con monto 1000.00
    Cuando se intenta actualizar su monto a 2000.00
    Entonces el sistema lanza HTTP 409 CONFLICT con mensaje "No se pueden modificar productos, cantidades ni importes después de confirmar el pedido."
```

---

## 2. Matriz de Trazabilidad ATDD -> Tests Unitarios (AAA)

| Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :---: | :--- | :--- |
| **CA-01** | `PedidoServiceTest` | `shouldConfirmOrderAndDeductStock_whenOrderIsPendingAndStockIsSufficient()` |
| **RN-03** | `PedidoServiceTest` | `shouldRejectConfirmationWithConflict_whenOrderIsAlreadyInProduction()` |
| **RN-01** | `PedidoServiceTest` | `shouldRejectConfirmationWithConflict_whenStockIsInsufficient()` |
| **RN-02** | `PedidoServiceTest` | `shouldRejectConfirmationWithConflict_whenWebOrderHasNoVerifiedPayment()` |
| **CA-01, RN-02** | `PedidoServiceTest` | `shouldConfirmWebOrderAndDeductStock_whenDepositIsVerified()` |
| **CA-03** | `PedidoServiceTest` | `shouldCancelOrderAndRestoreStock_whenOrderIsInProduction()` |
| **RN-03** | `PedidoServiceTest` | `shouldRejectCancellationWithConflict_whenOrderIsAlreadyCancelled()` |
| **CA-03** | `PedidoServiceTest` | `shouldCancelOrderAndDeleteDesignsWithoutTouchingStock_whenOrderIsPendingOrPendingPayment(String initialStatus)` *(Parametrizado `@ValueSource`)* |
| **CA-02** | `PedidoServiceTest` | `shouldTransitionToFinished_whenOrderIsInProduction()` |
| **CA-02** | `PedidoServiceTest` | `shouldTransitionToDelivered_whenOrderIsFinished()` |
| **RN-03** | `PedidoServiceTest` | `shouldRejectMarkFinishedWithConflict_whenOrderIsNotInProduction()` |
| **RN-03** | `PedidoServiceTest` | `shouldRejectMarkDeliveredWithConflict_whenOrderIsNotFinished()` |
| **RN-05** | `PedidoServiceTest` | `shouldRejectDeletionWithConflict_whenOrderAlreadyDeductedStock(String activeStatus)` *(Parametrizado `@ValueSource`)* |
| **RN-04** | `PedidoServiceTest` | `shouldRejectCommercialChangesWithConflict_whenOrderIsInProduction()` |
| **CA-04** | `PedidoServiceTest` | `shouldConfirmMercadoPagoOrderAndDeductStock_whenPaymentIsValid()` |
