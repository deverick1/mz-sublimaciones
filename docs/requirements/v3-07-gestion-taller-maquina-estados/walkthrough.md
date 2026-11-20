# Walkthrough de Verificación — [M07] Gestión de Taller & Máquina de Estados Operativos

**Módulo:** `M07` (`v3-07-gestion-taller-maquina-estados`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-19`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Contratos DTO y Esquema DB Reutilizado (`V1`–`V4`)
- No se requirió migración Flyway `V5`: se reutilizó íntegramente el esquema `V4__m05_checkout_mercadopago_webhooks.sql` en `mz_2026`.
- Nuevos DTOs en `com.analista.mzsublimaciones.Dto`:
  - [`CambiarEstadoTallerRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CambiarEstadoTallerRequest.java) y [`CancelarPedidoTallerRequest.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CancelarPedidoTallerRequest.java).
  - [`TallerArchivoDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerArchivoDto.java) con enlace directo al streaming privado `/api/pedidos/disenos/privado?storageKey=...`.
  - [`TallerPedidoResumenDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerPedidoResumenDto.java) para la vista de cola priorizada sin exponer costos ni ganancias.
  - [`TallerItemDetalleDto.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerItemDetalleDto.java) y [`TallerPedidoDetalleResponse.java`](../../../src/main/java/com/analista/mzsublimaciones/Dto/TallerPedidoDetalleResponse.java) con `@JsonInclude(JsonInclude.Include.NON_NULL)` para omitir en JSON `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` cuando el operador es `EMPLEADO` (`RNF01`).

### Repositorio, Servicio y Controlador REST
- [**`PedidoRepository.java`**](../../../src/main/java/com/analista/mzsublimaciones/Repository/PedidoRepository.java): consulta `findColaTaller(estadoV3, requiereReposicion, canal)` con `left join fetch p.cliente` ordenada por `p.requiereReposicion desc, p.fechaCreacion asc, p.id asc`.
- [**`TallerPedidoService.java`**](../../../src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java):
  - **Cola y Detalle (`RF09`, `RF11`, `RNF01`):** lista la cola filtrable por `estado`, `requiereReposicion` (`"A Producir"`) y `canal`, calcula `habilitadoParaEntrega = (saldoPendiente == 0.00 && pagado)`, mapea `DetallePedidoArchivo` con URL privada de descarga y oculta costos/ganancias si el operador no tiene rol `ADMIN`.
  - **Máquina de Estados (`RF09`, `RF10`, `CU05`):** bajo bloqueo pesimista `findByIdForUpdate`, permite únicamente `CONFIRMADO` $\rightarrow$ `EN_PRODUCCION` (registra `fechaInicioProduccion` si está nula y `estado = "produccion"`), `EN_PRODUCCION` $\rightarrow$ `TERMINADO` (`estado = "terminado"`), y `TERMINADO` $\rightarrow$ `ENTREGADO` (`estado = "entregado"`, bloqueado con `409 Conflict` mientras exista `saldoPendiente > 0.00` o `!pagado`); rechaza saltos, retrocesos o estados inválidos con `409 Conflict` y payloads sin `nuevoEstado` con `400 Bad Request`.
  - **Cancelación con Reintegro (`RF11`):** bajo `findByIdForUpdate`, rechaza cancelar pedidos `TERMINADO`, `ENTREGADO`, `PAGADO_DISPONIBLE` o `CANCELADO` (`409 Conflict`); si `stockDescontado == true`, bloquea cada `InsumoBase` (`findByIdForUpdate`), incrementa `stockActual`, registra `MovimientoStock(CANCELACION)` con `usuario`, `pedidoId` y `motivo`, resetea `stockDescontado = false` y `requiereReposicion = false`, revoca `descargaHabilitada = false` en todos los ítems y pasa el pedido a `CANCELADO` (`estado = "cancelado"`).
  - **Refactor DRY:** helpers privados `cargarPedidoYOperador`, `transicionarEstado` y `resolverEstadoFinanciero` para centralizar validación de contexto, bloqueo y cálculo financiero.
- [**`TallerPedidoController.java`**](../../../src/main/java/com/analista/mzsublimaciones/Controller/TallerPedidoController.java) (`/api/pedidos/taller/**`): expone `GET /api/pedidos/taller`, `GET /api/pedidos/taller/{pedidoId}`, `POST /api/pedidos/taller/{pedidoId}/estado` y `POST /api/pedidos/taller/{pedidoId}/cancelar`, protegido por `SecurityConfig` exclusivamente para `ADMIN` y `EMPLEADO`.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de regresión tras el último refactor (`./mvnw.cmd test`):

```text
Tests run: 390, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 26.925 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`TallerPedidoServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/TallerPedidoServiceTest.java) *(nuevo M07)* | `20` | ✅ 0 fallos | Cola priorizada `"A Producir"`, filtros, detalle `ADMIN` vs `EMPLEADO` (`RNF01`), transiciones válidas, rechazos `400`/`404`/`409` (candado `saldoPendiente > 0`), cancelación con y sin devolución de stock `MovimientoStock(CANCELACION)` |
| [`TallerPedidoControllerTest`](../../../src/test/java/com/analista/mzsublimaciones/TallerPedidoControllerTest.java) *(nuevo M07)* | `5` | ✅ 0 fallos | `@JsonInclude(NON_NULL)` ocultando costos/ganancias en JSON para `EMPLEADO`, exposición para `ADMIN`, `GET` con filtros, `POST /estado` (`200`/`409`) y `POST /cancelar` (`200`) |
| [`SecurityAccessTest`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) *(ampliado M07)* | `77` | ✅ 0 fallos | RBAC completo de `/api/pedidos/taller`, `/{pedidoId}`, `/{pedidoId}/estado` y `/{pedidoId}/cancelar` (`401` anónimo, `403` `CLIENTE`, acceso `EMPLEADO`/`ADMIN`) |
| [`PedidoServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/PedidoServiceTest.java) *(legado intacto)* | `18` | ✅ 0 fallos | Compatibilidad total sin modificaciones sobre la lógica heredada |
| Resto de suites (`M01`–`M06` y legado) | `270` | ✅ 0 fallos | Regresión completa en verde (`0` fallos, `0` errores, `0` omitidos) |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` (`GET /api/pedidos/taller` filtrable) | ✅ | `PedidoRepository.findColaTaller` + `TallerPedidoServiceTest` + `TallerPedidoControllerTest`. |
| `CA-02`, `RN-04` (`RNF01` Ocultamiento de Costos) | ✅ | `TallerPedidoServiceTest` + `TallerPedidoControllerTest` (`null` y omitidos en JSON para `EMPLEADO`). |
| `CA-03`, `RN-01` (Máquina de Estados Secuencial) | ✅ | `TallerPedidoService.transicionarEstado` + `TallerPedidoServiceTest` (`CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO`, bloqueo de saltos/retrocesos). |
| `CA-04`, `RN-02` (`RF10` Candado `saldoPendiente > 0`) | ✅ | `TallerPedidoServiceTest` + `TallerPedidoControllerTest` (`409 Conflict` en `TERMINADO -> ENTREGADO` con saldo o `!pagado`). |
| `CA-05`, `RN-03`, `RN-05` (Cancelación + Stock + `MovimientoStock`) | ✅ | `TallerPedidoService.cancelarPedido` + `TallerPedidoServiceTest` (reintegro con `findByIdForUpdate`, `MovimientoStock(CANCELACION)` y `descargaHabilitada = false`). |
| `CA-06` (RBAC `/api/pedidos/taller/**` + Legado) | ✅ | `SecurityAccessTest` (`77/77`) + `PedidoServiceTest` (`18/18`) + suite completa (`390/390`). |
