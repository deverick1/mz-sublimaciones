# Requerimiento de Negocio — [M07] Gestión de Taller & Máquina de Estados Operativos

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M07` |
| **Module Slug** | `v3-07-gestion-taller-maquina-estados` |
| **Referencias Spec / ADR** | `RF09`, `RF10` (candado entrega), `RF11` (alerta `"A Producir"` y restitución por cancelación), `CU05`, `RNF01`, `RNF03`, `ADR-001` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | `ADMIN` y `EMPLEADO` (`/api/pedidos/taller/**`) · `CLIENTE` y anónimo bloqueados (`403` / `401`) · Costos/ganancias ocultos para `EMPLEADO` (`RNF01`) |
| **Dependencias** | `M05` (`✅ Completado`) · `M06` (`✅ Completado`) |
| **Esquema DB** | Reutiliza íntegramente Flyway `V1`–`V4` (no requiere migración `V5`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como Operador de Taller (`EMPLEADO` o `ADMIN`) (`RF09`, `RF11`, `CU05`),**  
   **necesito** consultar la cola de pedidos filtrable por estado, canal (`WEB`/`PRESENCIAL`) y alerta **"A Producir"** (`requiere_reposicion = true`), abrir su detalle integral y descargar los archivos gráficos adjuntos por cara (`UNICA`, `FRENTE`, `ESPALDA`),  
   **para** organizar la producción en taller sin revelar costos ni ganancias al `EMPLEADO`.

2. **HU-02 — Como Operador de Taller (`EMPLEADO` o `ADMIN`) (`RF09`, `RF10`, `CU05`),**  
   **necesito** hacer avanzar los pedidos paso a paso siguiendo estrictamente la máquina de estados `CONFIRMADO` $\rightarrow$ `EN_PRODUCCION` $\rightarrow$ `TERMINADO` $\rightarrow$ `ENTREGADO`,  
   **para** evitar saltos, retrocesos o entregas físicas mientras exista `saldo_pendiente > 0.00`.

3. **HU-03 — Como Operador de Taller (`EMPLEADO` o `ADMIN`) (`RF11`),**  
   **necesito** cancelar pedidos pendientes o en curso (`CONFIRMADO`/`EN_PRODUCCION`) restituyendo automáticamente los insumos previamente descontados con registro `MovimientoStock(CANCELACION)` bajo bloqueo `PESSIMISTIC_WRITE`, e impidiendo cancelar órdenes ya terminadas o entregadas,  
   **para** mantener cuadrado el inventario de prendas y tazas sin reposiciones manuales erróneas.

---

## 3. Criterios de Aceptación

### `CA-01` — Cola de Taller Filtrable (`GET /api/pedidos/taller`)
1. Endpoint protegido exclusivamente para **`ADMIN` y `EMPLEADO`** (`401` anónimo, `403` `CLIENTE`).
2. Admite filtros opcionales acumulados (`?estado=`, `?requiereReposicion=`, `?canal=`):
   - Sin parámetros, lista los pedidos v3.1 ordenados por prioridad de producción (`fechaCreacion ASC` / `id ASC`), excluyendo si corresponde o permitiendo filtrar todos los estados operativos.
   - Expone bandera visible `requiereReposicion` (`"A Producir"`), `habilitadoParaEntrega = (saldoPendiente == 0.00 && pagado)`, `saldoPendiente`, `canal`, `estadoV3`, `fechaInicioProduccion` y `cantidadItems`.
   - **Nunca** incluye `costoTotal`, `gananciaEstimada` ni `costoUnitarioAplicado` en la vista resumida de cola.

---

### `CA-02` — Detalle de Pedido en Taller y Archivos por Cara (`GET /api/pedidos/taller/{pedidoId}`)
1. Devuelve el detalle completo del pedido (`404 Not Found` si no existe) incluyendo especificaciones por ítem (`talle`, `color`, `tecnicaAplicada`, `notasDiseno`, `precioUnitarioAplicado`, `subtotal`) y todos los archivos `DetallePedidoArchivo` (`UNICA`, `FRENTE`, `ESPALDA`) vinculados a cada `PedidoItem`.
2. Cada archivo expone la ruta autenticada directa de descarga streaming de taller (`M03`):
   `/api/pedidos/disenos/privado?storageKey=<clave_codificada>`.
3. **Ocultamiento estricto al `EMPLEADO` (`RNF01`):**
   - Si autentica un `EMPLEADO`, omite `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` (`null` con `@JsonInclude(NON_NULL)`).
   - Si autentica un `ADMIN`, los incluye con precisión `BigDecimal`.

---

### `CA-03` — Máquina de Estados Operativos Secuencial (`POST /api/pedidos/taller/{pedidoId}/estado`)
1. Opera bajo bloqueo pesimista `pedidoRepository.findByIdForUpdate(pedidoId)`.
2. Rechaza payload sin `nuevoEstado` con `400 Bad Request`.
3. Únicas transiciones operativas permitidas:
   - **`CONFIRMADO` $\rightarrow$ `EN_PRODUCCION`**: registra `fechaInicioProduccion = LocalDateTime.now()`, actualiza `estadoV3 = EN_PRODUCCION` y `estado = "produccion"`.
   - **`EN_PRODUCCION` $\rightarrow$ `TERMINADO`**: actualiza `estadoV3 = TERMINADO` y `estado = "terminado"`. *(En `M08` se conectará el disparador `@Async` de email al pasar a `TERMINADO`.)*
   - **`TERMINADO` $\rightarrow$ `ENTREGADO`**: habilitado **únicamente si `saldoPendiente == 0.00` y `pagado == true`**; actualiza `estadoV3 = ENTREGADO` y `estado = "entregado"`.
4. Cualquier salto (ej. `CONFIRMADO -> TERMINADO`), retroceso (ej. `TERMINADO -> EN_PRODUCCION`) o transición desde estados iniciales/finales (`PENDIENTE_SENA`, `SENADO`, `PAGADO_DISPONIBLE`, `CANCELADO`, `ENTREGADO`) lanza **`409 Conflict`** (`"Transición de estado de taller no permitida"`).

---

### `CA-04` — Candado Inquebrantable de Entrega Ante Saldo Pendiente (`RF10`, `CU05`)
1. Si se solicita pasar de `TERMINADO` a `ENTREGADO` mientras `saldoPendiente > 0.00` o `!pedido.isPagado()`, el sistema **bloquea estrictamente** la operación lanzando **`409 Conflict`** (`"No se puede marcar como ENTREGADO un pedido con saldo pendiente"`).
2. El pedido permanece en `TERMINADO` hasta que el cliente abone online (`M05`) o en Caja (`M06`).

---

### `CA-05` — Cancelación con Restitución Automática de Stock (`POST /api/pedidos/taller/{pedidoId}/cancelar`)
1. Opera bajo bloqueo pesimista `findByIdForUpdate(pedidoId)`.
2. Estados cancelables:
   - **Pre-producción sin stock descontado** (`PENDIENTE_PAGO`, `PENDIENTE_SENA`, `SENADO`): pasa a `CANCELADO` (`estado = "cancelado"`) sin tocar `InsumoBase`.
   - **En taller con stock descontado** (`CONFIRMADO`, `EN_PRODUCCION`): si `pedido.isStockDescontado()`, recorre los ítems físicos con `insumoBaseId != null`, adquiere `insumoBaseRepository.findByIdForUpdate(insumoBaseId)`, incrementa `stockActual = stockActual + item.getCantidad()`, persiste `MovimientoStock` con `tipo = CANCELACION`, `cantidadDelta = +item.getCantidad()`, `stockResultante`, `pedidoId` y `usuario = operador`, marca `stockDescontado = false` y `requiereReposicion = false`, deshabilita `descargaHabilitada = false` y cambia `estadoV3 = CANCELADO` (`estado = "cancelado"`).
3. Estados no cancelables (`TERMINADO`, `ENTREGADO`, `PAGADO_DISPONIBLE`, `CANCELADO`): rechaza con **`409 Conflict`** (`"No se puede cancelar un pedido terminado, entregado, digital pagado o ya cancelado"`).

---

### `CA-06` — Matriz RBAC y Compatibilidad con Suites Previas
1. `/api/pedidos/taller/**` heredado bajo `/api/pedidos/**` exige rol `ADMIN` o `EMPLEADO` (`401` anónimo, `403` `CLIENTE`).
2. Se preservan intactos los endpoints y tests de `PedidoServiceTest` (`18` tests), `TallerDisenoController` y `M05`/`M06`.

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Secuencialidad Estricta):** Ningún pedido puede avanzar a producción sin pago inicial (`CONFIRMADO`), ni entregarse sin estar `TERMINADO`.
* **RN-02 (Deuda Cero para `ENTREGADO`):** `saldoPendiente == 0.00` es condición obligatoria para `TERMINADO -> ENTREGADO`.
* **RN-03 (Unicidad de Restitución):** El candado `stockDescontado = false` tras cancelar impide restituir inventario dos veces.
* **RN-04 (Confidencialidad `RNF01`):** El `EMPLEADO` nunca visualiza `costoTotal`, `gananciaEstimada` ni `costoUnitarioAplicado`.
* **RN-05 (Auditoria Completa):** Cada cambio de stock por cancelación registra `MovimientoStock(CANCELACION)` con `usuario` y `pedidoId`.
