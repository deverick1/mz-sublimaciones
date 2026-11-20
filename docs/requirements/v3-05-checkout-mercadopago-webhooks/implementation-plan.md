# Plan de Implementación Técnica — [M05] Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir"

**Módulo:** `M05` (`v3-05-checkout-mercadopago-webhooks`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado para `M05`.*  
**Artefactos Vinculados:** [`guia-integracion-mercado-pago.md`](guia-integracion-mercado-pago.md) · [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M05)

| Componente Inspeccionado | Estado Actual en el Repositorio | Brecha a Resolver en `M05` |
| :--- | :--- | :--- |
| Migraciones Flyway (`db/migration/`) | Llega hasta `V3__m04_packs_digitales_descarga.sql`. | Crear **`V4__m05_checkout_mercadopago_webhooks.sql`** idempotente añadiendo columnas `BigDecimal`/v3.1 en `pedidos`, `pedido_items`, `pagos` (`mp_payment_id` `UNIQUE`) y creando `detalle_pedido_archivos`. |
| [`MercadoPagoService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoService.java) | Llama al endpoint `/v1/orders` en vez de Checkout Pro `/checkout/preferences` y no distingue `SENA_50`/`TOTAL_100`/`SALDO_RESTANTE` ni metadata de pedido. | Incorporar interfaz `MercadoPagoCheckoutProClient` + `HttpMercadoPagoCheckoutProClient` invocando **`/checkout/preferences`** y **`/v1/payments/{id}`** con `RestClient`, conservando `MercadoPagoService` legado sin romper compatibilidad. |
| [`MercadoPagoWebhookController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/MercadoPagoWebhookController.java) | Solo lee `?data.id=...` de query params (no JSON body de webhooks MP) y llama a `/v1/orders` en lugar de `/v1/payments/{id}`. | Actualizar `MercadoPagoWebhookController` para soportar eventos `payment` por query param y/o JSON body, verificar HMAC-SHA256 con ventana de 5 min y delegar acreditación idempotente en `MercadoPagoWebhookService`. |
| [`CheckoutService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/CheckoutService.java) & [`PublicCheckoutController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/PublicCheckoutController.java) | Calcula en `double` sin `PricingEngineService`, no vincula obligatoriamente al cliente autenticado, ni registra `DetallePedidoArchivo` (`UNICA`/`FRENTE`/`ESPALDA`), ni descuenta `InsumoBase` `"A Producir"`. | Implementar `CheckoutProService` + `CheckoutWebController` (`POST /api/publico/checkout/mercadopago` y `POST /api/cliente/pedidos/{id}/saldo-preferencia`) preservando intactos los flujos/tests heredados hasta completar `M07`. |
| [`Pedido.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Pedido.java), [`PedidoItem.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/PedidoItem.java), [`Pago.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Pago.java) | Usan `double` sin `codigo`, `estadoV3`, `costoTotal`, `gananciaEstimada`, `requiereReposicion`, `stockDescontado` ni `mpPaymentId UNIQUE`. | Añadir campos v3.1 `BigDecimal` sincronizados con campos heredados + enums `CanalPedido`, `EstadoPedidoV3`, `FormaEntrega`, `MetodoPago`, `TipoPago` + entidad `DetallePedidoArchivo`. |
| [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) | `.requestMatchers("/api/publico/**").permitAll()` permite acceso anónimo a todo `/api/publico/**`. | Declarar `.requestMatchers("/api/publico/checkout/**").hasAnyRole("CLIENTE", "ADMIN")` **antes** de `.requestMatchers("/api/publico/**").permitAll()`. |

---

## 2. Diagramas de Arquitectura

### 2.1. Modelo Entidad-Relación de `M05` (Flyway `V4`)
```mermaid
erDiagram
    CLIENTES ||--o{ PEDIDOS : "realiza"
    PEDIDOS ||--o{ PEDIDO_ITEMS : "contiene"
    PEDIDO_ITEMS ||--o{ DETALLE_PEDIDO_ARCHIVOS : "adjunta"
    PEDIDOS ||--o{ PAGOS : "acredita"
    INSUMOS_BASE ||--o{ MOVIMIENTOS_STOCK : "registra venta"

    PEDIDOS {
        int id PK
        string codigo UK
        string canal "WEB | PRESENCIAL"
        string estado_v3 "PENDIENTE_PAGO | SENADO | PAGADO_DISPONIBLE | PENDIENTE_SENA | CONFIRMADO | ..."
        decimal total_decimal "DECIMAL(12,2)"
        decimal costo_total "DECIMAL(12,2)"
        decimal ganancia_estimada "DECIMAL(12,2)"
        decimal monto_pagado "DECIMAL(12,2)"
        decimal saldo_pendiente "DECIMAL(12,2)"
        boolean requiere_reposicion "A Producir"
        boolean stock_descontado
        string mp_preference_id
    }

    PEDIDO_ITEMS {
        int id PK
        int pedido_id FK
        int producto_id
        bigint tarifa_estampado_id
        bigint insumo_base_id
        string tecnica_aplicada
        decimal precio_unitario_aplicado "Snapshot inmutable"
        decimal costo_unitario_aplicado "Snapshot inmutable"
        decimal subtotal_decimal
        boolean descarga_habilitada
    }

    DETALLE_PEDIDO_ARCHIVOS {
        bigint id PK
        int pedido_item_id FK
        string cara "UNICA | FRENTE | ESPALDA"
        string storage_key UK
        string nombre_original
        string content_type
        bigint tamano_bytes
    }

    PAGOS {
        int id PK
        int pedido_id FK
        decimal monto_decimal "DECIMAL(12,2)"
        string metodo "MERCADO_PAGO | EFECTIVO"
        string tipo_pago "SENA_50 | TOTAL_100 | SALDO_RESTANTE"
        string mp_payment_id UK "Garantia idempotencia"
        bigint registrado_por_id
        datetime fecha_hora
    }
```

### 2.2. Procesamiento Idempotente de Webhooks y Stock `"A Producir"`
```mermaid
flowchart TD
    IN["POST /api/publico/mercadopago/webhook"] --> SEC{"Secret MP configurado?"}
    SEC -->|"No"| E503["503 Service Unavailable"]
    SEC -->|"Si"| HMAC{"Firma HMAC-SHA256 + ts <= 5min valida?"}
    HMAC -->|"No"| E401["401 Unauthorized"]
    HMAC -->|"Si"| TOPIC{"Tipo es payment?"}
    TOPIC -->|"No"| OK200A["200 OK Ignorado"]
    TOPIC -->|"Si"| MPAPI["GET /v1/payments/{id}"]
    MPAPI --> APP{"status == approved?"}
    APP -->|"No"| OK200B["200 OK Sin cambios"]
    APP -->|"Si"| LOCK["DB: Pedido findByIdForUpdate (PESSIMISTIC_WRITE)"]
    LOCK --> IDEMP{"Existe Pago con mp_payment_id?"}
    IDEMP -->|"Si"| OK200C["200 OK Idempotente"]
    IDEMP -->|"No"| PAY["Guardar Pago + actualizar montoPagado y saldoPendiente"]
    PAY --> MODAL{"Pedido Digital Puro o Fisico/Mixto?"}
    MODAL -->|"Digital Puro"| ST_DIG["saldo == 0 -> PAGADO_DISPONIBLE + descarga_habilitada=true; else SENADO"]
    MODAL -->|"Fisico / Mixto"| ST_FIS["Pago inicial -> CONFIRMADO + descontar InsumoBase (permite negativos -> requiereReposicion)"]
    ST_FIS --> MIX_DIG["Si incluye DIGITAL_PACK y saldo == 0 -> descarga_habilitada=true"]
```

---

## 3. Plan Detallado por Fases TDD

### Fase 2 — TDD RED (Tests First con patrón AAA obligatorio)
**Estado:** Pendiente de aprobación del usuario (**STOP GATE**).  
Crear/ampliar en `src/test/java/com/analista/mzsublimaciones/` bajo `// ARRANGE`, `// ACT`, `// ASSERT`:
1. `CheckoutProServiceTest.java`: checkout físico `SENA_50` con archivos `FRENTE`+`ESPALDA` sin descontar stock, digital puro `SENA_50`/`TOTAL_100`, mixto, validaciones `400`, saldo restante propietario `200` / anti-IDOR `403` / saldado `409`.
2. `MercadoPagoWebhookServiceTest.java`: idempotencia por `mp_payment_id`, transiciones digital `SENADO` $\rightarrow$ `PAGADO_DISPONIBLE`, descuento `InsumoBase` con stock suficiente y negativo `"A Producir"` (`MovimientoStock(VENTA)`), y pedido mixto sin doble descuento de stock al cobrar `SALDO_RESTANTE`.
3. `MercadoPagoWebhookControllerTest.java`: verificación criptográfica HMAC-SHA256 (`503`, `401` expirado/inválido/nulo), payload JSON vs query param, tópico distinto de `payment` y estados `pending`/`rejected`.
4. Ampliación de `SecurityAccessTest.java`: cobertura RBAC para `/api/publico/checkout/mercadopago` (`401`/`403`) y `/api/cliente/pedidos/{id}/saldo-preferencia`.

Comando RED esperado:
```powershell
./mvnw.cmd test "-Dtest=CheckoutProServiceTest,MercadoPagoWebhookServiceTest,MercadoPagoWebhookControllerTest,SecurityAccessTest"
```

### Fase 3 — TDD GREEN (Implementación Mínima Viable)
Implementar en `src/main/`:
1. Migración `V4__m05_checkout_mercadopago_webhooks.sql`, enums, `DetallePedidoArchivo` + repositorio, y campos v3.1 en `Pedido`, `PedidoItem`, `Pago`, `PedidoRepository`, `PagoRepository`.
2. DTOs + `MercadoPagoCheckoutProClient` + `HttpMercadoPagoCheckoutProClient`.
3. `CheckoutProService`, `MercadoPagoWebhookService`, `CheckoutWebController` y evolución de `MercadoPagoWebhookController` + regla en `SecurityConfig`.
4. Actualización storefront en `carrito-estado.js` / `modal-checkout.html` (`SENA_50` vs `TOTAL_100`).

### Fase 4 — TDD REFACTOR & Walkthrough
1. Limpiar duplicación DRY y verificar `./mvnw.cmd test` **100% en verde**.
2. Generar `docs/requirements/v3-05-checkout-mercadopago-webhooks/walkthrough.md` y actualizar `ROADMAP-MODULOS-MVP-V3.md`.

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **Orden incorrecto de `requestMatchers` en `SecurityConfig`** | Dejar `/api/publico/checkout/mercadopago` abierto a anónimos si va después de `/api/publico/**`. | Declarar `.requestMatchers("/api/publico/checkout/**").hasAnyRole("CLIENTE", "ADMIN")` explícitamente antes de `.requestMatchers("/api/publico/**").permitAll()`. |
| **Concurrencia de webhooks simultáneos para el mismo pago** | Doble registro de `Pago` o doble descuento de stock. | Combinar `PESSIMISTIC_WRITE` sobre `Pedido`, validación previa `existsByMpPaymentId` e índice `UNIQUE` en `pagos.mp_payment_id` capturando `DataIntegrityViolationException` de forma idempotente. |
| **Diferencia de formato en webhooks MP (query param vs JSON)** | Ignorar notificaciones válidas en producción si MP cambia el vehículo de `data.id`. | Extraer `data.id` y `type` desde ambos orígenes (`query param` y JSON body) manteniendo compatibilidad hacia atrás. |
| **Rotura de tests heredados (`CheckoutServiceTest`, `PublicCheckoutControllerTest`)** | Regresión en suite actual de 291 tests. | Sincronizar tanto los campos `DECIMAL(12,2)` nuevos como los heredados (`monto`, `saldoRestante`, `pagado`, `estado`) en `Pedido`, `PedidoItem` y `Pago`. |
