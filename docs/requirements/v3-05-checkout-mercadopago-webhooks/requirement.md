# Requerimiento de Negocio — [M05] Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir"

> 📘 **Guía Independiente de Integración Mercado Pago:** Ver paso a paso operacional y técnico en [`guia-integracion-mercado-pago.md`](guia-integracion-mercado-pago.md).

---

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M05` |
| **Module Slug** | `v3-05-checkout-mercadopago-webhooks` |
| **Referencias Spec / ADR** | `RF05`, `RF11`, `RNF01`, `RNF03`, `RNF04`, `CU01`, `CU03` (pago de saldo), `ADR-001` |
| **Documentos Relacionados** | [`guia-integracion-mercado-pago.md`](guia-integracion-mercado-pago.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | `CLIENTE` / `ADMIN` (Checkout Web `/api/publico/checkout/mercadopago` y saldo restante `/api/cliente/pedidos/{id}/saldo-preferencia`) · Público autenticado por HMAC-SHA256 (`POST /api/publico/mercadopago/webhook`) · `EMPLEADO` bloqueado (`403`) en endpoints web de cliente |
| **Dependencias** | `M01` (`✅ Completado`) · `M02` (`✅ Completado`) · `M03` (`✅ Completado`) · `M04` (`✅ Completado`) |
| **Módulo Funcional** | Checkout Pro MP Universal (`50%`/`100%`), Webhook Idempotente, Inventario `"A Producir"` y Desbloqueo Digital |

---

## 2. Historias de Usuario

1. **HU-01 — Como Cliente web autenticado (`CLIENTE`) (`RF05`, `CU01`),**  
   **necesito** iniciar mi pedido web mediante Checkout Pro de Mercado Pago eligiendo libremente entre **Seña 50%** (`SENA_50`) o **Total 100%** (`TOTAL_100`) tanto para productos físicos, packs digitales (`DIGITAL_PACK`) como carritos mixtos, con cálculo oficial en servidor (`PricingEngineService`),  
   **para** abonar de forma flexible y segura sin que ningún importe calculado en navegador pueda alterar el cobro real.

2. **HU-02 — Como Sistema de MZ Sublimaciones (`RNF03`, `RF11`),**  
   **necesito** procesar webhooks de Mercado Pago verificando firma HMAC-SHA256, consultando la API oficial `/v1/payments/{id}`, aplicando bloqueo pesimista `PESSIMISTIC_WRITE` e idempotencia por `mp_payment_id UNIQUE` para descontar `InsumoBase` (permitiendo stock negativo `"A Producir"`) una única vez y habilitar descargas digitales únicamente al llegar a `saldo_pendiente == 0.00`,  
   **para** impedir cobros duplicados, fraudes por notificaciones falsas, sobre-descuentos de stock o entregas impagas.

3. **HU-03 — Como Cliente que abonó Seña 50% (`CU03`),**  
   **necesito** generar desde `/perfil` una preferencia de Checkout Pro por el `saldo_pendiente` (`SALDO_RESTANTE`) de mi pedido señado,  
   **para** completar el pago online al 100% y desbloquear automáticamente la descarga de mis packs digitales o habilitar la entrega física.

---

## 3. Criterios de Aceptación

### `CA-01` — Migración Flyway `V4__m05_checkout_mercadopago_webhooks.sql` y Modelo `BigDecimal`
1. Migración SQL idempotente compatible con `mz_2026` existente y base vacía (sin `DELIMITER` ni procedimientos almacenados, usando `information_schema` y `PREPARE/EXECUTE`).
2. Evolución de tablas conservando columnas heredadas por retrocompatibilidad hasta completar `M06`/`M07`:
   - **`pedidos`**: añade `codigo VARCHAR(40) NULL` (único), `canal VARCHAR(20) NULL`, `estado_v3 VARCHAR(30) NULL`, `total_decimal DECIMAL(12,2) NULL`, `costo_total DECIMAL(12,2) NULL`, `ganancia_estimada DECIMAL(12,2) NULL`, `monto_pagado DECIMAL(12,2) NULL`, `saldo_pendiente DECIMAL(12,2) NULL`, `requiere_reposicion BIT(1) NOT NULL DEFAULT 0`, `stock_descontado BIT(1) NOT NULL DEFAULT 0`, `mp_preference_id VARCHAR(120) NULL`, `fecha_creacion DATETIME NULL`.
   - **`pedido_items`**: añade `tarifa_estampado_id BIGINT NULL`, `insumo_base_id BIGINT NULL`, `tecnica_aplicada VARCHAR(30) NULL`, `precio_unitario_aplicado DECIMAL(12,2) NULL`, `costo_unitario_aplicado DECIMAL(12,2) NULL`, `subtotal_decimal DECIMAL(12,2) NULL`.
   - **`detalle_pedido_archivos` (nueva tabla)**: `id BIGINT PK AUTO_INCREMENT`, `pedido_item_id INT NOT NULL FK -> pedido_items(id) ON DELETE CASCADE`, `cara VARCHAR(20) NOT NULL`, `storage_key VARCHAR(500) NOT NULL UNIQUE`, `nombre_original VARCHAR(255) NOT NULL`, `content_type VARCHAR(120) NOT NULL`, `tamano_bytes BIGINT NOT NULL DEFAULT 0`.
   - **`pagos`**: añade `monto_decimal DECIMAL(12,2) NULL`, `tipo_pago VARCHAR(30) NULL`, `mp_payment_id VARCHAR(120) NULL UNIQUE`, `registrado_por_id BIGINT NULL`, `fecha_hora DATETIME NULL`.
3. Nuevos enums de dominio (`Model/`): `CanalPedido` (`WEB`, `PRESENCIAL`), `EstadoPedidoV3` (`PENDIENTE_PAGO`, `SENADO`, `PAGADO_DISPONIBLE`, `PENDIENTE_SENA`, `CONFIRMADO`, `EN_PRODUCCION`, `TERMINADO`, `ENTREGADO`, `CANCELADO`), `FormaEntrega` (`RETIRO`, `ENVIO`, `DIGITAL`), `MetodoPago` (`MERCADO_PAGO`, `EFECTIVO`), `TipoPago` (`SENA_50`, `TOTAL_100`, `SALDO_RESTANTE`).

---

### `CA-02` — Checkout Pro Web (`POST /api/publico/checkout/mercadopago`)
1. Endpoint protegido en `SecurityConfig` para **`CLIENTE` y `ADMIN`** (`401 Unauthorized` para anónimo, `403 Forbidden` para `EMPLEADO`), ubicado antes de `/api/publico/**`.
2. Resuelve el `Usuario` autenticado y su `Cliente` vinculado (`Usuario -> Cliente` o alta automática vinculada), garantizando trazabilidad anti-IDOR.
3. Valida entrada:
   - `tipoPago` obligatorio (`SENA_50` o `TOTAL_100`; rechaza `SALDO_RESTANTE` o nulo con `400 Bad Request`).
   - `items` cotizados íntegramente mediante `PricingEngineService.cotizarInterno(...)` en **`BigDecimal`** (ignora precios del frontend).
   - `formaEntrega`:
     - Si el carrito es 100% `DIGITAL_PACK` y no se envía o envía `DIGITAL`/`RETIRO`, normaliza `DIGITAL`.
     - Si incluye ítems físicos, exige `RETIRO` o `ENVIO`; si es `ENVIO`, exige `direccionEntrega` no vacía (`400 Bad Request`).
   - Archivos personalizados (`DetallePedidoArchivo`): valida que cada `storageKey` inicie por `"private/disenos-clientes/"` sin traversal (`400 Bad Request`). Si un ítem `SUBLIMACION` eligió `Frente + espalda` (`requiereDosCaras == true`) y adjunta archivos en checkout, exige ambas caras (`FRENTE` y `ESPALDA`); si adjunta archivos por unidad, los persiste vinculados al `PedidoItem`.
4. Persiste `Pedido` (`canal = WEB`), `PedidoItem` (con snapshot inmutable de `precioUnitarioAplicado`, `costoUnitarioAplicado`, `subtotalDecimal`, `tarifaEstampadoId`, `insumoBaseId`, `tecnicaAplicada`) y `DetallePedidoArchivo`:
   - Carrito **digital puro** $\rightarrow$ estado inicial `PENDIENTE_PAGO` (`formaEntrega = DIGITAL`, `descargaHabilitada = false`).
   - Carrito **físico o mixto** $\rightarrow$ estado inicial `PENDIENTE_SENA` (`descargaHabilitada = false`, `stockDescontado = false`).
   - **Nunca descuenta `InsumoBase` ni habilita descargas al crear el pedido o preferencia.**
5. Invoca `MercadoPagoCheckoutProClient.crearPreferencia(...)` por el importe exacto (`montoSena50` si `SENA_50`, o `total` si `TOTAL_100`), guarda `mpPreferenceId` y responde `201 Created` con `CheckoutProResponse`.

---

### `CA-03` — Preferencia Online de Saldo Restante (`POST /api/cliente/pedidos/{pedidoId}/saldo-preferencia`)
1. Endpoint protegido bajo `/api/cliente/**` (`CLIENTE` y `ADMIN` únicamente; `401` anónimo, `403` `EMPLEADO`).
2. Verifica existencia del `Pedido` (`404 Not Found`) y pertenencia al usuario autenticado (`403 Forbidden` si el pedido pertenece a otro cliente — Anti-IDOR).
3. Valida reglas de estado y saldo (`409 Conflict`):
   - Pedido no debe estar `CANCELADO`.
   - `saldoPendiente` debe ser estrictamente `> 0.00` (`409 Conflict` `"El pedido ya se encuentra saldado al 100%"`).
   - Pedido debe haber recibido previamente un pago inicial (`montoPagado > 0.00`; si aún nunca abonó seña debe completar su pago inicial).
4. Genera una nueva preferencia Checkout Pro por `saldoPendiente` con `metadata.tipo_pago = "SALDO_RESTANTE"` y `external_reference = pedido.getCodigo()` (o `"MZ-" + pedidoId`), y retorna `SaldoPreferenciaResponse(pedidoId, codigo, saldoPendiente, preferenceId, initPoint)`.

---

### `CA-04` — Webhook Mercado Pago: Firma HMAC-SHA256 y Consulta Oficial `/v1/payments/{id}`
1. `POST /api/publico/mercadopago/webhook` permanece `permitAll()` bajo `/api/publico/**` y valida criptográficamente cada notificación:
   - Si `MERCADOPAGO_WEBHOOK_SECRET` no está configurado $\rightarrow$ `503 Service Unavailable`.
   - Acepta tanto query param `?data.id=...` + `?type=...` como payload JSON `{"type":"payment","data":{"id":"..."}}`.
   - Exige headers `x-signature` (`ts=...`, `v1=...`) y `x-request-id`, ventana temporal $\le 5\text{ minutos}$ respecto a `UTC` actual y firma HMAC-SHA256 del manifiesto `"id:" + dataId + ";request-id:" + requestId + ";ts:" + ts + ";"` verificada con `MessageDigest.isEqual(...)` $\rightarrow$ **`401 Unauthorized`** si falla cualquier chequeo.
2. Si el tópico/tipo de evento es explícitamente distinto de `"payment"` (ej. `merchant_order`), responde `200 OK` sin efectos secundarios.
3. Consulta obligatoriamente `MercadoPagoCheckoutProClient.consultarPago(dataId)` (`GET /v1/payments/{id}`). Si `status` no es `"approved"`, responde `200 OK` sin confirmar pedido, sin crear `Pago` y sin descontar stock.

---

### `CA-05` — Acreditación Idempotente (`PESSIMISTIC_WRITE`) y Máquina de Estados 50% / 100%
1. Resuelve `Pedido` por `external_reference` (código o ID numérico) o `metadata.pedido_id` usando bloqueo pesimista `PedidoRepository.findByIdForUpdate(...)`.
2. **Idempotencia:** verifica `pagoRepository.existsByMpPaymentId(mpPaymentId)` (apoyado por constraint `UNIQUE` sobre `pagos.mp_payment_id` en MySQL). Si el pago ya fue procesado anteriormente, responde de forma idempotente (`200 OK`) sin registrar segundo `Pago`, sin sumar dos veces `montoPagado` y sin volver a descontar stock.
3. Valida coherencia básica de importe (`montoAcreditado > 0.00`).
4. Persiste `Pago` en `BigDecimal` (`metodo = MERCADO_PAGO`, `tipoPago` inferido de `metadata` o del saldo), actualiza `montoPagado` y `saldoPendiente = max(0.00, total - montoPagado)` (manteniendo sincronizados `monto`, `saldoRestante`, `pagado`, `estado`, `estadoFinanciero` legados para compatibilidad total con `M04` y reportes).
5. Aplica transiciones exactas:
   - **Digital Puro (`DIGITAL_PACK`):**
     - `saldoPendiente > 0.00` $\rightarrow$ `estadoV3 = SENADO`, `descargaHabilitada = false`.
     - `saldoPendiente == 0.00` $\rightarrow$ `estadoV3 = PAGADO_DISPONIBLE`, `pagado = true`, y habilita `descargaHabilitada = true` en todas sus líneas digitales.
   - **Físico o Mixto:**
     - Si estaba en `PENDIENTE_SENA` (o `PENDIENTE_PAGO`) $\rightarrow$ `estadoV3 = CONFIRMADO`, ejecuta descuento de stock único (`stockDescontado = true`), y habilita `descargaHabilitada = true` en líneas `DIGITAL_PACK` **únicamente si `saldoPendiente == 0.00`**.
     - Si ya había descontado stock (ej. pago `SALDO_RESTANTE` posterior en estado `CONFIRMADO`, `EN_PRODUCCION` o `TERMINADO`) $\rightarrow$ conserva el estado productivo actual, **NO descuenta stock nuevamente**, y si `saldoPendiente == 0.00` marca `pagado = true` y `descargaHabilitada = true` en los ítems `DIGITAL_PACK` que incluya el pedido.

---

### `CA-06` — Descuento de Stock `InsumoBase` y Política `"A Producir"`
1. Se ejecuta únicamente cuando `!pedido.isStockDescontado()` al acreditarse el primer pago vía Webhook (nunca al crear preferencia impaga ni en el segundo pago `SALDO_RESTANTE`).
2. Para cada `PedidoItem` cuyo `insumoBaseId != null` y cuyo producto no sea `DIGITAL_PACK`:
   - Adquiere bloqueo pesimista `insumoBaseRepository.findByIdForUpdate(insumoBaseId)`.
   - Resta `item.getCantidad()` admitiendo saldo negativo (`stockResultante < 0`, sin lanzar excepción ni bloquear compra).
   - Persiste `MovimientoStock` con `tipo = VENTA`, `cantidadDelta = -item.getCantidad()`, `stockResultante`, `pedidoId = pedido.getId()`, `motivo = "Venta web pedido " + pedido.getCodigo()`.
   - Si `stockResultante < 0`, marca `pedido.setRequiereReposicion(true)`.
3. Marca `pedido.setStockDescontado(true)`.

---

### `CA-07` — Integración Storefront (`modal-checkout` / `carrito-estado.js` / `perfil.js`) y Regresión Cero
1. Actualiza el envío del carrito web cuando hay sesión cliente (`POST /api/publico/checkout/mercadopago`) seleccionando `SENA_50` / `TOTAL_100` con aviso claro de flujo directo a taller (sin muestra/mockup previo), conservando compatibilidad de VM Node en `CartStorageQuotaTest` y sintaxis JS en `ViewRenderingTest`.
2. Conecta el botón `"Pagar Saldo 50%"` ya renderizado en `/perfil` (`M04`) directamente con `POST /api/cliente/pedidos/{pedidoId}/saldo-preferencia`.
3. Conserva verdes los endpoints y tests legados existentes (`CheckoutServiceTest`, `PublicCheckoutControllerTest`, `PedidoServiceTest`, `PagoServiceTest`).

---

## 4. Reglas de Negocio Derivadas y Requerimientos No Funcionales

* **RN-01 (Precisión Contable Inmutable):** Todo cálculo y snapshot en `Pedido`, `PedidoItem` y `Pago` se realiza y almacena en `BigDecimal` / `DECIMAL(12,2)`.
* **RN-02 (Elección Universal 50% / 100%):** Físicos, digitales puros y mixtos admiten por igual `SENA_50` y `TOTAL_100`, resguardando entrega física (`M07`) y descarga digital (`M04`) detrás de `saldo_pendiente == 0.00`.
* **RN-03 (Idempotencia Garantizada `RNF03`):** Reintentos múltiples o concurrentes del webhook de Mercado Pago para un mismo `mp_payment_id` nunca duplican `Pago` ni re-descuentan `InsumoBase`.
* **RN-04 (Stock "A Producir"):** Stock insuficiente jamás rechaza pagos ya acreditados ni bloquea compras; descuenta a negativo y marca `Pedido.requiereReposicion = true`.
* **RN-05 (No Trust Client):** Ningún precio, estado de pago o saldo recibido del navegador influye en el monto cobrado ni en la acreditación.
