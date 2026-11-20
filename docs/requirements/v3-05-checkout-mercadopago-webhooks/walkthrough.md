# Walkthrough de Verificación — [M05] Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir"

**Módulo:** `M05` (`v3-05-checkout-mercadopago-webhooks`)  
**Estado:** ✅ **Completado (TDD GREEN + REFACTOR verificado)**  
**Fecha:** `2026-11-19`  
**Documentos Relacionados:** [`guia-integracion-mercado-pago.md`](guia-integracion-mercado-pago.md) · [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Resumen de Implementación

### Esquema SQL Flyway `V4`, Enums, Entidades y Repositorios
- [`V4__m05_checkout_mercadopago_webhooks.sql`](../../../src/main/resources/db/migration/V4__m05_checkout_mercadopago_webhooks.sql): migración idempotente ejecutada y validada sobre `mz_2026` (versión de esquema `4`). Añade columnas `BigDecimal` y trazabilidad v3.1 en `pedidos` (`codigo UNIQUE`, `canal`, `estado_v3`, `total_decimal`, `costo_total`, `ganancia_estimada`, `monto_pagado`, `saldo_pendiente`, `requiere_reposicion`, `stock_descontado`, `mp_preference_id`, `fecha_creacion`), `pedido_items` (snapshots de tarifa, insumo, técnica, precio/costo unitario y subtotal) y `pagos` (`monto_decimal`, `tipo_pago`, `mp_payment_id UNIQUE`, `registrado_por_id`, `fecha_hora`), y crea `detalle_pedido_archivos` vinculada a `pedido_items`.
- Nuevos enums: [`CanalPedido.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/CanalPedido.java), [`EstadoPedidoV3.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/EstadoPedidoV3.java), [`FormaEntrega.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/FormaEntrega.java), [`MetodoPago.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/MetodoPago.java), [`TipoPago.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/TipoPago.java).
- Entidad [`DetallePedidoArchivo.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/DetallePedidoArchivo.java) y repositorio [`DetallePedidoArchivoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/DetallePedidoArchivoRepository.java), más extensión aditiva de [`Pedido.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Pedido.java), [`PedidoItem.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/PedidoItem.java), [`Pago.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Pago.java), [`PedidoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/PedidoRepository.java) (`findByCodigoForUpdate`) y [`PagoRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/PagoRepository.java) (`existsByMpPaymentId`).

### Checkout Pro Universal (Seña 50% / Total 100%) y Preferencia de Saldo Restante
- Puerto [`MercadoPagoCheckoutProClient.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoCheckoutProClient.java) e implementación HTTP [`HttpMercadoPagoCheckoutProClient.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/HttpMercadoPagoCheckoutProClient.java) sobre `RestClient` (`POST /checkout/preferences` y `GET /v1/payments/{id}`).
- [`CheckoutProService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/CheckoutProService.java) y [`CheckoutWebController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/CheckoutWebController.java):
  - **`POST /api/publico/checkout/mercadopago`:** exige rol `CLIENTE` o `ADMIN` (protegido en [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) antes de `/api/publico/**`), recalcula montos con `PricingEngineService`, permite elegir libremente `SENA_50` o `TOTAL_100` en modalidades física, digital pura y mixta, valida direcciones de envío, claves privadas `private/disenos-clientes/` y doble cara completa (`FRENTE` + `ESPALDA`), y persiste snapshots y archivos sin descontar stock antes del cobro real.
  - **`POST /api/cliente/pedidos/{pedidoId}/saldo-preferencia`:** valida propiedad Anti-IDOR (`403 Forbidden`), rechaza pedidos ya saldados, cancelados o sin pago inicial (`409 Conflict`), y crea la preferencia Checkout Pro por el `saldoPendiente` exacto con `TipoPago.SALDO_RESTANTE`.

### Webhook Idempotente HMAC-SHA256, Desbloqueo Digital y Stock "A Producir"
- [`MercadoPagoWebhookController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/MercadoPagoWebhookController.java): soporta eventos `payment` tanto vía query params como payload JSON, exige `MERCADOPAGO_WEBHOOK_SECRET` (`503`), verifica firma `x-signature` HMAC-SHA256 en tiempo constante con tolerancia de 5 minutos (`401`), descarta tópicos distintos de `payment` con `200 OK` sin consultar MP, y consulta `/v1/payments/{id}` antes de confirmar.
- [`MercadoPagoWebhookService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/MercadoPagoWebhookService.java): aplica bloqueo pesimista `PESSIMISTIC_WRITE`, idempotencia por `mp_payment_id` (prevención previa + captura de `DataIntegrityViolationException`), desbloqueo de descargas digitales únicamente al llegar a `saldoPendiente == 0.00` (`PAGADO_DISPONIBLE`), y descuento único de `InsumoBase` permitiendo stock negativo (`requiereReposicion = true`) con trazabilidad en `MovimientoStock(VENTA)`.

### Integración Storefront
- Actualización de [`modal-checkout.html`](../../../src/main/resources/templates/componentes/modal-checkout.html), [`carrito-estado.js`](../../../src/main/resources/static/js/modulos/carrito-estado.js) y [`perfil.js`](../../../src/main/resources/static/js/perfil.js) para envío al endpoint `M05`, opción de entrega digital y botón de pago de saldo restante tanto en **"Mis pedidos"** como en **"Mis descargas"**.

---

## 2. Evidencia de Verificación Automatizada

Ejecución completa de regresión tras el último refactor (`./mvnw.cmd test`):

```text
Tests run: 327, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS (Total time: 24.177 s)
```

- **Flyway:** validó 5 migraciones (`V1`–`V4`), esquema `mz_2026` en versión `4`.

| Suite / Módulo Verificado | Casos Ejecutados | Resultado | Cobertura Clave |
| :--- | :---: | :---: | :--- |
| `CheckoutProServiceTest` *(nuevo M05)* | `14` | ✅ 0 fallos | Checkout físico/digital/mixto `SENA_50` y `TOTAL_100`, archivos `FRENTE`/`ESPALDA`, validaciones `400`, saldo restante `200`/`403`/`409` |
| `MercadoPagoWebhookControllerTest` *(nuevo M05)* | `8` | ✅ 0 fallos | HMAC-SHA256 (`503`, `401` expirado/manipulado/nulo), query params y JSON body, tópicos no-`payment` |
| `MercadoPagoWebhookServiceTest` *(nuevo M05)* | `7` | ✅ 0 fallos | Idempotencia `mp_payment_id`, transición digital `SENADO` → `PAGADO_DISPONIBLE`, stock negativo `"A Producir"`, pedido mixto y estados `pending`/`rejected` |
| `SecurityAccessTest` *(ampliado M05)* | `67` | ✅ 0 fallos | RBAC `POST /api/publico/checkout/mercadopago` (`401`/`403`/`400`), `POST /api/cliente/pedidos/{id}/saldo-preferencia` y Cookie `HttpOnly` |
| `ViewRenderingTest` *(regresión Thymeleaf + JS)* | `14` | ✅ 0 fallos | Vistas SSR HTTP `200 OK` y `node --check` sobre `carrito-estado.js` y `perfil.js` |
| `CartStorageQuotaTest` *(regresión Node vm)* | `2` | ✅ 0 fallos | Persistencia sin `QuotaExceededError` ni ruptura tras cambios en `carrito-estado.js` |
| Suites previas (`M01`–`M04` y legado) | `215` | ✅ 0 fallos | Cero regresiones |

---

## 3. Verificación Final de Reglas (`CA` & `RN`)

| Criterio / Regla | Estado | Evidencia |
| :--- | :---: | :--- |
| `CA-01` (Flyway `V4`) | ✅ | `V4__m05_checkout_mercadopago_webhooks.sql` aplicada y validada en `mz_2026`. |
| `CA-02`, `RN-01`, `RN-02` | ✅ | `CheckoutProServiceTest` + `SecurityAccessTest` (Seña 50% / Total 100% universal, snapshots `BigDecimal`, archivos privados). |
| `CA-03` (Saldo restante `/perfil`) | ✅ | `CheckoutProServiceTest` + `SecurityAccessTest` + UI en `perfil.js`. |
| `CA-04`, `RNF03` (Webhook HMAC) | ✅ | `MercadoPagoWebhookControllerTest` + consulta real `/v1/payments/{id}`. |
| `CA-05`, `CA-06`, `RN-03`, `RN-04` | ✅ | `MercadoPagoWebhookServiceTest` (idempotencia `mp_payment_id`, desbloqueo digital al 100% y stock `"A Producir"`). |
| `CA-07` (`UI` y sintaxis JS) | ✅ | `ViewRenderingTest` + `CartStorageQuotaTest` en verde. |
