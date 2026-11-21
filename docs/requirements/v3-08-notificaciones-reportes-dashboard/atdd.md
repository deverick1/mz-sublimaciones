# Especificación ATDD y Contratos de Prueba — [M08] Notificaciones Email `@Async`, Reportes Financieros & Dashboard

**Módulo:** `M08` (`v3-08-notificaciones-reportes-dashboard`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M08] Notificaciones Email @Async, Reportes Financieros BigDecimal y Dashboard ADMIN
  Como Administrador y Sistema de MZ Sublimaciones
  Quiero enviar notificaciones de pago y pedido terminado sin bloquear transacciones, calcular ganancia neta real desde snapshots inmutables y centralizar alertas de stock
  Para operar con trazabilidad completa en correo, contabilidad exacta en BigDecimal y cero exposición financiera hacia EMPLEADO o CLIENTE

  # ============================================================================
  # BLOQUE A: NOTIFICACIONES EMAIL @ASYNC Y TOLERANCIA A FALLOS SMTP (RF12)
  # ============================================================================

  @happy-path @email @async
  Escenario: Envía notificación PAGO_CONFIRMADO o PEDIDO_TERMINADO y la marca como ENVIADO cuando SMTP responde OK
    Dado un Pedido id=700 código "MZ-WEB-700" con emailContacto "cliente@mz.com" y mailEnabled=true
    Cuando el servicio procesa enviarNotificacionAsync(700, PAGO_CONFIRMADO) o enviarNotificacionAsync(700, PEDIDO_TERMINADO)
    Entonces invoca JavaMailSender.send con destinatario "cliente@mz.com"
    Y persiste NotificacionEmail con tipo correspondiente, estado ENVIADO, intentos=1, ultimoError=null y fechaEnvio no nula

  @tolerancia-fallos @email @smtp-error
  Escenario: Captura MailSendException sin relanzar excepción y guarda NotificacionEmail en estado ERROR
    Dado un Pedido id=701 con email del Cliente "fallback@mz.com" (sin emailContacto) y mailEnabled=true
    Y JavaMailSender.send lanza MailSendException("SMTP timeout")
    Cuando se ejecuta enviarNotificacionAsync(701, PAGO_CONFIRMADO)
    Entonces NO se propaga ninguna excepción al llamador
    Y persiste NotificacionEmail con destinatario "fallback@mz.com", estado ERROR, intentos=1, ultimoError conteniendo "SMTP timeout" y fechaEnvio=null

  @edge-case @email @sin-destinatario
  Escenario: Omite envío limpiamente cuando el pedido no tiene emailContacto ni cliente con email
    Dado un Pedido id=702 de mostrador rápido con emailContacto null y Cliente.email en blanco
    Cuando se ejecuta enviarNotificacionAsync(702, PEDIDO_TERMINADO)
    Entonces NO invoca JavaMailSender ni guarda registros inválidos en NotificacionEmailRepository

  @perfil @email @deshabilitado
  Escenario: Persiste NotificacionEmail en estado PENDIENTE cuando mailEnabled es false
    Dado un Pedido id=703 con email "cliente@mz.com" y perfil dev/test con mailEnabled=false
    Cuando se ejecuta enviarNotificacionAsync(703, PAGO_CONFIRMADO)
    Entonces persiste NotificacionEmail con estado PENDIENTE, intentos=0 y motivo de perfil deshabilitado
    Y no invoca JavaMailSender.send

  @admin @email @reintento
  Escenario: Reintentar notificación en ERROR la envía con éxito y rechaza reintentar notificación ya ENVIADA
    Dado una NotificacionEmail id=50 en estado ERROR (intentos=1) y una NotificacionEmail id=51 en estado ENVIADO
    Cuando ADMIN invoca reintentarNotificacion(50) con SMTP operativo
    Entonces intentos incrementa a 2, estado pasa a ENVIADO y fechaEnvio queda registrada
    Cuando ADMIN invoca reintentarNotificacion(51)
    Entonces el servicio lanza ResponseStatusException 409 CONFLICT con mensaje "La notificación ya fue enviada"

  # ============================================================================
  # BLOQUE B: REPORTES FINANCIEROS BIGDECIMAL Y DASHBOARD ADMIN (RF12, RNF04)
  # ============================================================================

  @happy-path @reportes @ganancia-neta
  Escenario: Calcula gananciaNetaReal desde snapshots de PedidoItem inmune a cambios de tarifas actuales
    Dado un Pedido WEB activo id=800 (EN_PRODUCCION, total=30000.00, costoTotal=18000.00, 2 ítems Sublimación con costoUnitarioAplicado=9000.00 c/u)
    Y un Pedido PRESENCIAL activo id=801 (ENTREGADO, total=49000.00, costoTotal=35000.00, 1 ítem DTF con costoUnitarioAplicado=35000.00)
    Y pagos asociados en Efectivo (30000.00) y Mercado Pago (49000.00)
    Cuando ADMIN consulta GET "/api/reportes/ganancias" y "/api/reportes/dashboard"
    Entonces totalFacturado=79000.00, totalCostoInsumos=53000.00, gananciaNetaReal=26000.00 y margenPorcentual=32.91
    Y el desglosePorTecnica separa SUBLIMACION (facturado=30000.00, costo=18000.00, gananciaNeta=12000.00) y DTF (facturado=49000.00, costo=35000.00, gananciaNeta=14000.00)
    Y el desglosePorCanal separa WEB y PRESENCIAL

  @regla-negocio @reportes @exclusiones
  Escenario: Excluye pedidos CANCELADO, PENDIENTE_PAGO y PENDIENTE_SENA del cálculo financiero
    Dado pedidos en CANCELADO (20000.00), PENDIENTE_PAGO (15000.00) y PENDIENTE_SENA (10000.00) junto a un pedido CONFIRMADO (11000.00, costo=8542.00)
    Cuando ADMIN genera el reporte de ganancias sin filtro de fechas
    Entonces totalFacturado=11000.00, totalCostoInsumos=8542.00 y gananciaNetaReal=2458.00

  @edge-case @reportes @fechas
  Escenario: Filtra pedidos y pagos por rango desde/hasta y rechaza desde posterior a hasta con 400 BAD_REQUEST
    Dado pedidos y pagos registrados en fechas "2026-11-10" y "2026-11-20"
    Cuando ADMIN consulta rango desde="2026-11-15" hasta="2026-11-21"
    Entonces incluye únicamente los movimientos dentro del rango inclusivo
    Cuando consulta desde="2026-11-22" hasta="2026-11-20"
    Entonces lanza ResponseStatusException 400 BAD_REQUEST con mensaje "La fecha 'desde' no puede ser posterior a 'hasta'"

  @edge-case @reportes @vacio
  Escenario: Retorna ceros exactos 0.00 y colecciones vacías cuando no existen movimientos
    Dado ausencia total de pedidos y pagos
    Cuando ADMIN consulta dashboard y reporte de ganancias
    Entonces totalFacturado=0.00, totalCostoInsumos=0.00, gananciaNetaReal=0.00, margenPorcentual=0.00, totalCobrado=0.00 y totalSaldoPendiente=0.00

  # ============================================================================
  # BLOQUE C: CENTRO UNIFICADO DE ALERTAS Y SEGURIDAD RBAC (RF11, RNF01)
  # ============================================================================

  @happy-path @alertas @rf11
  Escenario: Consolida insumos negativos, insumos bajo mínimo y pedidos activos con requiereReposicion=true
    Dado insumos con stock -3 y 2 (minimo=5), un pedido EN_PRODUCCION con requiereReposicion=true y un pedido CANCELADO con requiereReposicion=true
    Cuando ADMIN consulta GET "/api/reportes/alertas"
    Entonces insumosStockNegativo contiene el insumo con -3, insumosBajoMinimo el de 2 y pedidosAProducir incluye solo el pedido EN_PRODUCCION

  @seguridad @rbac @rnf01
  Escenario: Endpoints de M08 permiten únicamente ADMIN y devuelven 401/403 para otros roles
    Cuando un usuario no autenticado invoca /api/reportes/dashboard, /api/reportes/ganancias, /api/reportes/alertas o /api/admin/notificaciones-email
    Entonces recibe 401 Unauthorized
    Cuando un EMPLEADO o CLIENTE autenticado invoca cualquiera de esas rutas
    Entonces recibe 403 Forbidden
    Cuando ADMIN las invoca
    Entonces el filtro de seguridad permite el paso al controlador correspondiente
```

---

## 2. Matriz de Trazabilidad ATDD $\rightarrow$ TDD (AAA)

| Suite de Prueba | Escenario ATDD Cubierto | Casos / Nombres Semánticos Planificados |
| :--- | :--- | :--- |
| **`NotificacionEmailServiceTest`** *(nuevo M08)* | Bloque A (`CA-01`, `CA-02`) | `shouldSendAndPersistSentNotification_whenMailEnabledAndPedidoHasEmail` (`@ParameterizedTest` `PAGO_CONFIRMADO`/`PEDIDO_TERMINADO`), `shouldPersistErrorWithoutThrowing_whenSmtpFails`, `shouldSkipNotification_whenPedidoHasNoValidEmail`, `shouldPersistPendingWithoutSending_whenMailDisabled`, `shouldRetryErrorNotification_whenStatusIsErrorOrPending`, `shouldRejectRetryWithConflict_whenNotificationAlreadySent`, `shouldThrowNotFound_whenRetryingNonExistentNotification` |
| **`DashboardFinancieroServiceTest`** *(nuevo M08)* | Bloque B y C (`CA-03`, `CA-04`, `CA-05`) | `shouldCalculateRealNetProfitAndBreakdownsInBigDecimal_whenActiveOrdersExist`, `shouldExcludeCancelledAndUnpaidOrders_whenComputingFinancialSummary`, `shouldFilterOrdersAndPaymentsByDateRange_whenDesdeAndHastaProvided`, `shouldRejectInvalidDateRangeWithBadRequest_whenDesdeIsAfterHasta`, `shouldReturnZeroMetrics_whenNoOrdersOrPaymentsExist`, `shouldBuildUnifiedAlertsCenter_whenStockAlertsAndOrdersToProduceExist` |
| **`DashboardYNotificacionesControllerTest`** *(nuevo M08)* | Bloque A, B y C (`CA-02`–`CA-05`) | `shouldReturnDashboardWithFinancialKpisAndAlerts_whenGetDashboardCalled`, `shouldReturnProfitReport_whenGetGananciasWithDateParams`, `shouldReturnBadRequestJson_whenInvalidDateRange`, `shouldListAndRetryNotifications_whenAdminOperatesInbox` |
| **`SecurityAccessTest`** *(ampliado M08)* | Bloque C (`CA-06`, `RNF01`) | RBAC (`401`, `403` `EMPLEADO` y `CLIENTE`, acceso `ADMIN`) sobre `GET /api/reportes/dashboard`, `GET /api/reportes/ganancias`, `GET /api/reportes/alertas`, `GET /api/admin/notificaciones-email` y `POST /api/admin/notificaciones-email/999999/reintentar` |
| **`ReporteServiceTest` + `ReporteControllerTest`** *(intactos)* | Compatibilidad legada (`FIN-02`) | Verificación de `7/7` tests existentes sin cambios ni regresiones |

---

## 3. Contratos de Interfaz (DTOs, Entidades, Servicios y Endpoints)

### 3.1. Enums y Entidad Nuevos (`com.analista.mzsublimaciones.Model`)
* `TipoNotificacionEmail`: `PAGO_CONFIRMADO`, `PEDIDO_TERMINADO`
* `EstadoNotificacionEmail`: `PENDIENTE`, `ENVIADO`, `ERROR`
* `NotificacionEmail` (`@Table(name = "notificaciones_email")`):
  - `Long id`
  - `Pedido pedido` (`@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "pedido_id", nullable = false)`)
  - `String destinatario` (`nullable = false, length = 255`)
  - `TipoNotificacionEmail tipo` (`@Enumerated(EnumType.STRING), length = 30`)
  - `EstadoNotificacionEmail estado` (`@Enumerated(EnumType.STRING), length = 20`)
  - `int intentos` (`default 0`)
  - `String ultimoError` (`columnDefinition = "TEXT"`)
  - `LocalDateTime fechaCreacion` (`nullable = false`)
  - `LocalDateTime fechaEnvio` (`nullable = true`)

### 3.2. Evento de Dominio (`com.analista.mzsublimaciones.Dto` o `Service`)
```java
public record PedidoNotificacionEvent(Integer pedidoId, TipoNotificacionEmail tipo) {}
```

### 3.3. DTOs Nuevos (`com.analista.mzsublimaciones.Dto`)
```java
public record NotificacionEmailDto(
        Long id,
        Integer pedidoId,
        String codigoPedido,
        String destinatario,
        TipoNotificacionEmail tipo,
        EstadoNotificacionEmail estado,
        int intentos,
        String ultimoError,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaEnvio
) {}

public record ResumenFinancieroV3Dto(
        BigDecimal totalFacturado,
        BigDecimal totalCostoInsumos,
        BigDecimal gananciaNetaReal,
        BigDecimal margenPorcentual,
        BigDecimal totalCobrado,
        BigDecimal totalSaldoPendiente,
        int cantidadPedidosActivos
) {}

public record DesgloseMetricaDto(
        String clave,
        int cantidadUnidades,
        BigDecimal facturado,
        BigDecimal costo,
        BigDecimal gananciaNeta
) {}

public record DesgloseCanalDto(
        String canal,
        int cantidadPedidos,
        BigDecimal facturado,
        BigDecimal costo,
        BigDecimal gananciaNeta
) {}

public record ResumenOperativoTallerDto(
        Map<String, Long> pedidosPorEstado,
        long pedidosRequierenReposicion,
        long notificacionesError,
        long notificacionesPendientes
) {}

public record AlertaPedidoReposicionDto(
        Integer pedidoId,
        String codigo,
        EstadoPedidoV3 estadoV3,
        String clienteNombre,
        LocalDateTime fechaCreacion
) {}

public record CentroAlertasStockDto(
        List<InsumoBaseResponse> insumosStockNegativo,
        List<InsumoBaseResponse> insumosBajoMinimo,
        List<AlertaPedidoReposicionDto> pedidosAProducir
) {}

public record PedidoRentabilidadDto(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String clienteNombre,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaNeta,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        LocalDateTime fechaCreacion
) {}

public record DashboardAdminResponse(
        LocalDate desde,
        LocalDate hasta,
        ResumenFinancieroV3Dto resumenFinanciero,
        List<DesgloseMetricaDto> desglosePorTecnica,
        List<DesgloseCanalDto> desglosePorCanal,
        Map<String, BigDecimal> cobrosPorMetodo,
        ResumenOperativoTallerDto operativo,
        CentroAlertasStockDto alertasStock
) {}

public record ReporteGananciasResponse(
        LocalDate desde,
        LocalDate hasta,
        ResumenFinancieroV3Dto resumen,
        List<DesgloseMetricaDto> desglosePorTecnica,
        List<DesgloseCanalDto> desglosePorCanal,
        List<PedidoRentabilidadDto> pedidos
) {}
```

### 3.4. Endpoints y Excepciones (`ResponseStatusException`)

| Método y Ruta | Rol Requerido | Servicio / Método Invocado | Códigos de Respuesta |
| :--- | :---: | :--- | :--- |
| `GET /api/admin/notificaciones-email` | `ADMIN` | `NotificacionEmailService.listarNotificaciones(estado, pedidoId)` | `200`, `401`, `403` |
| `POST /api/admin/notificaciones-email/{id}/reintentar` | `ADMIN` | `NotificacionEmailService.reintentarNotificacion(id)` | `200`, `401`, `403`, `404`, `409` |
| `GET /api/reportes/dashboard` | `ADMIN` | `DashboardFinancieroService.obtenerDashboard(desde, hasta)` | `200`, `400`, `401`, `403` |
| `GET /api/reportes/ganancias` | `ADMIN` | `DashboardFinancieroService.obtenerReporteGanancias(desde, hasta)` | `200`, `400`, `401`, `403` |
| `GET /api/reportes/alertas` | `ADMIN` | `DashboardFinancieroService.obtenerCentroAlertas()` | `200`, `401`, `403` |

| Condición de Error | `HttpStatus` | Mensaje Exacto |
| :--- | :---: | :--- |
| Notificación inexistente en reintento | `404 NOT_FOUND` | `"Notificación no encontrada"` |
| Reintento sobre notificación ya `ENVIADO` | `409 CONFLICT` | `"La notificación ya fue enviada"` |
| Rango `desde > hasta` en dashboard o ganancias | `400 BAD_REQUEST` | `"La fecha 'desde' no puede ser posterior a 'hasta'"` |
