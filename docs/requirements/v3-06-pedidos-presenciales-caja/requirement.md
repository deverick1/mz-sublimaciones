# Requerimiento de Negocio — [M06] Pedidos Presenciales (Mostrador) & Caja de Saldos

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M06` |
| **Module Slug** | `v3-06-pedidos-presenciales-caja` |
| **Referencias Spec / ADR** | `RF08`, `RF10`, `RF11`, `CU04`, `CU06`, `RNF01`, `RNF03`, `RNF04`, `ADR-001` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | `ADMIN` y `EMPLEADO` (`/api/pedidos/presencial` y `/api/pagos/caja/**`) · `CLIENTE` y anónimo bloqueados (`403` / `401`) · Costos/ganancias ocultos para `EMPLEADO` (`RNF01`) |
| **Dependencias** | `M01` (`✅`) · `M02` (`✅`) · `M03` (`✅`) · `M04` (`✅`) · `M05` (`✅`) |
| **Esquema DB** | Reutiliza íntegramente Flyway `V1`–`V4` (no requiere migración `V5`). |

---

## 2. Historias de Usuario

1. **HU-01 — Como Operador de Mostrador (`EMPLEADO` o `ADMIN`) (`RF08`, `CU04`),**  
   **necesito** registrar un pedido `PRESENCIAL` en el local seleccionando un cliente existente o dando de alta un cliente rápido de mostrador (sin cuenta web obligatoria), cotizando los ítems con el motor oficial `PricingEngineService` (`BigDecimal`) y acreditando en el mismo acto la seña ($\ge 50\%$) o el total ($100\%$) en `EFECTIVO` o `MERCADO_PAGO`,  
   **para** confirmar inmediatamente la orden hacia taller o liberar el pack digital al cliente presencial con descuento automático de insumos y trazabilidad de quién operó.

2. **HU-02 — Como Operador de Caja (`EMPLEADO` o `ADMIN`) (`RF10`, `CU06`),**  
   **necesito** cobrar en Caja pagos parciales o el `SALDO_RESTANTE` de pedidos existentes (tanto `WEB` como `PRESENCIAL`) bajo bloqueo pesimista `PESSIMISTIC_WRITE`, impidiendo sobrepagos o señas menores al $50\%$ y registrando `registrado_por_id`,  
   **para** completar el $100\%$ del importe y habilitar de forma segura la entrega física en taller y/o las descargas de packs digitales pendientes.

3. **HU-03 — Como Administrador del Negocio (`ADMIN`) (`RNF01`),**  
   **necesito** que todo endpoint de Mostrador y Caja devuelva los totales, saldos y pagos en `BigDecimal`, pero **omita estrictamente** `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` cuando quien opera es `EMPLEADO`,  
   **para** proteger la confidencialidad de márgenes y costos internos del taller sin frenar la operación diaria del mostrador.

---

## 3. Criterios de Aceptación

### `CA-01` — Alta de Pedido Presencial (`POST /api/pedidos/presencial`)
1. Accesible exclusivamente para **`ADMIN` y `EMPLEADO`** (`401` anónimo, `403` `CLIENTE`).
2. Resolución del cliente:
   - Permite indicar un `clienteId` existente (`404 Not Found` si no existe) **o** enviar `clienteNuevo` (`nombre` obligatorio, más `apellido`, `telefono`, `email`, `direccion` opcionales) creándolo en `clientes` con `usuario = null` (cliente mostrador sin login).
   - Rechaza con `400 Bad Request` si no se informa ni `clienteId` ni `clienteNuevo` válido.
3. Reutiliza `PricingEngineService.cotizarInterno(...)` sobre `BigDecimal` (tramos $Q_{\text{sub}}$ en textil Sublimación, tarifas fijas DTF, tazas/lisos y `DIGITAL_PACK`), ignorando cualquier precio manipulado en cliente.
4. Valida archivos privados opcionales bajo `private/disenos-clientes/` sin traversal y doble cara (`FRENTE` + `ESPALDA`) cuando `requiereDosCaras == true`, y valida dirección si `formaEntrega == ENVIO`.

---

### `CA-02` — Pago Inicial en Mostrador ($\ge 50\%$ hasta $100\%$) y Registro Contable
1. Exige `metodoPago` válido (`EFECTIVO` o `MERCADO_PAGO`) y `montoAbonado` en `BigDecimal`:
   - Rechaza `montoAbonado <= 0.00` (`400 Bad Request`).
   - Sea `seniaMinima = total * 0.50` (`HALF_UP` a 2 decimales): si `montoAbonado < seniaMinima` $\rightarrow$ **`400 Bad Request`** (`"La seña inicial mínima en mostrador es del 50% del total del pedido"`).
   - Si `montoAbonado > total` $\rightarrow$ **`400 Bad Request`** (`"El monto abonado no puede superar el total del pedido"`).
2. Determina `tipoPago` (`TOTAL_100` si `montoAbonado == total`, si no `SENA_50`).
3. Persiste `Pedido` con `canal = PRESENCIAL`, `codigo` único `MZ-...`, `totalDecimal`, `costoTotal`, `gananciaEstimada`, `montoPagado = montoAbonado`, `saldoPendiente = total - montoAbonado`, sincronizando campos heredados (`monto`, `saldoRestante`, `pagado`, `estado`, `estadoFinanciero`).
4. Persiste `Pago` con `montoDecimal = montoAbonado`, `metodo = metodoPago.name()`, `tipoPago`, `canalRecepcion = "Mostrador"`, `referenciaComprobante`, `registradoPorId = operador.getId()`, `fechaHora = now()`.

---

### `CA-03` — Transiciones de Estado, Stock `"A Producir"` y Desbloqueo Digital en Mostrador
1. **Modalidad Digital Puro (solo `DIGITAL_PACK`):**
   - Si `saldoPendiente == 0.00` (`TOTAL_100`) $\rightarrow$ `estadoV3 = PAGADO_DISPONIBLE`, `pagado = true`, y habilita `descargaHabilitada = true` en todos los ítems.
   - Si `saldoPendiente > 0.00` (`SENA_50` o parcial $< 100\%$) $\rightarrow$ `estadoV3 = SENADO`, `pagado = false`, y mantiene `descargaHabilitada = false`.
   - Nunca descuenta stock ni genera `MovimientoStock`.
2. **Modalidad Física o Mixta:**
   - Transiciona directamente a `estadoV3 = CONFIRMADO` (`estado = "confirmado"`).
   - Descuenta una sola vez (`stockDescontado = true`) cada `InsumoBase` asociado (`findByIdForUpdate`), permitiendo stock negativo (`nuevoStock < 0` $\rightarrow$ `requiereReposicion = true`), registrando `MovimientoStock(VENTA)` con `usuario = operador`.
   - En pedidos mixtos, las líneas `DIGITAL_PACK` se desbloquean únicamente si `saldoPendiente == 0.00`.

---

### `CA-04` — Ocultamiento Estricto de Costos y Ganancias al `EMPLEADO` (`RNF01`)
1. Cuando el usuario autenticado posee rol **`EMPLEADO`**, tanto `PedidoOperativoResponse` como `PedidoOperativoItemDto` establecen en **`null`** (y omiten en JSON vía `@JsonInclude(NON_NULL)`) los campos:
   - `costoTotal`
   - `gananciaEstimada`
   - `costoUnitarioAplicado`
2. Cuando el usuario autenticado posee rol **`ADMIN`**, dichos campos se devuelven completos con precisión `BigDecimal` de 2 decimales.

---

### `CA-05` — Cobro de Saldos en Caja (`POST /api/pagos/caja/saldo`) con `PESSIMISTIC_WRITE`
1. Accesible exclusivamente para **`ADMIN` y `EMPLEADO`** (`401` anónimo, `403` `CLIENTE`).
2. Adquiere bloqueo pesimista `pedidoRepository.findByIdForUpdate(pedidoId)` (`404 Not Found` si el pedido no existe).
3. Validaciones de negocio:
   - Si el pedido está `CANCELADO` (`estadoV3 == CANCELADO` o `estado == "cancelado"`) $\rightarrow$ `409 Conflict`.
   - Si `saldoPendiente <= 0.00` o `pagado == true` $\rightarrow$ `409 Conflict` (`"El pedido ya se encuentra saldado al 100%"`).
   - Valida `metodo` (`EFECTIVO` o `MERCADO_PAGO`), `monto > 0.00` (`400 Bad Request`), y `monto <= saldoPendiente` (`400 Bad Request` `"El monto ingresado supera el saldo pendiente del pedido"`).
   - Si el pedido aún **no tenía pagos previos** (`montoPagado == 0.00`), exige `monto >= total * 0.50` (`400 Bad Request` `"El pago inicial mínimo debe cubrir al menos el 50% del total del pedido"`).
4. Registra `Pago` con `canalRecepcion = "Caja"`, `registradoPorId = operador.getId()`, `tipoPago = SALDO_RESTANTE` (o `SENA_50`/`TOTAL_100` si era primer cobro).

---

### `CA-06` — Efectos de Cobrar y Saldar al $100\%$ en Caja
1. Actualiza `montoPagado`, `saldoPendiente = max(0.00, total - montoPagado)`, `saldoRestante`, `pagado = (saldoPendiente == 0.00)` y `estadoFinanciero` (`PAGADO` o `SENIADO`).
2. **Desbloqueo Digital al completar $100\%$:** si `saldoPendiente == 0.00`, actualiza `descargaHabilitada = true` en todas las líneas `DIGITAL_PACK` del pedido y, si el pedido es **digital puro**, transiciona `estadoV3 = PAGADO_DISPONIBLE`.
3. **Pedidos Físicos o Mixtos ya iniciados en taller:** si estaba `CONFIRMADO`, `EN_PRODUCCION` o `TERMINADO`, **conserva su estado operativo actual** sin retroceder ni volver a descontar stock (`!pedido.isStockDescontado()` actúa como candado). Si un pedido web pendiente (`PENDIENTE_SENA`) recibe su primer cobro presencial en Caja, pasa a `CONFIRMADO` y descuenta `InsumoBase` una sola vez.
4. `CobroSaldoResponse` informa explícitamente `habilitadoParaEntrega = (saldoPendiente == 0.00)` y `descargasHabilitadas`.

---

### `CA-07` — Consulta Resumen de Caja por Pedido (`GET /api/pagos/caja/pedido/{pedidoId}`) y Seguridad RBAC
1. `GET /api/pagos/caja/pedido/{pedidoId}` protegido para `ADMIN` y `EMPLEADO` (`401` anónimo, `403` `CLIENTE`, `404` si no existe).
2. Devuelve estado financiero, totales, saldo, indicador `habilitadoParaEntrega` e historial de `Pago` en orden cronológico sin exponer costos ni ganancias.
3. Mantiene intacta toda la retrocompatibilidad con `PagoService`, `PagoController` y `PedidoController` legados y sus suites de prueba existentes.

---

## 4. Reglas de Negocio y Restricciones Operativas

* **RN-01 (Precisión `BigDecimal`):** Todo cálculo monetario en Mostrador y Caja utiliza `BigDecimal` escala `2` con `RoundingMode.HALF_UP`.
* **RN-02 (Piso de Seña $\ge 50\%$ y No Sobrepago):** Todo primer pago en Mostrador o Caja exige $\ge 50\%$ del total y ningún cobro puede exceder `saldo_pendiente`.
* **RN-03 (Unicidad de Descuento de Stock):** El candado `Pedido.stockDescontado` impide descontar `InsumoBase` más de una vez ante múltiples pagos (ej. Seña en mostrador/web + Saldo en Caja).
* **RN-04 (Candado Único de Entrega y Descarga):** `descargaHabilitada` en packs digitales y `habilitadoParaEntrega` en pedidos físicos exigen estrictamente `saldo_pendiente == 0.00`.
* **RN-05 (Confidencialidad `EMPLEADO` vs `ADMIN`):** Ninguna respuesta emitida hacia rol `EMPLEADO` incluye `costoTotal`, `gananciaEstimada` ni `costoUnitarioAplicado`.
* **RN-06 (Trazabilidad Completa):** Todo `Pago` de mostrador/caja registra `registradoPorId`, y todo descuento de stock registra `MovimientoStock.usuario = operador`.
