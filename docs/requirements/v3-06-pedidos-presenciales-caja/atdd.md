# Especificación ATDD y Contratos de Prueba — [M06] Pedidos Presenciales (Mostrador) & Caja de Saldos

**Módulo:** `M06` (`v3-06-pedidos-presenciales-caja`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M06] Pedidos Presenciales en Mostrador y Cobro de Saldos en Caja
  Como Operador de Mostrador/Caja (EMPLEADO o ADMIN) y Administrador de MZ Sublimaciones
  Quiero cargar pedidos presenciales con PricingEngineService y cobrar señas o saldos pendientes en Caja con PESSIMISTIC_WRITE
  Para asegurar trazabilidad contable BigDecimal, ocultamiento de costos al EMPLEADO, stock "A Producir" y desbloqueo de entregas/descargas al saldar el 100%

  # ============================================================================
  # BLOQUE A: PEDIDOS PRESENCIALES EN MOSTRADOR (PedidoPresencialService)
  # ============================================================================

  @happy-path @mostrador @fisico @sena50
  Escenario: Operador ADMIN registra pedido presencial físico con cliente nuevo, seña 50% en efectivo y stock suficiente
    Dado un operador autenticado con rol ADMIN ("admin@mz.com", id=1)
    Y 2 remeras Sublimación cotizadas en 30000.00 (costo 18000.00, ganancia 12000.00) vinculadas al InsumoBase id=80 con stockActual 10
    Cuando el ADMIN registra POST "/api/pedidos/presencial" con clienteNuevo "Lucía Gómez", metodoPago EFECTIVO y montoAbonado 15000.00
    Entonces el pedido se guarda con canal PRESENCIAL, estadoV3 CONFIRMADO, montoPagado 15000.00, saldoPendiente 15000.00, pagado falso y stockDescontado verdadero
    Y se guarda un Pago con metodo "EFECTIVO", tipoPago SENA_50, canalRecepcion "Mostrador" y registradoPorId 1
    Y InsumoBase id=80 pasa a stockActual 8 registrando MovimientoStock(VENTA, -2, 8, usuario=1)
    Y la respuesta visible para ADMIN incluye costoTotal 18000.00, gananciaEstimada 12000.00 y costoUnitarioAplicado

  @seguridad @rnf01 @mostrador @empleado
  Escenario: Operador EMPLEADO registra pedido presencial con descuento "A Producir" sin ver costos ni ganancias
    Dado un operador autenticado con rol EMPLEADO ("empleado@mz.com", id=2) y un cliente existente id=15
    Y 4 prendas vinculadas al InsumoBase id=80 con stockActual 1 (total 40000.00, costo 24000.00)
    Cuando el EMPLEADO registra pedido presencial abonando 25000.00 con MERCADO_PAGO
    Entonces InsumoBase id=80 pasa a stockActual -3 y Pedido.requiereReposicion resulta verdadero
    Y el DTO retornado para EMPLEADO devuelve costoTotal null, gananciaEstimada null y costoUnitarioAplicado null en cada ítem

  @happy-path @param @mostrador @digital
  Esquema del escenario: Pedido presencial Digital Puro con Seña >=50% vs Total 100%
    Dado un operador EMPLEADO y un carrito de 1 DIGITAL_PACK con total 10000.00
    Cuando registra pedido presencial abonando <monto_abonado> en EFECTIVO
    Entonces estadoV3 resulta <estado_esperado>, saldoPendiente es <saldo_esperado>, pagado es <pagado_esperado> y descargaHabilitada es <descarga_esperada>
    Y no se invoca InsumoBaseRepository ni MovimientoStockRepository

    Ejemplos:
      | monto_abonado | estado_esperado   | saldo_esperado | pagado_esperado | descarga_esperada |
      | 5000.00       | SENADO            | 5000.00        | false           | false             |
      | 10000.00      | PAGADO_DISPONIBLE | 0.00           | true            | true              |

  @edge-case @param @mostrador @validacion
  Esquema del escenario: Validaciones de rechazo en PedidoPresencialService
    Cuando un operador intenta registrar un pedido presencial inválido con caso "<caso>"
    Entonces el servicio lanza ResponseStatusException con HTTP <status> y mensaje "<mensaje>"

    Ejemplos:
      | caso                                | status          | mensaje                                                                |
      | sin clienteId ni clienteNuevo       | 400 BAD_REQUEST | Debés seleccionar un cliente existente o cargar los datos del cliente  |
      | metodoPago nulo                     | 400 BAD_REQUEST | Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)   |
      | monto abonado menor al 50%          | 400 BAD_REQUEST | La seña inicial mínima en mostrador es del 50% del total del pedido    |
      | monto abonado mayor al total        | 400 BAD_REQUEST | El monto abonado no puede superar el total del pedido                  |
      | envío sin dirección                 | 400 BAD_REQUEST | La dirección de envío es obligatoria                                   |
      | storageKey privado inválido         | 400 BAD_REQUEST | Clave de archivo de diseño inválida para mostrador                     |

  # ============================================================================
  # BLOQUE B: CAJA DE SALDOS (CajaSaldoService)
  # ============================================================================

  @happy-path @caja @digital
  Escenario: Cobrar saldo restante de pedido Digital Puro SENADO en Caja lo pasa a PAGADO_DISPONIBLE y habilita descargas
    Dado un Pedido id=300 digital puro en estado SENADO con total 10000.00, montoPagado 5000.00, saldoPendiente 5000.00 y descargaHabilitada false
    Cuando el operador EMPLEADO ("cajero@mz.com", id=5) registra cobro en Caja por 5000.00 en EFECTIVO
    Entonces se adquiere findByIdForUpdate(300)
    Y se guarda Pago con canalRecepcion "Caja", tipoPago SALDO_RESTANTE y registradoPorId 5
    Y Pedido queda con estadoV3 PAGADO_DISPONIBLE, saldoPendiente 0.00, pagado true y descargaHabilitada true en sus packs
    Y CobroSaldoResponse informa habilitadoParaEntrega true y descargasHabilitadas true

  @happy-path @caja @fisico @mixto
  Escenario: Cobrar saldo restante de pedido Mixto en estado TERMINADO preserva estado operativo, NO re-descuenta stock y desbloquea pack digital
    Dado un Pedido id=301 mixto en estado TERMINADO con stockDescontado true, total 30000.00, montoPagado 15000.00 y saldoPendiente 15000.00
    Cuando el operador ADMIN cobra 15000.00 por MERCADO_PAGO con referencia "POS-991"
    Entonces Pedido conserva estadoV3 TERMINADO, pasa a saldoPendiente 0.00, pagado true y habilitadoParaEntrega true
    Y el item DIGITAL_PACK pasa a descargaHabilitada true mientras InsumoBase NO vuelve a descontarse

  @edge-case @param @caja @validacion
  Esquema del escenario: Validaciones de rechazo en CajaSaldoService
    Cuando un operador intenta registrar un cobro en Caja en condición "<escenario>"
    Entonces el servicio lanza ResponseStatusException con HTTP <status> y mensaje "<mensaje>"

    Ejemplos:
      | escenario                         | status          | mensaje                                                                     |
      | pedido inexistente                | 404 NOT_FOUND   | Pedido no encontrado                                                        |
      | pedido cancelado                  | 409 CONFLICT    | No se pueden registrar cobros sobre un pedido cancelado                     |
      | pedido ya saldado (saldo 0.00)    | 409 CONFLICT    | El pedido ya se encuentra saldado al 100%                                   |
      | monto <= 0                        | 400 BAD_REQUEST | El monto a cobrar debe ser mayor a cero                                     |
      | monto superior a saldoPendiente   | 400 BAD_REQUEST | El monto ingresado supera el saldo pendiente del pedido                     |
      | primer pago sobre impago < 50%    | 400 BAD_REQUEST | El pago inicial mínimo debe cubrir al menos el 50% del total del pedido     |

  # ============================================================================
  # BLOQUE C: MATRIZ RBAC Y RESUMEN DE CAJA
  # ============================================================================

  @seguridad @rbac @m06
  Escenario: Matriz de autorización RBAC en Mostrador y Caja M06
    Cuando se invocan los endpoints de M06:
      | Endpoint                              | Anónimo | CLIENTE | EMPLEADO | ADMIN |
      | POST /api/pedidos/presencial          | 401     | 403     | 201/400  | 201/400 |
      | POST /api/pagos/caja/saldo            | 401     | 403     | 200/400  | 200/400 |
      | GET  /api/pagos/caja/pedido/999999    | 401     | 403     | 404      | 404     |
```

---

## 2. Contratos de Interfaz Java y Excepciones

### 2.1. DTOs (`com.analista.mzsublimaciones.Dto`)
```java
public record ClienteMostradorRequest(
        String nombre,
        String apellido,
        String telefono,
        String email,
        String direccion
) {}

public record PedidoPresencialRequest(
        Integer clienteId,
        ClienteMostradorRequest clienteNuevo,
        FormaEntrega formaEntrega,
        String direccionEntrega,
        String notas,
        MetodoPago metodoPago,
        BigDecimal montoAbonado,
        String referenciaComprobante,
        List<CheckoutProItemRequest> items
) {}

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoOperativoItemDto(
        Integer itemId,
        Integer productoId,
        String nombreProducto,
        TecnicaEstampado tecnicaAplicada,
        String talle,
        String color,
        int cantidad,
        BigDecimal precioUnitarioAplicado,
        BigDecimal costoUnitarioAplicado,
        BigDecimal subtotal,
        boolean descargaHabilitada
) {}

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PedidoOperativoResponse(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        Integer clienteId,
        String clienteNombre,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean requiereReposicion,
        boolean stockDescontado,
        Long registradoPorId,
        List<PedidoOperativoItemDto> items
) {}

public record CobrarSaldoCajaRequest(
        Integer pedidoId,
        BigDecimal monto,
        MetodoPago metodo,
        String referenciaComprobante
) {}

public record CobroSaldoResponse(
        Integer pagoId,
        Integer pedidoId,
        String codigoPedido,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        BigDecimal total,
        BigDecimal montoCobrado,
        BigDecimal montoPagadoAcumulado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean descargasHabilitadas,
        boolean habilitadoParaEntrega,
        MetodoPago metodo,
        TipoPago tipoPago,
        Long registradoPorId,
        String registradoPorNombre,
        String referenciaComprobante,
        LocalDateTime fechaHora
) {}

public record PagoCajaItemDto(
        Integer pagoId,
        BigDecimal monto,
        String metodo,
        TipoPago tipoPago,
        String canalRecepcion,
        String referenciaComprobante,
        Long registradoPorId,
        LocalDateTime fechaHora
) {}

public record ResumenCajaPedidoResponse(
        Integer pedidoId,
        String codigoPedido,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        BigDecimal total,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        List<PagoCajaItemDto> pagos
) {}
```

### 2.2. Servicios y Controladores (`Service/` y `Controller/`)
```java
// PedidoPresencialService
// Constructor: (PricingEngineService, UsuarioRepository, ClienteRepository, PedidoRepository,
//               DetallePedidoArchivoRepository, PagoRepository, ProductoRepository,
//               InsumoBaseRepository, MovimientoStockRepository)
public PedidoOperativoResponse registrarPedidoPresencial(PedidoPresencialRequest request, String operadorEmail);

// CajaSaldoService
// Constructor: (PedidoRepository, PagoRepository, ProductoRepository, InsumoBaseRepository,
//               MovimientoStockRepository, UsuarioRepository)
public CobroSaldoResponse registrarCobroSaldo(CobrarSaldoCajaRequest request, String operadorEmail);
public ResumenCajaPedidoResponse obtenerResumenCajaPedido(Integer pedidoId);

// MostradorPedidoController (@RestController)
// POST /api/pedidos/presencial -> 201 CREATED (PedidoOperativoResponse)

// CajaSaldoController (@RestController, @RequestMapping("/api/pagos/caja"))
// POST /api/pagos/caja/saldo -> 200 OK (CobroSaldoResponse)
// GET /api/pagos/caja/pedido/{pedidoId} -> 200 OK (ResumenCajaPedidoResponse)
```

### 2.3. Tabla de Excepciones Tipadas (`ResponseStatusException`)
| Condición | HttpStatus | Mensaje exacto esperado |
| :--- | :---: | :--- |
| Falta `clienteId` y `clienteNuevo` (o sin nombre) | `400 BAD_REQUEST` | `Debés seleccionar un cliente existente o cargar los datos del cliente` |
| `metodoPago` / `metodo` nulo o inválido | `400 BAD_REQUEST` | `Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)` |
| `montoAbonado < 50%` en alta presencial | `400 BAD_REQUEST` | `La seña inicial mínima en mostrador es del 50% del total del pedido` |
| `montoAbonado > total` en alta presencial | `400 BAD_REQUEST` | `El monto abonado no puede superar el total del pedido` |
| `formaEntrega == ENVIO` sin dirección | `400 BAD_REQUEST` | `La dirección de envío es obligatoria` |
| `storageKey` fuera de `private/disenos-clientes/` | `400 BAD_REQUEST` | `Clave de archivo de diseño inválida para mostrador` |
| Estampa doble cara con archivos parciales | `400 BAD_REQUEST` | `La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos` |
| Cobro Caja con `monto <= 0` o nulo | `400 BAD_REQUEST` | `El monto a cobrar debe ser mayor a cero` |
| Cobro Caja con `monto > saldoPendiente` | `400 BAD_REQUEST` | `El monto ingresado supera el saldo pendiente del pedido` |
| Primer cobro Caja sobre impago `< 50%` | `400 BAD_REQUEST` | `El pago inicial mínimo debe cubrir al menos el 50% del total del pedido` |
| `clienteId` o `pedidoId` inexistente | `404 NOT_FOUND` | `Cliente no encontrado` / `Pedido no encontrado` |
| Pedido cancelado al intentar cobrar en Caja | `409 CONFLICT` | `No se pueden registrar cobros sobre un pedido cancelado` |
| Pedido ya saldado (`saldo == 0.00`) en Caja | `409 CONFLICT` | `El pedido ya se encuentra saldado al 100%` |

---

## 3. Matriz de Trazabilidad ATDD $\rightarrow$ Tests AAA (JUnit 5)

| Criterio / Bloque | Escenario Gherkin | Clase de Test AAA |
| :--- | :--- | :--- |
| `CA-01`–`CA-04`, `RN-01`–`RN-05` | Alta presencial física/digital/mixta, stock negativo, ocultamiento costos `EMPLEADO` vs `ADMIN` | `PedidoPresencialServiceTest` |
| `CA-05`–`CA-07`, `RN-01`–`RN-06` | Cobro saldo con `PESSIMISTIC_WRITE`, desbloqueo digital, sin doble descuento, validaciones y resumen | `CajaSaldoServiceTest` |
| `CA-01`, `CA-04`, `CA-05`, `CA-07` | Serialización JSON `@JsonInclude(NON_NULL)` para `EMPLEADO` vs `ADMIN`, HTTP `201`/`200`/`400`/`409` | `MostradorYCajaControllerTest` |
| `CA-07`, `RNF01` | RBAC `/api/pedidos/presencial` y `/api/pagos/caja/**` (`401`/`403`/acceso por cookie y mock user) | `SecurityAccessTest` |
