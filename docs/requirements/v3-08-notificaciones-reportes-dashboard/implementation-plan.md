# Plan de Implementación Técnica — [M08] Notificaciones Email `@Async`, Reportes Financieros & Dashboard

**Módulo:** `M08` (`v3-08-notificaciones-reportes-dashboard`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M08`.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M08)

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M08` |
| :--- | :--- | :--- |
| [`pom.xml`](../../../pom.xml) & [`application*.properties`](../../../src/main/resources/application.properties) | Sin `spring-boot-starter-mail` ni propiedades SMTP/executor `@Async`. | Agregar `spring-boot-starter-mail`, externalizar `spring.mail.*` / `app.mail.*` con `${MAIL_*}` (`mail.enabled=false` en `dev`/`test`) y crear `AsyncConfig` (`@EnableAsync`). |
| Flyway `V1`–`V4` | No existe tabla `notificaciones_email`. | Crear migración idempotente **`V5__m08_notificaciones_email.sql`**. |
| `MercadoPagoWebhookService`, `PedidoPresencialService`, `CajaSaldoService`, `TallerPedidoService` | Acreditan pagos y cambian estado a `TERMINADO`, pero aún no publican eventos de notificación. | Publicar `PedidoNotificacionEvent` opcionalmente vía `ApplicationEventPublisher` (preservando constructores previos para compatibilidad con tests `M05`–`M07`) y escuchar `AFTER_COMMIT` con `@Async`. |
| [`ReporteService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/ReporteService.java) & [`ReporteController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/ReporteController.java) | Calculan `/api/reportes/financiero` en `double` legado (`FIN-02`), sin costos, sin ganancia neta desde snapshots, sin filtro de fechas ni alertas. | Conservar intactos `ReporteService` / `ReporteController` y añadir **`DashboardFinancieroService`** + **`DashboardFinancieroController`** en `/api/reportes/dashboard`, `/api/reportes/ganancias` y `/api/reportes/alertas` (`BigDecimal`). |
| [`InsumoBaseService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/InsumoBaseService.java) | Ya provee `obtenerAlertas()` (`requierenReposicion`, `bajoMinimo`). | Reutilizar `InsumoBaseService.obtenerAlertas()` e integrarlo con los pedidos activos `"A Producir"` en `CentroAlertasStockDto`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Disparo `@Async` `AFTER_COMMIT` y Tolerancia a Fallos SMTP (`sequenceDiagram`)
```mermaid
sequenceDiagram
    participant Op as "Webhook MP / Caja / Taller"
    participant Pub as "ApplicationEventPublisher"
    participant List as "PedidoNotificacionEventListener"
    participant Svc as "NotificacionEmailService (@Async)"
    participant SMTP as "JavaMailSender (SMTP)"
    participant DB as "MySQL (notificaciones_email)"

    Op->>Op: "Commit transaccion negocio (Pago o TERMINADO)"
    Op->>Pub: "publishEvent(PedidoNotificacionEvent)"
    Pub-->>List: "@TransactionalEventListener(AFTER_COMMIT)"
    List->>Svc: "enviarNotificacionAsync(pedidoId, tipo)"
    Svc->>DB: "Persistir NotificacionEmail (PENDIENTE)"
    alt "mailEnabled == false o sin JavaMailSender"
        Svc->>DB: "Mantener PENDIENTE (intentos=0)"
    else "mailEnabled == true"
        Svc->>SMTP: "send(SimpleMailMessage)"
        alt "SMTP OK"
            Svc->>DB: "Actualizar ENVIADO + fechaEnvio"
        else "MailException / Timeout"
            Svc->>DB: "Capturar error y guardar ERROR (sin rollback)"
        end
    end
```

### 2.2. Agregación Financiera `BigDecimal` y Centro de Alertas (`flowchart TD`)
```mermaid
flowchart TD
    REQ["GET /api/reportes/dashboard o /ganancias (ADMIN)"] --> VAL{"desde != null && hasta != null && desde > hasta?"}
    VAL -->|"Si"| E400["400 Bad Request"]
    VAL -->|"No"| FIL["Filtrar pedidos activos (excluye CANCELADO, PENDIENTE_PAGO, PENDIENTE_SENA) y pagos en rango"]
    FIL --> SNAP["Calcular costo por item (costoUnitarioAplicado * cantidad) o fallback pedido.costoTotal"]
    SNAP --> KPI["BigDecimal scale=2 HALF_UP: gananciaNetaReal = totalFacturado - totalCostoInsumos"]
    KPI --> DES["Desglose por Tecnica (SUBLIMACION/DTF/NONE), Canal (WEB/PRESENCIAL) y Metodo Pago"]
    DES --> ALT["Centro Alertas: InsumoBaseService.obtenerAlertas() + Pedidos activos requiereReposicion + Emails ERROR/PENDIENTE"]
```

---

## 3. Diseño de Migración Flyway `V5__m08_notificaciones_email.sql`

```sql
CREATE TABLE IF NOT EXISTS notificaciones_email (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_id INT NOT NULL,
    destinatario VARCHAR(255) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    intentos INT NOT NULL DEFAULT 0,
    ultimo_error TEXT NULL,
    fecha_creacion DATETIME NOT NULL,
    fecha_envio DATETIME NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notif_email_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id) ON DELETE CASCADE
);
```
*(Acompañado de índices idempotentes `idx_notif_email_pedido (pedido_id)` e `idx_notif_email_estado_fecha (estado, fecha_creacion)` mediante `information_schema.STATISTICS` siguiendo el patrón de `V4`).*

---

## 4. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear/ampliar en `src/test/java/com/analista/mzsublimaciones/` bajo `// ARRANGE`, `// ACT`, `// ASSERT`:
1. `NotificacionEmailServiceTest.java`: envíos `PAGO_CONFIRMADO` y `PEDIDO_TERMINADO`, captura de `MailSendException` sin propagar, omisión sin email válido, comportamiento con `mailEnabled=false`, reintento exitoso y rechazo `409`/`404`.
2. `DashboardFinancieroServiceTest.java`: ganancia neta real `BigDecimal` desde snapshots `PedidoItem`, desglose por técnica/canal/método, exclusión de `CANCELADO`/`PENDIENTE_PAGO`/`PENDIENTE_SENA`, filtrado `desde`/`hasta`, error `400` para fechas invertidas, ceros con dataset vacío y centro unificado de alertas.
3. `DashboardYNotificacionesControllerTest.java`: contratos JSON y códigos HTTP de `/api/reportes/{dashboard,ganancias,alertas}` y `/api/admin/notificaciones-email/**`.
4. Ampliación de `SecurityAccessTest.java`: cobertura RBAC (`401`, `403` `EMPLEADO`/`CLIENTE`, acceso `ADMIN`) para todos los endpoints nuevos de `M08`.

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
1. Agregar `spring-boot-starter-mail` en `pom.xml` y propiedades `spring.mail.*`/`app.mail.*` en `application*.properties`.
2. Crear `V5__m08_notificaciones_email.sql`, `AsyncConfig`, enums `TipoNotificacionEmail` y `EstadoNotificacionEmail`, entidad `NotificacionEmail` y `NotificacionEmailRepository`.
3. Crear `PedidoNotificacionEvent`, `NotificacionEmailService`, `PedidoNotificacionEventListener` y conectar publicación en `MercadoPagoWebhookService`, `PedidoPresencialService`, `CajaSaldoService` y `TallerPedidoService` (conservando constructores previos).
4. Crear DTOs de notificaciones, reportes y alertas; implementar `DashboardFinancieroService`, `DashboardFinancieroController` y `NotificacionAdminController`.

### Fase 4 — TDD REFACTOR, Walkthrough & Roadmap
1. Revisar limpieza DRY y re-ejecutar `./mvnw.cmd test` completo verificando **100% en verde**.
2. Generar `docs/requirements/v3-08-notificaciones-reportes-dashboard/walkthrough.md` y actualizar `docs/ROADMAP-MODULOS-MVP-V3.md` marcando `M08` como `✅ Completado`.

---

## 5. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **Fallo de servidor SMTP haciendo rollback en Caja, Taller o Webhook** | Pérdida de acreditación de pago o error 500 hacia Mercado Pago. | Publicar `PedidoNotificacionEvent` después del commit (`AFTER_COMMIT`), ejecutar en hilo `@Async` y capturar toda excepción SMTP guardando estado `ERROR`. |
| **Rotura de tests existentes en `M05`/`M06`/`M07` por nuevo parámetro `ApplicationEventPublisher`** | Fallos de compilación en `CheckoutProServiceTest`, `CajaSaldoServiceTest`, `TallerPedidoServiceTest`, etc. | Mantener los constructores actuales delegando con `eventPublisher = null` y añadir un segundo constructor `@Autowired` con `@Nullable` / `ObjectProvider`. |
| **Pérdida de precisión monetaria en reportes por usar `double`** | Violación de `RNF04` y diferencias de centavos en ganancias. | Calcular todas las métricas y desgloses de `M08` exclusivamente con `BigDecimal` (`scale=2`, `HALF_UP`), dejando `ReporteService` legado intacto. |
| **Exposición accidental de métricas financieras al `EMPLEADO`** | Violación de `RNF01`. | Ubicar dashboard, ganancias y alertas bajo `/api/reportes/**` y bandeja de emails bajo `/api/admin/**`, protegidos con `.hasRole("ADMIN")` en `SecurityConfig`. |
