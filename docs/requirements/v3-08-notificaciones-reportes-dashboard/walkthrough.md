# Walkthrough de Verificación — [M08] Notificaciones Email `@Async`, Reportes Financieros & Dashboard

**Módulo:** `M08` (`v3-08-notificaciones-reportes-dashboard`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-21`  
**Documentos Relacionados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Infraestructura SMTP `@Async`, Configuración Externalizada y Flyway `V5`
- Dependencia `org.springframework.boot:spring-boot-starter-mail` añadida en [`pom.xml`](../../../pom.xml).
- Propiedades SMTP y flag `app.mail.enabled` externalizados mediante `${MAIL_*}` en [`application.properties`](../../../src/main/resources/application.properties), con envío SMTP deshabilitado por defecto (`false`) en [`application-dev.properties`](../../../src/main/resources/application-dev.properties) y [`application-test.properties`](../../../src/test/resources/application-test.properties), y habilitado (`true`) en [`application-prod.properties`](../../../src/main/resources/application-prod.properties).
- [`AsyncConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/AsyncConfig.java): `@EnableAsync` con executor dedicado `notificationTaskExecutor`.
- [`V5__m08_notificaciones_email.sql`](../../../src/main/resources/db/migration/V5__m08_notificaciones_email.sql): tabla `notificaciones_email` e índices condicionales aplicada y validada en `mz_2026` (`version v5`).

### Modelo, Notificaciones Tolerantes a Fallos y Publicadores Post-Commit
- Enums [`TipoNotificacionEmail.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TipoNotificacionEmail.java) (`PAGO_CONFIRMADO`, `PEDIDO_TERMINADO`) y [`EstadoNotificacionEmail.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/EstadoNotificacionEmail.java) (`PENDIENTE`, `ENVIADO`, `ERROR`), entidad [`NotificacionEmail.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/NotificacionEmail.java) y repositorio [`NotificacionEmailRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/NotificacionEmailRepository.java).
- [`NotificacionEmailService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/NotificacionEmailService.java) y [`PedidoNotificacionEventListener.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoNotificacionEventListener.java): escucha eventos post-commit (`AFTER_COMMIT`), ejecuta envíos en `@Async`, captura cualquier excepción SMTP persistiendo `ERROR` sin provocar rollback, guarda `PENDIENTE` cuando `mailEnabled == false`, omite pedidos sin correo válido y expone listado filtrable + reintento manual (`409` si ya fue `ENVIADO`).
- [`NotificacionAdminController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/NotificacionAdminController.java): endpoints exclusivos `ADMIN` en `GET /api/admin/notificaciones-email` y `POST /api/admin/notificaciones-email/{id}/reintentar`.
- Publicación de [`PedidoNotificacionEvent`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PedidoNotificacionEvent.java) integrada mediante [`PedidoAcreditacionSupport.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoAcreditacionSupport.java) en [`MercadoPagoWebhookService`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoWebhookService.java), [`PedidoPresencialService`](../../../src/main/java/com/analista/mzsublimaciones/Service/PedidoPresencialService.java), [`CajaSaldoService`](../../../src/main/java/com/analista/mzsublimaciones/Service/CajaSaldoService.java) y [`TallerPedidoService`](../../../src/main/java/com/analista/mzsublimaciones/Service/TallerPedidoService.java), preservando constructores previos para compatibilidad total.

### Dashboard Ejecutivo `ADMIN`, Reportes `BigDecimal` y Centro Unificado de Alertas
- Nuevos DTOs `BigDecimal`: [`ResumenFinancieroV3Dto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ResumenFinancieroV3Dto.java), [`DesgloseMetricaDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/DesgloseMetricaDto.java), [`DesgloseCanalDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/DesgloseCanalDto.java), [`ResumenOperativoTallerDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ResumenOperativoTallerDto.java), [`AlertaPedidoReposicionDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/AlertaPedidoReposicionDto.java), [`CentroAlertasStockDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/CentroAlertasStockDto.java), [`PedidoRentabilidadDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/PedidoRentabilidadDto.java), [`DashboardAdminResponse`](../../../src/main/java/com/analista/mzsublimaciones/Dto/DashboardAdminResponse.java), [`ReporteGananciasResponse`](../../../src/main/java/com/analista/mzsublimaciones/Dto/ReporteGananciasResponse.java) y [`NotificacionEmailDto`](../../../src/main/java/com/analista/mzsublimaciones/Dto/NotificacionEmailDto.java).
- [`DashboardFinancieroService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/DashboardFinancieroService.java) y [`DashboardFinancieroController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/DashboardFinancieroController.java):
  - Exponen `GET /api/reportes/dashboard`, `GET /api/reportes/ganancias` y `GET /api/reportes/alertas` protegidos por `SecurityConfig` exclusivamente para `ADMIN`.
  - Calculan `totalFacturado`, `totalCostoInsumos` (priorizando snapshots `PedidoItem.costoUnitarioAplicado * cantidad`), `gananciaNetaReal`, `margenPorcentual`, `totalCobrado`, `totalSaldoPendiente`, desgloses por técnica (`SUBLIMACION`/`DTF`/`NONE`), canal (`WEB`/`PRESENCIAL`/`SIN_CANAL`) y método de pago en `BigDecimal` (`scale=2`, `HALF_UP`), excluyendo `CANCELADO`, `PENDIENTE_PAGO` y `PENDIENTE_SENA`, e integrando `InsumoBaseService.obtenerAlertas()` con pedidos activos `"A Producir"`.
  - **Refactor DRY:** consolidación de `resolverClienteNombre` en `PedidoAcreditacionSupport` y cálculo único compartido `construirContextoFinanciero` para `/dashboard` y `/ganancias`.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de regresión tras el último refactor DRY (`./mvnw.cmd test`):

```text
Tests run: 417, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 24.653 s)
```

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| [`NotificacionEmailServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/NotificacionEmailServiceTest.java) *(nuevo M08)* | `11` | ✅ 0 fallos | Envío `PAGO_CONFIRMADO`/`PEDIDO_TERMINADO`, captura de `MailSendException` sin relanzar (`ERROR`), omisión sin email válido, `PENDIENTE` cuando `mailEnabled=false`, reintento manual (`200`/`409`/`404`) y publicación de eventos en Webhook y Taller |
| [`DashboardFinancieroServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/DashboardFinancieroServiceTest.java) *(nuevo M08)* | `7` | ✅ 0 fallos | Ganancia neta real en `BigDecimal`, inmunidad por snapshots `PedidoItem`, exclusión de cancelados/impagos, filtro `desde`/`hasta`, error `400` en fechas inválidas, ceros con dataset vacío y centro de alertas unificado |
| [`DashboardYNotificacionesControllerTest`](../../../src/test/java/com/analista/mzsublimaciones/DashboardYNotificacionesControllerTest.java) *(nuevo M08)* | `5` | ✅ 0 fallos | Contratos JSON y estados HTTP para `/api/reportes/dashboard`, `/ganancias`, `/alertas`, `GET /api/admin/notificaciones-email` y `POST /{id}/reintentar` (`200`/`409`) |
| [`SecurityAccessTest`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) *(ampliado M08)* | `81` | ✅ 0 fallos | RBAC estricto (`401` anónimo, `403` `EMPLEADO` y `CLIENTE`, acceso `ADMIN`) sobre las 5 nuevas rutas `M08` |
| [`ReporteServiceTest`](../../../src/test/java/com/analista/mzsublimaciones/ReporteServiceTest.java) + [`ReporteControllerTest`](../../../src/test/java/com/analista/mzsublimaciones/ReporteControllerTest.java) *(legado intacto)* | `7` | ✅ 0 fallos | Compatibilidad total con `/api/reportes/financiero` sin regresiones (`6` + `1`) |
| Resto de suites (`M01`–`M07` y legado) | `306` | ✅ 0 fallos | Regresión completa en verde (`0` fallos, `0` errores, `0` omitidos) |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01`, `RN-01`, `RN-06` (`@Async` + tolerancia SMTP) | ✅ | `AsyncConfig`, `PedidoNotificacionEventListener`, `NotificacionEmailServiceTest` (captura de `MailSendException` sin rollback y constructores previos conservados). |
| `CA-02` (Bandeja Admin Emails + Reintento) | ✅ | `NotificacionAdminController` + `NotificacionEmailServiceTest` + `DashboardYNotificacionesControllerTest`. |
| `CA-03`, `RN-02`, `RN-03`, `RN-05` (`BigDecimal` + Snapshots + Exclusiones) | ✅ | `DashboardFinancieroService` + `DashboardFinancieroServiceTest` (`gananciaNetaReal`, desgloses y filtros de fecha). |
| `CA-04`, `CA-05` (Dashboard Ejecutivo y Centro de Alertas) | ✅ | `DashboardFinancieroService` + `DashboardYNotificacionesControllerTest` (stock negativo, bajo mínimo y pedidos `"A Producir"`). |
| `CA-06`, `RN-04` (RBAC `ADMIN`, SMTP externalizado, legado intacto) | ✅ | `SecurityAccessTest` (`81/81`), `application*.properties` con `${MAIL_*}` y `ReporteServiceTest`/`ReporteControllerTest` (`7/7`). |
