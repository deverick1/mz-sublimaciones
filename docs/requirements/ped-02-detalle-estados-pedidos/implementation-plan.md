# Plan de Implementación y Refactorización TDD — [PED-02] Ciclo Operativo de Pedidos

**Módulo:** Detalle de Pedido, Control de Estados y Stock (`ped-02-detalle-estados-pedidos`)  
**Artefactos Vinculados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/ped-02-detalle-estados-pedidos/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/ped-02-detalle-estados-pedidos/atdd.md)  
**Estándar Aplicado:** `atdd-tdd-aaa-specialist` (Aserción Conceptual Única + AAA + `@ParameterizedTest` + Excepciones con Tipo y Mensaje)

---

## 1. Análisis de Brecha en Pruebas (Test Gap Analysis)

| Problema Detectado en [`PedidoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PedidoServiceTest.java) | Solución bajo `atdd-tdd-aaa-specialist` |
| :--- | :--- |
| **Doble ciclo `ACT -> ASSERT` en un mismo test** (`confirmaPedidoYDescuentaStockUnaSolaVez`, `cancelarPedidoEnProduccionReponeStock`, `avanzaProduccionATerminadoYLuegoAEntregado`). | Aplicar **Single Conceptual Assertion**: dividir cada uno en 2 tests atómicos e independientes (6 tests limpios). |
| **Duplicación en cancelación de pendientes** (`cancelarPedidoPendienteNoModificaStock` y `cancelarPedidoEnPendientePagoNoModificaStock`). | Unificar en un `@ParameterizedTest` con `@ValueSource(strings = {"pendiente", "pendiente_pago"})`. |
| **Cobertura parcial en bloqueo de eliminación** (`noPermiteEliminarPedidoQueYaDescontoStock` solo prueba `"terminado"`). | Parametrizar con `@ValueSource(strings = {"produccion", "terminado", "entregado"})` cubriendo los 3 estados protegidos. |
| **`assertThrows` sin verificación de HTTP Status ni mensaje** (8 ocurrencias). | Capturar `ResponseStatusException ex` y asertar `HttpStatus.CONFLICT` y `ex.getReason()`. |
| **Ausencia de bloques AAA y nombres en español.** | Segregar `// ARRANGE`, `// ACT`, `// ASSERT` y renombrar a `should[ExpectedBehavior]_[WhenSpecificCondition]()`. |

---

## 2. Diagrama de Estados Operativos del Pedido

```mermaid
stateDiagram-v2
    [*] --> pendiente_pago : Checkout Web (Mercado Pago)
    [*] --> pendiente : Checkout Web (Transferencia) / Pedido Manual

    pendiente_pago --> produccion : Webhook MP verificado\n[Descuenta Stock + Registra Pago]
    pendiente_pago --> cancelado : Cancelación / Nuevo Checkout\n[Elimina Diseños]

    pendiente --> produccion : confirmar()\n[Verifica Pago Web + Descuenta Stock + +7d Expiración]
    pendiente --> cancelado : cancelar()\n[Elimina Diseños]

    produccion --> terminado : marcarTerminado()
    produccion --> cancelado : cancelar()\n[Repone Stock]

    terminado --> entregado : marcarEntregado()
```

---

## 3. Fases de Ejecución TDD (Pendiente de Aprobación)

1. **Fase RED / Refactor de Tests:**
   - Refactorizar [`PedidoServiceTest.java`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/src/test/java/com/analista/mzsublimaciones/PedidoServiceTest.java) en **15 tests/casos atómicos** bajo patrón AAA.
2. **Fase GREEN:**
   - Ejecutar `./mvnw.cmd test "-Dtest=PedidoServiceTest"` y verificar 100% de aprobados sin tocar lógica de producción.
3. **Fase REFACTOR & Cierre:**
   - Crear `docs/requirements/ped-02-detalle-estados-pedidos/walkthrough.md`.
