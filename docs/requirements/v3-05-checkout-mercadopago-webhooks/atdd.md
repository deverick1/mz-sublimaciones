# Especificación ATDD y Contratos de Prueba — [M05] Checkout Pro Mercado Pago, Webhooks Idempotentes & Stock "A Producir"

**Módulo:** `M05` (`v3-05-checkout-mercadopago-webhooks`)  
**Guía Operacional Relacionada:** [`guia-integracion-mercado-pago.md`](guia-integracion-mercado-pago.md)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M05] Checkout Pro Mercado Pago, Webhooks Idempotentes y Stock "A Producir"
  Como Cliente web y Sistema transaccional de MZ Sublimaciones
  Quiero iniciar pagos de Seña 50% o Total 100% con Checkout Pro y confirmar pagos vía Webhook idempotente firmado con HMAC-SHA256
  Para acreditar ventas con precisión BigDecimal, descontar insumos en modo "A Producir" y desbloquear packs digitales solo al saldar el 100%

  # ============================================================================
  # BLOQUE A: CHECKOUT PRO WEB UNIVERSAL 50% / 100% (CheckoutProService)
  # ============================================================================

  @happy-path @checkout @fisico @sena50
  Escenario: Checkout web físico con Seña 50% persiste snapshot BigDecimal y archivos FRENTE/ESPALDA sin descontar stock
    Dado un cliente autenticado "ana@correo.com" con carrito de 3 prendas Sublimación ("Frente + espalda") cotizado en 45000.00 (costo 35520.00, seña 22500.00)
    Y archivos adjuntos con claves "private/disenos-clientes/frente.png" (FRENTE) y "private/disenos-clientes/espalda.pdf" (ESPALDA)
    Cuando "ana@correo.com" solicita POST "/api/publico/checkout/mercadopago" con tipoPago "SENA_50" y formaEntrega "RETIRO"
    Entonces el pedido se persiste con estadoV3 PENDIENTE_SENA, totalDecimal 45000.00, costoTotal 35520.00, gananciaEstimada 9480.00, saldoPendiente 45000.00 y stockDescontado falso
    Y se persisten 2 DetallePedidoArchivo (FRENTE y ESPALDA) vinculados al PedidoItem
    Y MercadoPagoCheckoutProClient.crearPreferencia es invocado exactamente por monto 22500.00 con tipoPago SENA_50
    Y NO se descuenta ningún InsumoBase todavía

  @happy-path @param @checkout @modalidades
  Esquema del escenario: Elección libre SENA_50 o TOTAL_100 en Digital Puro, Físico y Mixto
    Dado un carrito autenticado de modalidad "<modalidad>" con total calculado 20000.00
    Cuando se solicita checkout con tipoPago "<tipo_pago>"
    Entonces el estado inicial resulta "<estado_inicial>" y descargaHabilitada resulta falso en todos los ítems
    Y la preferencia Mercado Pago se genera por importe <monto_preferencia> con tipoPago "<tipo_pago>"

    Ejemplos:
      | modalidad    | tipo_pago | estado_inicial | monto_preferencia |
      | DIGITAL_PURO | SENA_50   | PENDIENTE_PAGO | 10000.00          |
      | DIGITAL_PURO | TOTAL_100 | PENDIENTE_PAGO | 20000.00          |
      | MIXTO        | SENA_50   | PENDIENTE_SENA | 10000.00          |
      | MIXTO        | TOTAL_100 | PENDIENTE_SENA | 20000.00          |

  @edge-case @param @checkout @validacion
  Esquema del escenario: Validaciones de entrega, tipo de pago y archivos privados en CheckoutProService
    Cuando un cliente intenta registrar checkout web con error "<caso>"
    Entonces el servicio lanza ResponseStatusException con HTTP 400 BAD_REQUEST y mensaje "<mensaje>"

    Ejemplos:
      | caso                                         | mensaje                                                                |
      | tipoPago SALDO_RESTANTE en checkout inicial  | En el checkout inicial debés elegir Seña 50% o Total 100%              |
      | envío sin dirección                          | La dirección de envío es obligatoria                                   |
      | storageKey fuera de private/disenos-clientes | Clave de archivo de diseño inválida para checkout                      |
      | Frente + espalda con archivo parcial         | La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos |

  # ============================================================================
  # BLOQUE B: WEBHOOK HMAC-SHA256, CONSULTA MP E IDEMPOTENCIA (RNF03)
  # ============================================================================

  @seguridad @param @webhook
  Esquema del escenario: Rechazo criptográfico del Webhook ante secreto ausente, firma inválida o timestamp expirado
    Cuando llega una notificación al Webhook en condición "<escenario>"
    Entonces responde con código HTTP <status> sin invocar consultarPago ni modificar pedidos

    Ejemplos:
      | escenario                              | status |
      | secret de webhook vacío / no configurado | 503    |
      | x-signature manipulada o inválida       | 401    |
      | timestamp ts expirado (> 5 minutos)     | 401    |
      | headers x-signature o x-request-id nulos| 401    |

  @happy-path @webhook @estados-no-aprobados
  Escenario: Notificación de pago "pending" o "rejected" responde 200 OK sin confirmar ni descontar stock
    Dado un webhook con firma HMAC-SHA256 válida para data.id "987654321"
    Y MercadoPagoCheckoutProClient.consultarPago("987654321") retorna status "pending" (o "rejected")
    Cuando se procesa el webhook
    Entonces el controlador responde 200 OK
    Y el Pedido continúa en PENDIENTE_SENA / PENDIENTE_PAGO sin insertar Pago y sin descontar InsumoBase

  @idempotencia @rnf03 @webhook
  Escenario: Reintentos duplicados con el mismo mp_payment_id acreditan el pago y descuentan stock UNA SOLA VEZ
    Dado un Pedido físico PENDIENTE_SENA de 3 prendas con InsumoBase en stockActual 10
    Y un pago aprobado en MP con mpPaymentId "MP-PAY-555" por 15000.00
    Cuando el Webhook recibe dos veces la notificación aprobada para "MP-PAY-555"
    Entonces en la primera llamada registra un Pago, pasa a CONFIRMADO y descuenta InsumoBase a 7
    Y en la segunda llamada retorna idempotente sin insertar segundo Pago, sin duplicar montoPagado y dejando InsumoBase exactamente en 7

  # ============================================================================
  # BLOQUE C: TRANSICIONES 50%/100%, STOCK "A PRODUCIR" Y DESBLOQUEO DIGITAL
  # ============================================================================

  @happy-path @digital @regla-50-100
  Escenario: Pedido Digital Puro con Seña 50% pasa a SENADO (bloqueado) y se desbloquea al pagar Saldo 50%
    Dado un Pedido digital puro PENDIENTE_PAGO de total 10000.00
    Cuando el Webhook acredita el pago inicial SENA_50 de 5000.00 ("MP-PAY-1")
    Entonces estadoV3 resulta SENADO, saldoPendiente es 5000.00 y detalle.descargaHabilitada permanece en falso
    Y cuando el Webhook acredita posteriormente el pago SALDO_RESTANTE de 5000.00 ("MP-PAY-2")
    Entonces estadoV3 resulta PAGADO_DISPONIBLE, saldoPendiente es 0.00, pagado es verdadero y detalle.descargaHabilitada pasa a verdadero

  @stock @a-producir @rf11
  Escenario: Acreditación física con stock insuficiente descuenta a negativo, marca requiereReposicion y registra MovimientoStock VENTA
    Dado un Pedido físico PENDIENTE_SENA por 4 remeras vinculadas al InsumoBase id 80 con stockActual 1
    Cuando el Webhook acredita el pago aprobado "MP-PAY-777"
    Entonces el stockActual de InsumoBase id 80 queda en -3 (sin bloquear la venta)
    Y Pedido.requiereReposicion resulta verdadero y Pedido.stockDescontado resulta verdadero
    Y se persiste MovimientoStock con tipo VENTA, cantidadDelta -4, stockResultante -3 y pedidoId del pedido

  @happy-path @mixto @desbloqueo
  Escenario: Pedido Mixto con Seña 50% descuenta stock una sola vez y desbloquea su parte digital al recibir SALDO_RESTANTE
    Dado un Pedido mixto (2 remeras físicas + 1 DIGITAL_PACK) de total 30000.00
    Cuando el Webhook acredita SENA_50 (15000.00, "MP-MIX-1")
    Entonces pasa a CONFIRMADO, descuenta 2 unidades de InsumoBase (stockDescontado=true) y el item digital queda con descargaHabilitada=false
    Cuando posteriormente el Webhook acredita SALDO_RESTANTE (15000.00, "MP-MIX-2")
    Entonces saldoPendiente queda en 0.00, el item digital pasa a descargaHabilitada=true y NO se vuelve a descontar InsumoBase

  # ============================================================================
  # BLOQUE D: SALDO RESTANTE EN /PERFIL Y MATRIZ RBAC
  # ============================================================================

  @happy-path @seguridad @anti-idor @saldo
  Escenario: Preferencia de saldo restante permite al dueño, rechaza 403 Anti-IDOR y 409 si ya está saldado
    Dado un Pedido id 42 perteneciente a "ana@correo.com" en estado SENADO con montoPagado 5000.00 y saldoPendiente 5000.00
    Cuando "ana@correo.com" solicita POST "/api/cliente/pedidos/42/saldo-preferencia"
    Entonces responde 200 OK creando preferencia MP por 5000.00 con tipoPago SALDO_RESTANTE
    Cuando otro cliente "intruso@correo.com" solicita POST "/api/cliente/pedidos/42/saldo-preferencia"
    Entonces responde 403 FORBIDDEN
    Cuando "ana@correo.com" intenta generar saldo-preferencia sobre un pedido con saldoPendiente 0.00
    Entonces responde 409 CONFLICT

  @seguridad @rbac @m05
  Escenario: Matriz de autorización RBAC en endpoints de Checkout Web M05
    Cuando se consultan los nuevos endpoints de M05:
      | Endpoint                                       | Anónimo | EMPLEADO | CLIENTE | ADMIN |
      | POST /api/publico/checkout/mercadopago         | 401     | 403      | 201/400 | 201/400 |
      | POST /api/cliente/pedidos/99/saldo-preferencia | 401     | 403      | 404/200 | 404/200 |
      | POST /api/publico/mercadopago/webhook          | HMAC    | HMAC     | HMAC    | HMAC  |
```

---

## 2. Contratos de Interfaz Java y Excepciones

### 2.1. Nuevos Enums (`com.analista.mzsublimaciones.Model`)
```java
public enum CanalPedido { WEB, PRESENCIAL }

public enum EstadoPedidoV3 {
    PENDIENTE_PAGO, SENADO, PAGADO_DISPONIBLE,
    PENDIENTE_SENA, CONFIRMADO, EN_PRODUCCION, TERMINADO, ENTREGADO, CANCELADO
}

public enum FormaEntrega { RETIRO, ENVIO, DIGITAL }

public enum MetodoPago { MERCADO_PAGO, EFECTIVO }

public enum TipoPago { SENA_50, TOTAL_100, SALDO_RESTANTE }
```

### 2.2. Entidades & Repositorios
* **`DetallePedidoArchivo`** (`@Table(name = "detalle_pedido_archivos")`): `id (Long)`, `pedidoItem (@ManyToOne)`, `cara (CaraDiseno)`, `storageKey (String UK)`, `nombreOriginal`, `contentType`, `tamanoBytes (Long)`.
* **`Pedido.java`** (campos aditivos v3.1): `codigo (String UK)`, `canal (CanalPedido)`, `estadoV3 (EstadoPedidoV3)`, `totalDecimal (BigDecimal)`, `costoTotal (BigDecimal)`, `gananciaEstimada (BigDecimal)`, `montoPagado (BigDecimal)`, `saldoPendiente (BigDecimal)`, `requiereReposicion (boolean)`, `stockDescontado (boolean)`, `mpPreferenceId (String)`, `fechaCreacion (LocalDateTime)`.
* **`PedidoItem.java`** (campos aditivos v3.1): `tarifaEstampadoId (Long)`, `insumoBaseId (Long)`, `tecnicaAplicada (TecnicaEstampado)`, `precioUnitarioAplicado (BigDecimal)`, `costoUnitarioAplicado (BigDecimal)`, `subtotalDecimal (BigDecimal)`.
* **`Pago.java`** (campos aditivos v3.1): `montoDecimal (BigDecimal)`, `tipoPago (TipoPago)`, `mpPaymentId (String UK)`, `registradoPorId (Long)`, `fechaHora (LocalDateTime)`.
* **`PedidoRepository.java`**: añadir `Optional<Pedido> findByCodigoForUpdate(String codigo)` (`@Lock(PESSIMISTIC_WRITE)`) y `Optional<Pedido> findByCodigo(String codigo)`.
* **`PagoRepository.java`**: añadir `boolean existsByMpPaymentId(String mpPaymentId)`.
* **`DetallePedidoArchivoRepository.java`**: nuevo `JpaRepository<DetallePedidoArchivo, Long>` con `List<DetallePedidoArchivo> findByPedidoItemId(int pedidoItemId)`.

### 2.3. DTOs (`com.analista.mzsublimaciones.Dto`)
```java
public record CheckoutArchivoRequest(
        CaraDiseno cara,
        String storageKey,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes
) {}

public record CheckoutProItemRequest(
        Integer productoId,
        Long tarifaEstampadoId,
        Long insumoBaseId,
        TecnicaEstampado tecnica,
        Integer cantidad,
        String talle,
        String color,
        String notasDiseno,
        List<CheckoutArchivoRequest> archivos
) {}

public record CheckoutProRequest(
        TipoPago tipoPago,
        FormaEntrega formaEntrega,
        String direccionEntrega,
        String notas,
        List<CheckoutProItemRequest> items
) {}

public record CheckoutProResponse(
        Integer pedidoId,
        String codigo,
        EstadoPedidoV3 estadoV3,
        BigDecimal total,
        BigDecimal montoACobrar,
        TipoPago tipoPago,
        String preferenceId,
        String initPoint
) {}

public record SaldoPreferenciaResponse(
        Integer pedidoId,
        String codigo,
        BigDecimal saldoPendiente,
        String preferenceId,
        String initPoint
) {}
```

### 2.4. Puertos MP, Servicios y Controladores
```java
public interface MercadoPagoCheckoutProClient {
    MpPreferenciaCreada crearPreferencia(MpPreferenciaRequest request);
    MpPagoDetalle consultarPago(String mpPaymentId);
}

public record MpPreferenciaRequest(
        Integer pedidoId,
        String codigoPedido,
        String titulo,
        BigDecimal monto,
        TipoPago tipoPago,
        String payerNombre,
        String payerEmail
) {}

public record MpPreferenciaCreada(String preferenceId, String initPoint) {}

public record MpPagoDetalle(
        String mpPaymentId,
        String status,
        String statusDetail,
        BigDecimal transactionAmount,
        String externalReference,
        Integer metadataPedidoId,
        TipoPago metadataTipoPago
) {}

// CheckoutProService
public CheckoutProResponse iniciarCheckoutWeb(CheckoutProRequest request, String usuarioEmail);
public SaldoPreferenciaResponse generarPreferenciaSaldoRestante(Integer pedidoId, String usuarioEmail);

// MercadoPagoWebhookService
public void procesarNotificacionPago(MpPagoDetalle pagoDetalle);
```

### 2.5. Tabla de Excepciones Tipadas (`ResponseStatusException`)
| Condición | HttpStatus | Mensaje exacto esperado |
| :--- | :---: | :--- |
| `tipoPago` nulo o `SALDO_RESTANTE` en checkout inicial | `400 BAD_REQUEST` | `En el checkout inicial debés elegir Seña 50% o Total 100%` |
| `ENVIO` sin `direccionEntrega` | `400 BAD_REQUEST` | `La dirección de envío es obligatoria` |
| Archivo fuera de `private/disenos-clientes/` o traversal | `400 BAD_REQUEST` | `Clave de archivo de diseño inválida para checkout` |
| Ítem `Frente + espalda` con archivos incompletos | `400 BAD_REQUEST` | `La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos` |
| Saldo restante sobre pedido ajeno | `403 FORBIDDEN` | `No tenés permiso para operar sobre este pedido` |
| Pedido inexistente | `404 NOT_FOUND` | `Pedido no encontrado` |
| Saldo restante sobre pedido saldado, cancelado o sin seña inicial | `409 CONFLICT` | `El pedido ya se encuentra saldado al 100%` / `No se puede generar preferencia de saldo sobre un pedido cancelado o sin pago inicial` |
| Webhook secret vacío | `503 SERVICE_UNAVAILABLE` | `El webhook todavía no está configurado.` |
| Firma HMAC inválida, expirada o faltante | `401 UNAUTHORIZED` | `Firma de notificación inválida.` |

---

## 3. Matriz de Trazabilidad ATDD $\rightarrow$ Tests AAA (JUnit 5)

| Criterio / Bloque | Escenario Gherkin | Clase de Test AAA |
| :--- | :--- | :--- |
| `CA-02`, `RN-01`, `RN-02` | Checkout físico, digital y mixto `SENA_50`/`TOTAL_100`, validaciones y sin descuento stock | `CheckoutProServiceTest` |
| `CA-03`, `RN-02` | Preferencia saldo restante propietario (`200`), anti-IDOR (`403`) y saldado (`409`) | `CheckoutProServiceTest` |
| `CA-05`, `CA-06`, `RN-03`, `RN-04` | Idempotencia `mp_payment_id`, transiciones `50%`/`100%`, stock negativo `"A Producir"` y desbloqueo digital | `MercadoPagoWebhookServiceTest` |
| `CA-04`, `RNF03` | HMAC-SHA256 válido/inválido/expirado (`401`/`503`), payload JSON vs query param, `pending`/`rejected` | `MercadoPagoWebhookControllerTest` |
| `CA-02`, `CA-03`, `RNF01` | RBAC `/api/publico/checkout/mercadopago` y `/api/cliente/pedidos/{id}/saldo-preferencia` | `SecurityAccessTest` |
| `CA-07` | Integridad `CartStorageQuotaTest` y `ViewRenderingTest` (`node --check`) | `CartStorageQuotaTest`, `ViewRenderingTest` |
