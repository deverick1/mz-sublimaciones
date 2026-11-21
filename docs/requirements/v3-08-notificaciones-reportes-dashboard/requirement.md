# Requerimiento de Negocio — [M08] Notificaciones Email `@Async`, Reportes Financieros & Dashboard

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M08` |
| **Module Slug** | `v3-08-notificaciones-reportes-dashboard` |
| **Referencias Spec / ADR** | `RF12`, `RF11` (centro unificado de alertas de stock), `RNF01`, `RNF04`, `ADR-001` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | Exclusivo **`ADMIN`** (`/api/reportes/dashboard`, `/api/reportes/ganancias`, `/api/reportes/alertas`, `/api/admin/notificaciones-email/**`) · `EMPLEADO` y `CLIENTE` bloqueados (`403`) · Anónimo bloqueado (`401`) |
| **Dependencias** | `M05` (`✅ Completado`) · `M06` (`✅ Completado`) · `M07` (`✅ Completado`) |
| **Dependencia Maven Nueva** | `org.springframework.boot:spring-boot-starter-mail` (Fase 3) |
| **Migración DB** | Flyway `V5__m08_notificaciones_email.sql` (tabla `notificaciones_email`) |

---

## 2. Historias de Usuario

1. **HU-01 — Como Sistema / Cliente de MZ Sublimaciones (`RF12`),**  
   **necesito** que al acreditarse un pago (`PAGO_CONFIRMADO`) o al finalizarse la producción en taller (`PEDIDO_TERMINADO`) se envíe un email automático en segundo plano (`@Async`) registrando su trazabilidad en `notificaciones_email`,  
   **para** mantener informado al cliente sin bloquear tiempos de respuesta ni provocar rollbacks transaccionales ante fallas SMTP.

2. **HU-02 — Como Administrador (`ADMIN`) (`RF12`, `RNF01`, `RNF04`),**  
   **necesito** consultar un Dashboard Ejecutivo y Reporte de Ganancia Neta Real calculados exclusivamente en `BigDecimal` a partir de los snapshots inmutables de `Pedido` y `PedidoItem` (`totalFacturado - totalCostoInsumos`), filtrables por rango de fechas y con desglose por técnica, canal y método de pago,  
   **para** conocer la rentabilidad exacta del negocio sin que futuros cambios en tarifas alteren la contabilidad histórica ni se exponga esta información al `EMPLEADO`.

3. **HU-03 — Como Administrador (`ADMIN`) (`RF11`, `RF12`),**  
   **necesito** centralizar en un único panel las alertas de insumos en stock negativo (`"A Producir"`), insumos en/por debajo de `stockMinimo`, pedidos activos con `requiereReposicion = true`, y los emails fallidos o pendientes con capacidad de reintento manual,  
   **para** resolver quiebres de inventario y fallos de comunicación operativa desde el panel interno.

---

## 3. Criterios de Aceptación

### `CA-01` — Desacoplamiento `@Async`, Registro `NotificacionEmail` y Tolerancia a Fallos SMTP (`RF12`)
1. Se habilita `@EnableAsync` con un executor dedicado `notificationTaskExecutor` en `AsyncConfig`.
2. Se dispara `PedidoNotificacionEvent(pedidoId, tipo)` publicado mediante `ApplicationEventPublisher`:
   - `PAGO_CONFIRMADO`: al acreditar pagos en `MercadoPagoWebhookService`, `PedidoPresencialService` y `CajaSaldoService`.
   - `PEDIDO_TERMINADO`: al transicionar a `EstadoPedidoV3.TERMINADO` en `TallerPedidoService`.
3. `PedidoNotificacionEventListener` (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`) invoca `NotificacionEmailService.enviarNotificacionAsync(pedidoId, tipo)` solo después del commit exitoso de la transacción de negocio.
4. Destinatario: prioriza `pedido.getEmailContacto()` no vacío y realiza fallback a `pedido.getCliente().getEmail()`. Si no existe un email válido, el proceso omite el envío limpiamente sin lanzar excepción ni crear registros inválidos.
5. Comportamiento según perfil (`app.mail.enabled`):
   - Si `mailEnabled == false` o `JavaMailSender == null`: persiste `NotificacionEmail` en estado `PENDIENTE` (`intentos = 0`, `ultimoError = "Envío SMTP deshabilitado en el perfil activo"`) sin abrir conexión SMTP.
   - Si `mailEnabled == true`: persiste el registro, incrementa `intentos` y envía el mensaje mediante `JavaMailSender`:
     - Si el envío es exitoso: guarda `estado = ENVIADO`, `fechaEnvio = LocalDateTime.now()`, `ultimoError = null`.
     - Si ocurre `MailException` o `RuntimeException`: captura la excepción, persiste `estado = ERROR`, guarda `ultimoError` truncado a 1000 caracteres y `fechaEnvio = null`, **sin relanzar nunca** la excepción (garantizando cero rollback en Webhook MP, Mostrador, Caja o Taller).

---

### `CA-02` — Bandeja de Notificaciones Email y Reintento Manual (`GET/POST /api/admin/notificaciones-email/**`)
1. Acceso exclusivo para **`ADMIN`** (`401` anónimo, `403` `EMPLEADO` y `CLIENTE`).
2. `GET /api/admin/notificaciones-email` admite filtros opcionales `?estado=` (`PENDIENTE` | `ENVIADO` | `ERROR`) y `?pedidoId=`, devolviendo `List<NotificacionEmailDto>` ordenada por `fechaCreacion DESC`.
3. `POST /api/admin/notificaciones-email/{id}/reintentar`:
   - Devuelve `404 Not Found` si no existe la notificación.
   - Rechaza con `409 Conflict` (`"La notificación ya fue enviada"`) si su estado ya es `ENVIADO`.
   - Ejecuta un nuevo intento síncrono incrementando `intentos`, actualiza estado (`ENVIADO` / `ERROR` / `PENDIENTE`) y retorna `NotificacionEmailDto`.

---

### `CA-03` — Reportes Financieros `BigDecimal` y Ganancia Neta Real desde Snapshots (`GET /api/reportes/ganancias`)
1. Endpoint restringido a **`ADMIN`** (`SecurityConfig`: `/api/reportes/**`).
2. Parámetros opcionales `desde` y `hasta` (`ISO DATE` `YYYY-MM-DD`). Si `desde != null && hasta != null && desde.isAfter(hasta)`, lanza `400 Bad Request` (`"La fecha 'desde' no puede ser posterior a 'hasta'"`).
3. **Regla Contable Estricta (`RNF04`):** toda métrica se calcula exclusivamente en `BigDecimal` con `scale = 2` y `RoundingMode.HALF_UP`:
   - Pedidos activos: excluye `CANCELADO`, `PENDIENTE_PAGO`, `PENDIENTE_SENA` y estados legacy equivalentes `"cancelado"` / `"pendiente_pago"`.
   - `totalFacturado`: suma de `PedidoAcreditacionSupport.resolverTotal(pedido)` sobre pedidos activos en el rango.
   - `totalCostoInsumos`: suma desde snapshots inmutables `item.costoUnitarioAplicado * item.cantidad` de cada `PedidoItem` (fallback a `pedido.costoTotal` si no existen ítems con snapshot, o `0.00`), garantizando inmunidad frente a cambios posteriores en tarifas o costos de insumos.
   - `gananciaNetaReal`: `totalFacturado - totalCostoInsumos`.
   - `margenPorcentual`: `(gananciaNetaReal * 100) / totalFacturado` (o `0.00` si `totalFacturado == 0`).
   - `totalCobrado`: suma en `BigDecimal` (`montoDecimal` o fallback `BigDecimal.valueOf(monto)`) de los `Pago` en el rango.
   - `totalSaldoPendiente`: suma de `PedidoAcreditacionSupport.resolverSaldoPendiente(pedido)` sobre pedidos activos en el rango.
4. Incluye desglose por técnica (`SUBLIMACION`, `DTF`, `NONE`), desglose por canal (`WEB`, `PRESENCIAL`, `"SIN_CANAL"`), cobros por método (`"OTRO"` para nulos o en blanco) y detalle de rentabilidad por pedido (`pedidos`).
5. Si no hay pedidos ni pagos en el rango, devuelve totales en `0.00`, desgloses vacíos y cero excepciones.

---

### `CA-04` — Dashboard Ejecutivo Unificado `ADMIN` (`GET /api/reportes/dashboard`)
1. Admite los mismos parámetros `desde`/`hasta` (con validación `400` si `desde > hasta`).
2. Consolida en `DashboardAdminResponse`:
   - `resumenFinanciero`: KPIs en `BigDecimal` (`totalFacturado`, `totalCostoInsumos`, `gananciaNetaReal`, `margenPorcentual`, `totalCobrado`, `totalSaldoPendiente`, `cantidadPedidosActivos`).
   - `desglosePorTecnica`, `desglosePorCanal` y `cobrosPorMetodo`.
   - `operativo` (`ResumenOperativoTallerDto`): conteo de `pedidosPorEstado`, `pedidosRequierenReposicion`, `notificacionesError` y `notificacionesPendientes`.
   - `alertasStock` (`CentroAlertasStockDto`).

---

### `CA-05` — Centro Unificado de Alertas de Inventario (`GET /api/reportes/alertas`)
1. Acceso exclusivo **`ADMIN`**.
2. Consolida en `CentroAlertasStockDto`:
   - `insumosStockNegativo`: insumos activos con `stockActual < 0` reutilizando `InsumoBaseService.obtenerAlertas()`.
   - `insumosBajoMinimo`: insumos activos con `0 <= stockActual <= stockMinimo` reutilizando `InsumoBaseService.obtenerAlertas()`.
   - `pedidosAProducir`: lista de pedidos activos (excluyendo `CANCELADO`, `PENDIENTE_PAGO`, `PENDIENTE_SENA`) con `requiereReposicion == true`, proyectada en `AlertaPedidoReposicionDto` (`pedidoId`, `codigo`, `estadoV3`, `clienteNombre`, `fechaCreacion`).

---

### `CA-06` — Matriz RBAC, Secreto SMTP Externalizado y Compatibilidad Legada
1. `/api/reportes/**` y `/api/admin/**` bloquean con `401` al anónimo y `403` a `EMPLEADO` y `CLIENTE`.
2. Cero credenciales SMTP hardcodeadas en `application*.properties`: `spring.mail.*` y `app.mail.*` usan variables de entorno `${MAIL_*}`. En perfiles `dev` y `test`, `app.mail.enabled` queda deshabilitado por defecto (`false`).
3. Permanecen 100% intactos `ReporteController` (`GET /api/reportes/financiero`), `ReporteService`, `ReporteServiceTest` (`6` tests), `ReporteControllerTest` (`1` test) y todas las suites `M01`–`M07`.

---

## 4. Reglas de Negocio y Restricciones

* **RN-01 (Cero Rollback por SMTP):** Ningún fallo de red, timeout o autenticación SMTP puede revertir pagos acreditados o cambios de estado del taller.
* **RN-02 (Aritmética `BigDecimal` Estricta):** Todo cálculo financiero en `M08` utiliza `BigDecimal` con escala `2` y `RoundingMode.HALF_UP`. Prohibido usar `double`/`float` para acumulados de `M08`.
* **RN-03 (Inmunidad Histórica por Snapshots):** Los costos y ganancias históricas se computan desde `PedidoItem.costoUnitarioAplicado` / `Pedido.costoTotal` al momento de la compra, nunca consultando tarifas o insumos actuales.
* **RN-04 (Exclusividad `ADMIN` - `RNF01`):** Ni `EMPLEADO` ni `CLIENTE` pueden acceder a costos totales, ganancias netas, márgenes, reportes ni bandeja admin de notificaciones.
* **RN-05 (Exclusión de Abandonos y Cancelados):** Los pedidos `CANCELADO`, `PENDIENTE_PAGO` y `PENDIENTE_SENA` no inflan `totalFacturado`, `totalCostoInsumos` ni `totalSaldoPendiente`.
* **RN-06 (Idempotencia / Conservación de Constructores Previos):** La publicación de `PedidoNotificacionEvent` en servicios `M05`–`M07` debe tolerar tests unitarios previos que instancian constructores sin `ApplicationEventPublisher`.
