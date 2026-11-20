# Walkthrough de Verificación — [M06] Pedidos Presenciales (Mostrador) & Caja de Saldos

**Módulo:** `M06` (`v3-06-pedidos-presenciales-caja`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-19`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Contratos DTO y Esquema DB Reutilizado (`V1`–`V4`)
- No se requirió migración Flyway `V5`: se reutilizó íntegramente el esquema `V4__m05_checkout_mercadopago_webhooks.sql` en `mz_2026`.
- Nuevos DTOs en `com.analista.mzsublimaciones.Dto`:
  - [`ClienteMostradorRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ClienteMostradorRequest.java) y [`PedidoPresencialRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PedidoPresencialRequest.java)
  - [`PedidoOperativoResponse.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PedidoOperativoResponse.java) y [`PedidoOperativoItemDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PedidoOperativoItemDto.java) con `@JsonInclude(JsonInclude.Include.NON_NULL)` para omitir en JSON `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` cuando el operador es `EMPLEADO`.
  - [`CobrarSaldoCajaRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CobrarSaldoCajaRequest.java), [`CobroSaldoResponse.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CobroSaldoResponse.java), [`PagoCajaItemDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PagoCajaItemDto.java) y [`ResumenCajaPedidoResponse.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ResumenCajaPedidoResponse.java).

### Servicios, Helper DRY y Controladores REST
- [**`PedidoAcreditacionSupport.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoAcreditacionSupport.java): helper DRY que unifica el cálculo `BigDecimal` (`scale=2`, `HALF_UP`), transiciones de estado (`SENADO` → `PAGADO_DISPONIBLE`, `CONFIRMADO`), descuento único de `InsumoBase` `"A Producir"` con `findByIdForUpdate` (`requiereReposicion = true`, `MovimientoStock(VENTA)` con operador), desbloqueo digital cuando `saldoPendiente == 0.00` y validación de diseños privados para [`CheckoutProService`](../../../src/main/java/com/analista/mzsublimaciones/Service/CheckoutProService.java), [`MercadoPagoWebhookService`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoWebhookService.java), `PedidoPresencialService` y `CajaSaldoService`.
- [**`PedidoPresencialService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoPresencialService.java) y [**`MostradorPedidoController.java`**](../../../src/main/java/com/analista/mzsublimaciones/Controller/MostradorPedidoController.java) (`POST /api/pedidos/presencial`):
  - Resuelve cliente existente (`404` si no existe) o registra cliente mostrador rápido (`usuario = null`), cotiza con `PricingEngineService`, exige pago inicial $\ge 50\%$ y $\le 100\%$ en `EFECTIVO` o `MERCADO_PAGO`, registra `Pago` con `registradoPorId`, descuenta stock `"A Producir"` cuando corresponde y oculta costos/ganancias al `EMPLEADO`.
- [**`CajaSaldoService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/CajaSaldoService.java) y [**`CajaSaldoController.java`**](../../../src/main/java/com/analista/mzsublimaciones/Controller/CajaSaldoController.java) (`POST /api/pagos/caja/saldo`, `GET /api/pagos/caja/pedido/{pedidoId}`):
  - Ejecuta cobro bajo `findByIdForUpdate`, rechaza pedidos cancelados o saldados (`409`), montos $\le 0$, sobrepagos y señas iniciales `< 50%` (`400`), registra `Pago` en `"Caja"` con `registradoPorId`, preserva estados activos de taller (`TERMINADO`/`EN_PRODUCCION`/`CONFIRMADO`) sin re-descontar stock, desbloquea `DIGITAL_PACK` y marca `habilitadoParaEntrega = true` al completar el $100\%$.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de regresión tras el último refactor DRY (`./mvnw.cmd test`):

```text
Tests run: 361, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 23.172 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| `PedidoPresencialServiceTest` *(nuevo M06)* | `12` | ✅ 0 fallos | Alta física `ADMIN` (cliente nuevo + costos visibles), alta `EMPLEADO` ("A Producir" sin costos), `DIGITAL_PACK` 50%/100%, mixto, validaciones `400` |
| `CajaSaldoServiceTest` *(nuevo M06)* | `11` | ✅ 0 fallos | Desbloqueo digital `SENADO` → `PAGADO_DISPONIBLE`, preservación de `TERMINADO` sin doble descuento, primer cobro `PENDIENTE_SENA`, rechazos `400`/`404`/`409` y resumen |
| `MostradorYCajaControllerTest` *(nuevo M06)* | `5` | ✅ 0 fallos | `@JsonInclude(NON_NULL)` ocultando costos/ganancias en JSON para `EMPLEADO`, exposición para `ADMIN`, `201`/`200`/`409` |
| `SecurityAccessTest` *(ampliado M06)* | `73` | ✅ 0 fallos | RBAC `POST /api/pedidos/presencial`, `POST /api/pagos/caja/saldo` y `GET /api/pagos/caja/pedido/999999` (`401`/`403`/acceso `EMPLEADO`/`ADMIN`) |
| `CheckoutProServiceTest` + `MercadoPagoWebhookServiceTest` *(refactor DRY)* | `21` | ✅ 0 fallos | Delegación a `PedidoAcreditacionSupport` sin regresiones en `M05` |
| `PagoServiceTest` + `PagoControllerTest` + resto (`M01`–`M05` y legado) | `239` | ✅ 0 fallos | Compatibilidad intacta (`0` regresiones) |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01`, `CA-02` (Mostrador + Seña $\ge 50\%$) | ✅ | `PedidoPresencialServiceTest` (`400` bajo seña mínima, `> total`, sin cliente, método inválido). |
| `CA-03` (Estados, `"A Producir"`, Digital) | ✅ | Stock negativo con `MovimientoStock(VENTA, usuario=operador)` y `descargaHabilitada = true` solo al 100%. |
| `CA-04`, `RN-05` (`RNF01` Ocultamiento Costos) | ✅ | `PedidoPresencialServiceTest` + `MostradorYCajaControllerTest` (`null` y ausentes en JSON para `EMPLEADO`). |
| `CA-05`, `CA-06` (`PESSIMISTIC_WRITE` Caja) | ✅ | `CajaSaldoServiceTest` (bloqueo `findByIdForUpdate`, rechazo sobrepago/cancelado/saldado, sin doble descuento). |
| `CA-07` (Resumen Caja + RBAC + Legado) | ✅ | `CajaSaldoServiceTest`, `MostradorYCajaControllerTest`, `SecurityAccessTest`, `PagoServiceTest`, `PagoControllerTest`. |
