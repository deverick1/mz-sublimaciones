# Plan de Implementación Técnica — [M07] Gestión de Taller & Máquina de Estados Operativos

**Módulo:** `M07` (`v3-07-gestion-taller-maquina-estados`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M07`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M07)

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M07` |
| :--- | :--- | :--- |
| Esquema Flyway (`V1`–`V4`) | Ya dispone de `estado_v3`, `requiere_reposicion`, `stock_descontado`, `fecha_creacion`, `fecha_inicio_produccion`, `detalle_pedido_archivos` y `movimientos_stock` (`CANCELACION`). | **No requiere migración `V5`.** Se apoya completamente en `V1`–`V4`. |
| [`PedidoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoService.java) & [`PedidoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PedidoController.java) | Gestionan transiciones legadas por strings sin `estadoV3`, sin bloqueo por `saldoPendiente > 0.00` en `ENTREGADO`, restituyen sobre `Producto.stock` en vez de `InsumoBase` + `MovimientoStock(CANCELACION)` y no exponen `DetallePedidoArchivo`. | Crear **`TallerPedidoService`** + **`TallerPedidoController`** (`/api/pedidos/taller/**`) manteniendo intacto `PedidoService` y sus `18` tests heredados. |
| [`PedidoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/PedidoRepository.java) | Carece de consulta filtrable para la cola operativa de taller. | Añadir `@Query` `findColaTaller(EstadoPedidoV3 estadoV3, Boolean requiereReposicion, CanalPedido canal)` filtrando solo pedidos v3.1 (`p.estadoV3 is not null`). |
| [`TallerDisenoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/TallerDisenoController.java) | Ya transmite archivos privados vía streaming (`GET /api/pedidos/disenos/privado?storageKey=...`) para `ADMIN`/`EMPLEADO`. | Enlazar cada `TallerArchivoDto` directamente con esta URL codificada en UTF-8. |

---

## 2. Diagramas de Arquitectura

### 2.1. Máquina de Estados Operativos (`stateDiagram-v2`)
```mermaid
stateDiagram-v2
    [*] --> PENDIENTE_PAGO : Digital Puro Web
    [*] --> PENDIENTE_SENA : Fisico / Mixto Web

    PENDIENTE_PAGO --> SENADO : Seña 50%
    PENDIENTE_PAGO --> PAGADO_DISPONIBLE : Total 100%
    SENADO --> PAGADO_DISPONIBLE : Saldo 50%

    PENDIENTE_SENA --> CONFIRMADO : Pago >= 50% (Descuenta InsumoBase)
    CONFIRMADO --> EN_PRODUCCION : Taller inicia produccion
    EN_PRODUCCION --> TERMINADO : Taller finaliza trabajo
    TERMINADO --> ENTREGADO : Solo si saldo_pendiente == 0.00

    PENDIENTE_PAGO --> CANCELADO : Cancelar (sin tocar stock)
    PENDIENTE_SENA --> CANCELADO : Cancelar (sin tocar stock)
    SENADO --> CANCELADO : Cancelar (sin tocar stock)
    CONFIRMADO --> CANCELADO : Cancelar + restituir InsumoBase
    EN_PRODUCCION --> CANCELADO : Cancelar + restituir InsumoBase
```

### 2.2. Flujo de Cancelación con Restitución Transaccional
```mermaid
flowchart TD
    CAN["POST /api/pedidos/taller/{id}/cancelar"] --> LOCK["DB: findByIdForUpdate(id)"]
    LOCK --> CHK{"Estado es TERMINADO, ENTREGADO, PAGADO_DISPONIBLE o CANCELADO?"}
    CHK -->|"Si"| E409["409 Conflict"]
    CHK -->|"No"| STK{"stockDescontado == true?"}
    STK -->|"No (PENDIENTE_PAGO/PENDIENTE_SENA/SENADO)"| FIN["estadoV3 = CANCELADO, descargaHabilitada = false"]
    STK -->|"Si (CONFIRMADO/EN_PRODUCCION)"| REST["Para cada item con insumoBaseId: findByIdForUpdate + stockActual += cantidad + MovimientoStock(CANCELACION)"]
    REST --> FLAGS["stockDescontado = false, requiereReposicion = false"]
    FLAGS --> FIN
```

---

## 3. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear/ampliar en `src/test/java/com/analista/mzsublimaciones/` bajo `// ARRANGE`, `// ACT`, `// ASSERT`:
1. `TallerPedidoServiceTest.java`:
   - Filtrado de cola de taller (`listarColaTaller`) con alerta `"A Producir"`.
   - Detalle de taller con archivos `FRENTE`/`ESPALDA` y URL streaming + ocultamiento de costos para `EMPLEADO` vs visibilidad para `ADMIN`.
   - Flujo completo `CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO` con saldo `0.00` (verificando `fechaInicioProduccion` y sync de `estado`).
   - Bloqueo `409 Conflict` en `TERMINADO -> ENTREGADO` cuando `saldoPendiente > 0.00` o `!pagado`.
   - Matriz parametrizada (`@MethodSource`) de transiciones inválidas (`409 Conflict`).
   - Cancelación con restitución automática de `InsumoBase` + `MovimientoStock(CANCELACION)` en `CONFIRMADO`/`EN_PRODUCCION`, cancelación sin tocar stock en `PENDIENTE_SENA`/`SENADO`, y rechazo `409 Conflict` en `TERMINADO`/`ENTREGADO`/`PAGADO_DISPONIBLE`/`CANCELADO`.
2. `TallerPedidoControllerTest.java`:
   - Verificación JSON `@JsonInclude(NON_NULL)` (ausencia de costos/ganancias para `EMPLEADO` y presencia para `ADMIN`), serialización de `TallerArchivoDto` y códigos HTTP en `/api/pedidos/taller/**`.
3. Ampliación de `SecurityAccessTest.java`:
   - Cobertura RBAC (`401`, `403` `CLIENTE`, acceso `EMPLEADO`/`ADMIN`) en todos los endpoints `/api/pedidos/taller/**`.

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
Implementar en `src/main/`:
1. DTOs (`CambiarEstadoTallerRequest`, `CancelarPedidoTallerRequest`, `TallerArchivoDto`, `TallerItemDetalleDto`, `TallerPedidoResumenDto`, `TallerPedidoDetalleResponse`).
2. `PedidoRepository.findColaTaller(...)`.
3. `TallerPedidoService` y `TallerPedidoController`.

### Fase 4 — TDD REFACTOR, Walkthrough & Roadmap
1. Revisar limpieza DRY y re-ejecutar `./mvnw.cmd test` completo verificando **100% en verde**.
2. Generar `docs/requirements/v3-07-gestion-taller-maquina-estados/walkthrough.md` y actualizar `docs/ROADMAP-MODULOS-MVP-V3.md` marcando `M07` como `✅ Completado`.

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **Doble restitución de stock al cancelar pedidos** | Inflar erróneamente `InsumoBase.stockActual`. | Usar `findByIdForUpdate` sobre `Pedido`, validar que `CANCELADO` no sea re-cancelable (`409`) y apagar `stockDescontado = false` al restituir. |
| **Restituir ítems digitales como si fueran físicos** | Fallo o `NullPointerException` en ítems `DIGITAL_PACK`. | Verificar `item.getInsumoBaseId() != null` y apagar `item.setDescargaHabilitada(false)` en packs digitales al cancelar. |
| **Filtración de costos en cola o detalle de taller al `EMPLEADO`** | Violación `RNF01`. | Excluir costos del DTO de cola y aplicar `@JsonInclude(NON_NULL)` nulificando costos cuando `rol != ADMIN` en el DTO de detalle. |
| **Rotura de tests heredados en `PedidoServiceTest`** | Regresión en la suite de `361` tests. | Implementar `/api/pedidos/taller/**` separado de `/api/pedidos/{id}/{accion}` heredado sin alterar las firmas de `PedidoService`. |
