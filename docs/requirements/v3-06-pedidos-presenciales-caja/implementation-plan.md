# Plan de Implementación Técnica — [M06] Pedidos Presenciales (Mostrador) & Caja de Saldos

**Módulo:** `M06` (`v3-06-pedidos-presenciales-caja`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M06`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M06)

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M06` |
| :--- | :--- | :--- |
| Esquema Flyway (`V1`–`V4`) | `V4__m05_checkout_mercadopago_webhooks.sql` ya añadió todas las columnas v3.1 de `pedidos`, `pedido_items`, `pagos` (`registrado_por_id`, `tipo_pago`, `monto_decimal`, `fecha_hora`) y `detalle_pedido_archivos`. | **No se requiere migración `V5`.** Se reutiliza el esquema `V4` completo sin alterarlo. |
| [`PedidoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PedidoController.java) | Solo tiene alta genérica heredada (`POST /api/pedidos`) sin `PricingEngineService`, sin cálculo de seña $\ge 50\%$ ni filtro por rol. | Incorporar **`PedidoPresencialService`** + **`MostradorPedidoController`** (`POST /api/pedidos/presencial`) manteniendo intacto `PedidoController` heredado. |
| [`PagoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PagoService.java) & [`PagoController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PagoController.java) | Registra pagos con aritmética `double`, rechaza `MERCADO_PAGO` en `normalizarMetodo`, no registra `registrado_por_id`, ni desbloquea `descargaHabilitada` en packs digitales al llegar a `0.00`, ni descuenta stock inicial de pedidos web pendientes. | Incorporar **`CajaSaldoService`** + **`CajaSaldoController`** (`POST /api/pagos/caja/saldo` y `GET /api/pagos/caja/pedido/{id}`) en `BigDecimal`, preservando `PagoService` y `PagoController` legados para no romper sus suites de prueba (`16 + 7` tests). |
| Descuento `"A Producir"` (`M05`) | Lógica de descuento `InsumoBase` + `MovimientoStock` implementada dentro de [`MercadoPagoWebhookService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoWebhookService.java). | Compartir helper interno reutilizable para descuento `"A Producir"` con `usuario` operador opcional, conservando intacto el constructor público de 5 parámetros de `MercadoPagoWebhookService`. |
| [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) | `/api/pedidos/**` y `/api/pagos/**` ya restringen estrictamente a `ADMIN` y `EMPLEADO`. | Sin brecha de rutas: validar con `SecurityAccessTest` las nuevas rutas `/api/pedidos/presencial` y `/api/pagos/caja/**`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Secuencia Mostrador Presencial & Caja con `PESSIMISTIC_WRITE`
```mermaid
sequenceDiagram
    actor OP as EMPLEADO / ADMIN
    participant CTRL as Mostrador / Caja Controller
    participant SRV as PedidoPresencialService / CajaSaldoService
    participant PR as PricingEngineService
    participant DB as MySQL (PESSIMISTIC_WRITE)

    OP->>CTRL: POST /api/pedidos/presencial (cliente + items + montoAbonado >= 50%)
    CTRL->>SRV: registrarPedidoPresencial(request, emailOperador)
    SRV->>PR: cotizarInterno(items) [BigDecimal]
    PR-->>SRV: total, costoTotal, gananciaEstimada
    SRV->>SRV: Validar monto >= 50% y <= total + doble cara
    SRV->>DB: Guardar Pedido (PRESENCIAL), Pago (registradoPorId) y descontar InsumoBase ("A Producir")
    SRV-->>CTRL: PedidoOperativoResponse (si rol=EMPLEADO, costos = null -> ocultos en JSON)
    CTRL-->>OP: 201 Created

    Note over OP,DB: Cobro posterior de SALDO_RESTANTE en Caja
    OP->>CTRL: POST /api/pagos/caja/saldo (pedidoId, monto, EFECTIVO|MERCADO_PAGO)
    CTRL->>SRV: registrarCobroSaldo(request, emailOperador)
    SRV->>DB: PedidoRepository.findByIdForUpdate(pedidoId)
    SRV->>SRV: Validar != CANCELADO, saldo > 0, no sobrepago
    SRV->>DB: Guardar Pago ("Caja", registradoPorId) + actualizar saldoPendiente
    alt saldoPendiente == 0.00
        SRV->>DB: pagado=true, habilitar descargaHabilitada=true en DIGITAL_PACK
    end
    SRV-->>CTRL: CobroSaldoResponse (habilitadoParaEntrega = (saldo == 0.00))
```

### 2.2. Visibilidad por Rol y Reglas de Saldado al $100\%$
```mermaid
flowchart TD
    REQ["Respuesta Operativa Mostrador"] --> ROL{"Rol autenticado?"}
    ROL -->|"ADMIN"| FULL["Incluye total, costoTotal, gananciaEstimada y costoUnitarioAplicado"]
    ROL -->|"EMPLEADO"| MASK["Omite costoTotal, gananciaEstimada y costoUnitarioAplicado via @JsonInclude(NON_NULL)"]

    PAY["Acreditación de Pago en Caja"] --> SAL{"saldoPendiente == 0.00?"}
    SAL -->|"No"| HOLD["pagado=false, descargaHabilitada=false, habilitadoParaEntrega=false"]
    SAL -->|"Si"| UNLOCK["pagado=true, habilitadoParaEntrega=true y desbloquea todos los DIGITAL_PACK"]
```

---

## 3. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear/ampliar en `src/test/java/com/analista/mzsublimaciones/` bajo `// ARRANGE`, `// ACT`, `// ASSERT`:
1. `PedidoPresencialServiceTest.java`:
   - Alta física `ADMIN` con cliente nuevo y seña 50% `EFECTIVO` (verifica `costoTotal`/`gananciaEstimada` visibles, `Pago`, descuento stock y `MovimientoStock.usuario`).
   - Alta física `EMPLEADO` con stock negativo `"A Producir"` (verifica ocultamiento estricto `costoTotal == null`, `gananciaEstimada == null`, `costoUnitarioAplicado == null` y `requiereReposicion == true`).
   - `@ParameterizedTest` modalidad `DIGITAL_PACK` (`SENA_50` $\rightarrow$ `SENADO` bloqueado vs `TOTAL_100` $\rightarrow$ `PAGADO_DISPONIBLE` desbloqueado, sin tocar stock).
   - Pedido mixto descontando stock físico una sola vez.
   - Validaciones parametrizadas `400`/`404` (sin cliente, método inválido, seña `< 50%`, sobrepago `> total`, envío sin dirección, `storageKey` privado inválido, doble cara incompleta).
2. `CajaSaldoServiceTest.java`:
   - Saldar pedido `DIGITAL_PACK` `SENADO` $\rightarrow$ `PAGADO_DISPONIBLE` + `descargaHabilitada = true` + `findByIdForUpdate` + `registradoPorId`.
   - Saldar pedido mixto en estado `TERMINADO` $\rightarrow$ preserva `TERMINADO`, desbloquea ítem digital y **NO** vuelve a descontar `InsumoBase`.
   - Primer cobro presencial sobre pedido pendiente impago $\rightarrow$ transiciona a `CONFIRMADO` y descuenta stock una sola vez.
   - Validaciones parametrizadas (`404` pedido inexistente, `409` cancelado / ya saldado, `400` monto `<= 0` / sobrepago / seña `< 50%` sobre impago).
   - Consulta resumen cronológico de caja (`obtenerResumenCajaPedido`).
3. `MostradorYCajaControllerTest.java`:
   - Verifica vía `MockMvcBuilders.standaloneSetup` que el JSON serializado para `EMPLEADO` **no contiene** `costoTotal`, `gananciaEstimada` ni `costoUnitarioAplicado`, mientras que para `ADMIN` sí los serializa, además de códigos HTTP `201` / `200` / `409`.
4. Ampliación de `SecurityAccessTest.java`:
   - Cobertura RBAC completa de `POST /api/pedidos/presencial`, `POST /api/pagos/caja/saldo` y `GET /api/pagos/caja/pedido/999999` (`401` anónimo, `403` `CLIENTE`, acceso autorizado para `EMPLEADO` y `ADMIN`).

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
Implementar en `src/main/`:
1. DTOs operativos de Mostrador y Caja (`ClienteMostradorRequest`, `PedidoPresencialRequest`, `PedidoOperativoResponse`, `PedidoOperativoItemDto`, `CobrarSaldoCajaRequest`, `CobroSaldoResponse`, `ResumenCajaPedidoResponse`, `PagoCajaItemDto`).
2. `PedidoPresencialService` + `CajaSaldoService` (factorizando cálculo/aplicación de inventario `"A Producir"` de forma limpia y reutilizable sin romper la firma pública de `MercadoPagoWebhookService`).
3. `MostradorPedidoController` + `CajaSaldoController`.

### Fase 4 — TDD REFACTOR, Walkthrough & Roadmap
1. Revisar limpieza DRY entre checkout web (`M05`) y mostrador/caja (`M06`), y ejecutar `./mvnw.cmd test` verificando **100% en verde**.
2. Crear `docs/requirements/v3-06-pedidos-presenciales-caja/walkthrough.md` y actualizar `docs/ROADMAP-MODULOS-MVP-V3.md` marcando `M06` como `✅ Completado`.

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **Filtración accidental de costos/ganancias al rol `EMPLEADO`** | Violación de `RNF01` al compartir DTO con vista administrativa. | Nullificar `costoTotal`, `gananciaEstimada` y `costoUnitarioAplicado` cuando `usuario.getRol() != Rol.ADMIN`, combinando `@JsonInclude(NON_NULL)` y aserciones negativas explícitas sobre JSON en `MostradorYCajaControllerTest`. |
| **Doble descuento de stock entre Mostrador, Webhook y Caja** | Consistencias negativas erróneas en `InsumoBase`. | Mantener el candado transaccional `Pedido.isStockDescontado()` + `PESSIMISTIC_WRITE` (`findByIdForUpdate`) tanto al confirmar en Mostrador como al cobrar por primera vez en Caja o Webhook. |
| **Regresión en tests legados de `PagoServiceTest` y `PagoControllerTest`** | Ruptura de la suite previa de 327 tests. | Añadir `CajaSaldoController` bajo `/api/pagos/caja/**` y `MostradorPedidoController` bajo `/api/pedidos/presencial`, manteniendo intactos los métodos existentes de `PagoService`, `PagoController` y `MercadoPagoWebhookService`. |
| **Ocultamiento de pedidos mostrador `SENADO`/`CONFIRMADO` en `/perfil`** | Clientes con cuenta que luego consultan `/perfil` no verían su pedido. | Guardar `estado` minúscula (`"confirmado"`, `"senado"`, `"pagado_disponible"`) distinto de `"pendiente_pago"` para que `ClientePerfilController` y `/api/cliente/descargas` los muestren correctamente. |
