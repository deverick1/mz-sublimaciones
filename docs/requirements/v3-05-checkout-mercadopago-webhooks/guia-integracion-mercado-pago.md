# Guía Paso a Paso — Integración de Mercado Pago Checkout Pro en MZ Sublimaciones v3.1

**Módulo Vinculado:** [`M05`](requirement.md) · [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md)  
**Propósito:** Documentar en detalle técnico y operacional cómo funciona de principio a fin la integración con **Mercado Pago Checkout Pro**, incluyendo el flujo universal de **Seña 50% vs. Total 100%**, verificación criptográfica HMAC-SHA256, idempotencia de pagos, descuento de stock `"A Producir"` y desbloqueo de descargas digitales.

---

## 1. Principios de Arquitectura y Seguridad ("Never Trust the Client")

1. **El navegador nunca decide precios ni confirma pagos:** El importe a cobrar se calcula **exclusivamente en el servidor** mediante `PricingEngineService` en `BigDecimal` (escala 2, `RoundingMode.HALF_UP`), ignorando precios enviados desde `localStorage` o el DOM.
2. **Las URLs de retorno (`back_urls`) son solo informativas:** Cuando Mercado Pago redirige al comprador de vuelta a `/perfil` o `/carrito`, el pedido **NO se marca como pagado ni se descuenta stock** por esa redirección (el usuario podría cerrar la pestaña o manipular parámetros).
3. **La única fuente de verdad es el Webhook firmado + consulta Server-to-Server:** El pedido solo se confirma cuando:
   - Llega una notificación `POST /api/publico/mercadopago/webhook` con firma `x-signature` HMAC-SHA256 válida.
   - El servidor de MZ Sublimaciones consulta directamente `GET https://api.mercadopago.com/v1/payments/{id}` usando `MERCADOPAGO_ACCESS_TOKEN`.
   - Mercado Pago confirma `status == "approved"`.
4. **Cero secretos en el repositorio:** `MERCADOPAGO_ACCESS_TOKEN` y `MERCADOPAGO_WEBHOOK_SECRET` viven únicamente en variables de entorno del sistema o plataforma de deploy.

---

## 2. Diagrama de Secuencia Completo (Flujo Web + Saldo Restante)

```mermaid
sequenceDiagram
    autonumber
    actor Cli as "Cliente (Navegador)"
    participant Web as "CheckoutWebController"
    participant Price as "PricingEngineService"
    participant MPClient as "MercadoPagoCheckoutProClient"
    participant MP as "API Mercado Pago"
    participant Hook as "MercadoPagoWebhookController"
    participant WHSvc as "MercadoPagoWebhookService"
    participant DB as "MySQL (PESSIMISTIC_WRITE)"

    Cli->>Web: "POST /api/publico/checkout/mercadopago (items, SENA_50 o TOTAL_100)"
    Web->>Price: "cotizarInterno(items)"
    Price-->>Web: "total, costoTotal, ganancia, montoSena50"
    Web->>DB: "Guardar Pedido PENDIENTE_SENA / PENDIENTE_PAGO (sin descontar stock)"
    Web->>MPClient: "POST /checkout/preferences (external_reference=codigo, amount=50% o 100%)"
    MPClient->>MP: "Crear Preferencia Checkout Pro"
    MP-->>MPClient: "preferenceId, init_point"
    MPClient-->>Cli: "201 Created -> Redirigir a init_point"

    Cli->>MP: "Abona con tarjeta / dinero en cuenta / Rapipago"
    MP-->>Cli: "Redirige a back_urls (solo visual)"
    MP->>Hook: "POST /api/publico/mercadopago/webhook (x-signature, x-request-id, data.id)"
    Hook->>Hook: "Validar ventana <= 5 min + HMAC-SHA256 (ts, request-id, data.id)"
    Hook->>MPClient: "GET /v1/payments/{data.id}"
    MPClient-->>Hook: "MpPagoDetalle (status=approved, transaction_amount, external_reference)"
    Hook->>WHSvc: "procesarPagoAprobado(detalle)"
    WHSvc->>DB: "findByIdForUpdate + verificar pagos.mp_payment_id UNIQUE"
    alt "Pago nuevo"
        WHSvc->>DB: "Insertar Pago + actualizar saldo_pendiente"
        WHSvc->>DB: "Si pago inicial fisico/mixto -> descontar InsumoBase (permite negativos)"
        WHSvc->>DB: "Si saldo_pendiente == 0 -> descarga_habilitada = true"
        WHSvc-->>Hook: "200 OK Acreditado"
    else "Reintento duplicado"
        WHSvc-->>Hook: "200 OK Idempotente (sin duplicar ni re-descontar stock)"
    end
```

---

## 3. Paso 0 — Configuración en Mercado Pago Developers y Variables de Entorno

### 3.1. Qué configurar en el Panel de Mercado Pago (`developers.mercadopago.com`)
1. Ingresar a **Tus integraciones** $\rightarrow$ Seleccionar/crear la aplicación de tipo **Pagos online (Checkout Pro)**.
2. **Credenciales:**
   - Para pruebas (`dev`/Sandbox): usar **Credenciales de prueba** (`TEST-...`) y cuentas de prueba **Comprador** + **Vendedor**.
   - Para producción (`prod`): usar **Credenciales de producción** (`APP_USR-...`). *(Nota de seguridad: rotar cualquier credencial histórica expuesta antes del deploy).*
3. **Webhooks:**
   - En la sección **Webhooks** $\rightarrow$ **Configurar notificaciones**, ingresar:
     - **URL de producción / túnel:** `https://<tu-dominio>/api/publico/mercadopago/webhook`
     - **Eventos a escuchar:** marcar **Pagos (`payment`)**.
   - Al guardar, Mercado Pago genera la **Clave secreta (`Webhook Secret`)**. Copiarla en `MERCADOPAGO_WEBHOOK_SECRET`.

### 3.2. Variables de Entorno Requeridas
| Variable de Entorno | Ejemplo / Uso | Descripción |
| :--- | :--- | :--- |
| `MERCADOPAGO_ACCESS_TOKEN` | `APP_USR-...` o `TEST-...` | Token Bearer del vendedor para llamar a `/checkout/preferences` y `/v1/payments/{id}`. |
| `MERCADOPAGO_WEBHOOK_SECRET` | `hex_secret_mp...` | Clave secreta usada para verificar la firma HMAC-SHA256 en el header `x-signature`. |
| `APP_BASE_URL` | `https://mzsublimaciones.com` | URL base pública para construir `back_urls` y `notification_url` de las preferencias. |
| `MERCADOPAGO_SANDBOX` | `false` (`true` en pruebas) | Cuando es `true`, devuelve `sandbox_init_point`; cuando es `false`, devuelve `init_point`. |

---

## 4. Paso 1 — Inicio del Checkout Pro y Creación de Preferencia

**Endpoint:** `POST /api/publico/checkout/mercadopago` (requiere sesión `CLIENTE` o `ADMIN` para vincular el `Usuario` al `Pedido` y habilitar trazabilidad anti-IDOR).

1. **Elección Universal de Modalidad de Pago (`tipoPago`):**
   - Ya sea un carrito **físico**, **digital puro (`DIGITAL_PACK`)** o **mixto**, el cliente elige libremente:
     - `SENA_50`: abona el **$50\%$ exacto** calculado con `total.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP)`.
     - `TOTAL_100`: abona el **$100\%$ del total**.
2. **Estado Inicial Sin Descuento de Stock:**
   - Carrito **solo `DIGITAL_PACK`** $\rightarrow$ estado inicial `PENDIENTE_PAGO` (`formaEntrega = DIGITAL`, `descargaHabilitada = false`).
   - Carrito **físico o mixto** $\rightarrow$ estado inicial `PENDIENTE_SENA` (`formaEntrega = RETIRO | ENVIO`, `stockDescontado = false`).
   - Cada línea guarda snapshot inmutable en `BigDecimal` de `precioUnitarioAplicado`, `costoUnitarioAplicado` y `subtotalDecimal`.
   - Para prendas personalizadas con diseño adjunto, persiste `DetallePedidoArchivo` (`UNICA`, `FRENTE`, `ESPALDA`) validando que `storageKey` pertenezca a `private/disenos-clientes/`.
3. **Llamada Oficial a Mercado Pago (`POST https://api.mercadopago.com/checkout/preferences`):**
   El servidor envía este payload JSON (resumido):
   ```json
   {
     "items": [
       {
         "id": "MZ-00042",
         "title": "Pedido MZ Sublimaciones #MZ-00042 (Seña 50%)",
         "quantity": 1,
         "currency_id": "ARS",
         "unit_price": 29750.00
       }
     ],
     "external_reference": "MZ-00042",
     "metadata": {
       "pedido_id": 42,
       "pedido_codigo": "MZ-00042",
       "tipo_pago": "SENA_50"
     },
     "payer": {
       "name": "Ana Pérez",
       "email": "ana@correo.com"
     },
     "back_urls": {
       "success": "https://tu-dominio.com/perfil?pago=aprobado&pedido=MZ-00042",
       "pending": "https://tu-dominio.com/perfil?pago=pendiente&pedido=MZ-00042",
       "failure": "https://tu-dominio.com/carrito?pago=rechazado&pedido=MZ-00042"
     },
     "auto_return": "approved",
     "notification_url": "https://tu-dominio.com/api/publico/mercadopago/webhook"
   }
   ```
4. Mercado Pago responde `id` (`preferenceId`), `init_point` y `sandbox_init_point`. El backend guarda `mp_preference_id` en `Pedido` y devuelve la URL al frontend para redirigir al usuario (`window.location.assign(initPoint)`).

> **Importante sobre `auto_return`:** Si `APP_BASE_URL` es `http://localhost:8080`, Mercado Pago puede rechazar `auto_return: "approved"` si no es HTTPS público; usando un túnel (`ngrok`/`cloudflared`) con `APP_BASE_URL=https://xxxx.ngrok-free.app`, tanto `auto_return` como `notification_url` funcionan sin restricciones.

---

## 5. Paso 2 — Pago del Cliente y Retorno Visual (`back_urls`)

1. El cliente completa el pago dentro de la pasarela segura de Mercado Pago (MZ Sublimaciones jamás toca ni almacena datos de tarjetas).
2. Al finalizar, Mercado Pago redirige el navegador a `back_urls.success` (`/perfil`) o `back_urls.pending`.
3. Mientras el webhook aún está en tránsito (usualmente milisegundos o pocos segundos), el portal `/perfil` muestra el pedido como pendiente hasta que el webhook consolide la acreditación real.

---

## 6. Paso 3 — Validación Criptográfica del Webhook HMAC-SHA256

**Endpoint:** `POST /api/publico/mercadopago/webhook`

Mercado Pago puede enviar los datos del pago como query params (`?type=payment&data.id=123456789`) y/o como cuerpo JSON:
```json
{
  "action": "payment.created",
  "type": "payment",
  "data": { "id": "123456789" }
}
```
Además incluye los headers HTTP:
- `x-signature`: ejemplo `ts=1732050000,v1=7a9f3e...`
- `x-request-id`: ejemplo `req-abc-123`

### Algoritmo de Verificación Paso a Paso
1. Verificar que `MERCADOPAGO_WEBHOOK_SECRET` no esté vacío (sino responder `503 Service Unavailable`).
2. Extraer `data.id` (desde query param `data.id` o JSON `data.id`) y parsear `ts` y `v1` del header `x-signature`.
3. **Protección Anti-Replay:** comprobar que `Math.abs(ahoraSegundosUtc - Long.parseLong(ts)) <= 300` (ventana máxima de 5 minutos).
4. Construir el manifiesto oficial exactamente en el formato exigido por Mercado Pago:
   ```text
   id:<data.id>;request-id:<x-request-id>;ts:<ts>;
   ```
5. Calcular el digest `HmacSHA256` con la clave `MERCADOPAGO_WEBHOOK_SECRET` en UTF-8 y compararlo con `v1` decodificado en hexadecimal usando **`MessageDigest.isEqual(...)`** (comparación en tiempo constante contra timing attacks).
6. Si la firma no coincide, está expirada o faltan headers $\rightarrow$ responder **`401 Unauthorized`** inmediatamente sin consultar la API de Mercado Pago ni tocar la BD.

---

## 7. Paso 4 — Consulta Oficial a Mercado Pago (`GET /v1/payments/{id}`)

Superada la firma HMAC-SHA256:
1. Si el tópico/tipo de evento no corresponde a `payment` (por ejemplo `merchant_order` u otro evento informativo), responder **`200 OK`** para acusar recibo y evitar reintentos infinitos.
2. Ejecutar `GET https://api.mercadopago.com/v1/payments/{data.id}` con header `Authorization: Bearer ${MERCADOPAGO_ACCESS_TOKEN}`.
3. Evaluar la respuesta real de Mercado Pago:
   - Si `status != "approved"` (por ejemplo `pending`, `in_process`, `rejected`, `cancelled`): **responder `200 OK`** sin confirmar el pedido, sin registrar `Pago` y sin descontar stock.
   - Si `status == "approved"`: extraer `id` (`mpPaymentId`), `transaction_amount` (`BigDecimal`), `external_reference` (`codigo` o ID de pedido) y `metadata.tipo_pago` (`SENA_50` / `TOTAL_100` / `SALDO_RESTANTE`), y pasar al acreditador transaccional.

---

## 8. Paso 5 — Acreditación Transaccional, Idempotencia, Stock `"A Producir"` y Desbloqueo Digital

Dentro de una única transacción `@Transactional`:

1. **Bloqueo Pesimista (`PESSIMISTIC_WRITE`):** `pedidoRepository.findByIdForUpdate(pedidoId)` bloquea la fila del pedido en MySQL hasta que termine el commit.
2. **Idempotencia Doble (Lógica + Constraint BD):**
   - Consultar `pagoRepository.existsByMpPaymentId(mpPaymentId)`. Si ya existe (por reintento de Mercado Pago o concurrencia), terminar devolviendo éxito idempotente **sin duplicar pago ni descontar stock dos veces**.
   - La columna `pagos.mp_payment_id` posee restricción `UNIQUE` en MySQL como segunda barrera ante condiciones de carrera.
3. **Registro de Pago y Recálculo de Saldo (`BigDecimal`):**
   - Insertar `Pago` con `metodo = MERCADO_PAGO`, `tipoPago` (`SENA_50`, `TOTAL_100` o `SALDO_RESTANTE`), `montoDecimal` e identificador único `mpPaymentId`.
   - `nuevoMontoPagado = pedido.montoPagado.add(montoAcreditado).setScale(2, HALF_UP)`
   - `nuevoSaldoPendiente = max(0.00, pedido.total.subtract(nuevoMontoPagado))`
4. **Matriz de Transiciones Resultantes:**

| Modalidad del Pedido | Pago Acreditado | `saldo_pendiente` Resultante | Estado Final (`estadoV3`) | Descuenta `InsumoBase`? | `descarga_habilitada` Digital |
| :--- | :--- | :---: | :---: | :---: | :---: |
| **Digital Puro** (`DIGITAL_PACK`) | Seña 50% (`SENA_50`) | `> 0.00` | **`SENADO`** | No | ❌ `false` (bloqueada hasta saldar) |
| **Digital Puro** (`DIGITAL_PACK`) | Total 100% (`TOTAL_100`) | `0.00` | **`PAGADO_DISPONIBLE`** | No | ✅ `true` inmediata |
| **Digital Puro** (`SENADO`) | Saldo (`SALDO_RESTANTE`) | `0.00` | **`PAGADO_DISPONIBLE`** | No | ✅ `true` desbloqueada |
| **Físico / Mixto** | Seña 50% (`SENA_50`) | `> 0.00` | **`CONFIRMADO`** | ✅ Sí (solo una vez) | ❌ `false` (bloqueada hasta saldar) |
| **Físico / Mixto** | Total 100% (`TOTAL_100`) | `0.00` | **`CONFIRMADO`** | ✅ Sí (solo una vez) | ✅ `true` en ítems digitales |
| **Físico / Mixto** (`CONFIRMADO`/`TERMINADO`) | Saldo (`SALDO_RESTANTE`) | `0.00` | Mantiene estado de taller | ❌ No (ya descontado) | ✅ `true` en ítems digitales y habilita `ENTREGADO` |

5. **Política Sin Stock (`"A Producir"`):**
   - Solo si `!pedido.isStockDescontado()`, para cada `PedidoItem` con `insumoBaseId != null` (nunca `DIGITAL_PACK`):
     - Bloquear con `insumoBaseRepository.findByIdForUpdate(insumoBaseId)`.
     - Restar `item.cantidad` **permitiendo stock negativo** (`nuevoStock = actual - cantidad`).
     - Persistir `MovimientoStock` con `tipo = VENTA`, `cantidadDelta = -cantidad`, `stockResultante = nuevoStock`, `pedidoId = pedido.id`.
     - Si `nuevoStock < 0`, marcar `pedido.setRequiereReposicion(true)` para alertar en Taller y Dashboard.
   - Marcar `pedido.setStockDescontado(true)`.

---

## 9. Paso 6 — Pago Online del 50% Restante desde `"Mis Pedidos"` / `"Mis Descargas"`

Cuando el cliente eligió **Seña 50%** (sea pedido físico, mixto o `DIGITAL_PACK` en estado `SENADO`):
1. En `/perfil`, la tarjeta muestra el saldo restante y el botón **`Pagar Saldo 50% con Mercado Pago`**.
2. Al hacer clic, el frontend llama a `POST /api/cliente/pedidos/{pedidoId}/saldo-preferencia`.
3. El backend valida propiedad del cliente (anti-IDOR, `403` si ajeno) y que `saldoPendiente > 0.00` (`409` si ya saldado o cancelado).
4. Crea una nueva preferencia en Mercado Pago Checkout Pro por `saldoPendiente` con `metadata.tipo_pago = "SALDO_RESTANTE"` y redirige al cliente.
5. Cuando el cliente abona ese segundo pago, Mercado Pago dispara el **mismo Webhook** con un nuevo `mpPaymentId`:
   - El sistema acredita `SALDO_RESTANTE`, lleva `saldoPendiente` a `0.00`, actualiza el pedido digital a `PAGADO_DISPONIBLE`, marca **`descargaHabilitada = true`** (desbloqueando al instante `GET /cliente/packs/descargar/{detalleId}`) y permite pasar pedidos físicos a `ENTREGADO` en `M07`.

---

## 10. Paso 7 — Pruebas Locales y Troubleshooting Rápido

### 10.1. Cómo probar en desarrollo local (`dev`)
1. Exponer el puerto local `8080` con HTTPS usando **Cloudflare Tunnel** (`cloudflared tunnel --url http://localhost:8080`) o **ngrok** (`ngrok http 8080`).
2. Configurar en consola/IDE antes de arrancar Spring Boot:
   ```powershell
   $env:MERCADOPAGO_ACCESS_TOKEN="TEST-..."
   $env:MERCADOPAGO_WEBHOOK_SECRET="tu_webhook_secret"
   $env:APP_BASE_URL="https://tu-subdominio.trycloudflare.com"
   $env:MERCADOPAGO_SANDBOX="true"
   ./mvnw.cmd spring-boot:run
   ```
3. Configurar en Mercado Pago Developers la URL `https://tu-subdominio.trycloudflare.com/api/publico/mercadopago/webhook` (evento `payment`).
4. Comprar usando una tarjeta de prueba de Mercado Pago y cuenta comprador de prueba (**nunca** usar el mismo usuario vendedor como comprador porque Mercado Pago rechaza el autopago).

### 10.2. Solución de Problemas Frecuentes
| Síntoma / Código HTTP | Causa Probable | Solución |
| :--- | :--- | :--- |
| **`401 Unauthorized` en Webhook** | `MERCADOPAGO_WEBHOOK_SECRET` no coincide, reloj desfasado `> 5 min` o falta `x-signature`/`x-request-id`. | Verificar la clave secreta en Developers $\rightarrow$ Webhooks y sincronizar reloj NTP del servidor. |
| **`503 Service Unavailable` en Webhook** | Variable `MERCADOPAGO_WEBHOOK_SECRET` vacía o no exportada. | Definir la variable en el entorno del proceso Java y reiniciar. |
| **`502 Bad Gateway` al crear preferencia** | Token `MERCADOPAGO_ACCESS_TOKEN` inválido, `back_urls` con `http://localhost` + `auto_return`, o sin salida HTTPS. | Usar URL pública HTTPS de túnel en `APP_BASE_URL` y token Sandbox/Prod válido. |
| **El usuario redirigido desde MP sigue viendo "Pendiente"** | El webhook tardó unos segundos extra en llegar tras volver el navegador. | Refrescar `/perfil` o implementar polling ligero; nunca aprobar desde `back_urls`. |
| **Reintentos del Webhook de Mercado Pago** | MP reintenta si no recibe `2xx`. | Gracias a `mp_payment_id UNIQUE` + `PESSIMISTIC_WRITE`, los reintentos devuelven `200 OK` sin duplicar cobros ni descontar stock dos veces. |
