# Especificación ATDD y Contratos de Prueba — [M07] Gestión de Taller & Máquina de Estados Operativos

**Módulo:** `M07` (`v3-07-gestion-taller-maquina-estados`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M07] Gestión de Taller, Alerta "A Producir" y Máquina de Estados Operativos
  Como Operador de Taller (EMPLEADO o ADMIN) de MZ Sublimaciones
  Quiero consultar la cola de taller con alertas "A Producir", descargar archivos FRENTE/ESPALDA y operar transiciones seguras de estado y cancelación
  Para controlar la producción sin entregas impagas, mantener el inventario exacto y ocultar costos internos al EMPLEADO

  # ============================================================================
  # BLOQUE A: COLA DE TALLER Y DETALLE CON ARCHIVOS PRIVADOS (RNF01)
  # ============================================================================

  @happy-path @taller @cola
  Escenario: Cola de taller filtrable destaca pedidos "A Producir" sin exponer costos ni ganancias
    Dado pedidos en base en estados CONFIRMADO (requiereReposicion=true, canal=WEB) y EN_PRODUCCION (requiereReposicion=false, canal=PRESENCIAL)
    Cuando el operador consulta GET "/api/pedidos/taller?requiereReposicion=true"
    Entonces retorna 200 OK únicamente con los pedidos en alerta "A Producir" sin campos costoTotal ni gananciaEstimada

  @seguridad @rnf01 @taller @archivos
  Escenario: Detalle de pedido en taller expone archivos FRENTE/ESPALDA y oculta costos al EMPLEADO vs ADMIN
    Dado un Pedido id=600 con un ítem Sublimación doble cara adjuntando archivos "FRENTE" y "ESPALDA"
    Cuando consulta un EMPLEADO GET "/api/pedidos/taller/600"
    Entonces el JSON incluye ambos TallerArchivoDto con URL "/api/pedidos/disenos/privado?storageKey=..."
    Y omite costoTotal, gananciaEstimada y costoUnitarioAplicado
    Cuando consulta un ADMIN GET "/api/pedidos/taller/600"
    Entonces el JSON sí incluye costoTotal, gananciaEstimada y costoUnitarioAplicado

  # ============================================================================
  # BLOQUE B: MÁQUINA DE ESTADOS SECUENCIAL Y BLOQUEO DE ENTREGA (RF09, RF10)
  # ============================================================================

  @happy-path @taller @estados
  Escenario: Flujo completo CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO con saldo 0.00
    Dado un Pedido id=601 físico en estado CONFIRMADO con montoPagado 30000.00 y saldoPendiente 0.00 (pagado=true)
    Cuando el operador avanza a EN_PRODUCCION
    Entonces estadoV3 pasa a EN_PRODUCCION, estado legacy pasa a "produccion" y se registra fechaInicioProduccion
    Cuando avanza a TERMINADO
    Entonces estadoV3 pasa a TERMINADO y estado legacy pasa a "terminado"
    Cuando avanza a ENTREGADO
    Entonces estadoV3 pasa a ENTREGADO y estado legacy pasa a "entregado"

  @bloqueo @rf10 @saldo
  Escenario: Bloquea con 409 CONFLICT el paso TERMINADO -> ENTREGADO si saldoPendiente > 0.00
    Dado un Pedido id=602 en estado TERMINADO con total 30000.00, montoPagado 15000.00, saldoPendiente 15000.00 y pagado=false
    Cuando el operador solicita cambiar estado a ENTREGADO
    Entonces el servicio lanza ResponseStatusException 409 CONFLICT con mensaje "No se puede marcar como ENTREGADO un pedido con saldo pendiente"
    Y el pedido conserva estadoV3 TERMINADO

  @edge-case @param @taller @transiciones-invalidas
  Esquema del escenario: Rechaza saltos o retrocesos inválidos en la máquina de estados con 409 CONFLICT
    Dado un Pedido en estado actual <estado_actual> con saldoPendiente 0.00 y pagado true
    Cuando solicita avanzar a <estado_destino>
    Entonces el servicio lanza ResponseStatusException 409 CONFLICT con mensaje "Transición de estado de taller no permitida"

    Ejemplos:
      | estado_actual  | estado_destino |
      | PENDIENTE_SENA | EN_PRODUCCION  |
      | CONFIRMADO     | TERMINADO      |
      | CONFIRMADO     | ENTREGADO      |
      | EN_PRODUCCION  | CONFIRMADO     |
      | EN_PRODUCCION  | ENTREGADO      |
      | TERMINADO      | EN_PRODUCCION  |
      | ENTREGADO      | TERMINADO      |
      | CANCELADO      | CONFIRMADO     |

  # ============================================================================
  # BLOQUE C: CANCELACIÓN Y RESTITUCIÓN DE INVENTARIO (RF11)
  # ============================================================================

  @happy-path @cancelacion @stock
  Escenario: Cancelar pedido CONFIRMADO o EN_PRODUCCION restituye InsumoBase y registra MovimientoStock CANCELACION
    Dado un Pedido id=603 mixto en EN_PRODUCCION con stockDescontado=true, requiereReposicion=true, 4 remeras vinculadas a InsumoBase id=80 (stockActual=-3) y 1 pack digital
    Cuando el operador EMPLEADO ("taller@mz.com", id=7) cancela el pedido con motivo "Cliente desistió"
    Entonces InsumoBase id=80 vuelve a stockActual 1
    Y se guarda MovimientoStock(CANCELACION, cantidadDelta=+4, stockResultante=1, pedidoId=603, usuario=7)
    Y Pedido queda en CANCELADO con stockDescontado=false, requiereReposicion=false y descargaHabilitada=false

  @happy-path @cancelacion @sin-stock
  Escenario: Cancelar pedido en PENDIENTE_SENA o SENADO marca CANCELADO sin tocar InsumoBase
    Dado un Pedido id=604 en SENADO con stockDescontado=false
    Cuando se cancela el pedido
    Entonces pasa a CANCELADO sin invocar InsumoBaseRepository ni MovimientoStockRepository

  @edge-case @param @cancelacion @prohibido
  Esquema del escenario: Rechaza cancelación en estados finales o digitales saldados con 409 CONFLICT
    Dado un Pedido en estado <estado_prohibido>
    Cuando solicita cancelar el pedido
    Entonces lanza ResponseStatusException 409 CONFLICT con mensaje "No se puede cancelar un pedido terminado, entregado, digital pagado o ya cancelado"

    Ejemplos:
      | estado_prohibido  |
      | TERMINADO         |
      | ENTREGADO         |
      | PAGADO_DISPONIBLE |
      | CANCELADO         |

  # ============================================================================
  # BLOQUE D: MATRIZ RBAC
  # ============================================================================

  @seguridad @rbac @m07
  Escenario: Matriz de autorización RBAC en endpoints de Taller M07
    Cuando se invocan los endpoints de taller M07:
      | Endpoint                              | Anónimo | CLIENTE | EMPLEADO | ADMIN |
      | GET  /api/pedidos/taller              | 401     | 403     | 200      | 200   |
      | GET  /api/pedidos/taller/999999       | 401     | 403     | 404      | 404   |
      | POST /api/pedidos/taller/999999/estado| 401     | 403     | 400      | 400   |
      | POST /api/pedidos/taller/999999/cancelar | 401  | 403     | 404      | 404   |
```

---

## 2. Contratos de Interfaz Java y Excepciones

### 2.1. DTOs (`com.analista.mzsublimaciones.Dto`)
```java
public record CambiarEstadoTallerRequest(
        EstadoPedidoV3 nuevoEstado,
        String motivo
) {}

public record CancelarPedidoTallerRequest(
        String motivo
) {}

public record TallerArchivoDto(
        Long archivoId,
        CaraDiseno cara,
        String nombreOriginal,
        String contentType,
        Long tamanoBytes,
        String storageKey,
        String descargaUrl
) {}

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TallerItemDetalleDto(
        Integer itemId,
        Integer productoId,
        String nombreProducto,
        TecnicaEstampado tecnicaAplicada,
        String talle,
        String color,
        int cantidad,
        String notasDiseno,
        BigDecimal precioUnitarioAplicado,
        BigDecimal costoUnitarioAplicado,
        BigDecimal subtotal,
        boolean descargaHabilitada,
        List<TallerArchivoDto> archivos
) {}

public record TallerPedidoResumenDto(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        String clienteNombre,
        String formaEntrega,
        BigDecimal total,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        boolean requiereReposicion,
        boolean stockDescontado,
        int cantidadItems,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicioProduccion
) {}

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TallerPedidoDetalleResponse(
        Integer pedidoId,
        String codigo,
        CanalPedido canal,
        EstadoPedidoV3 estadoV3,
        String estadoFinanciero,
        Integer clienteId,
        String clienteNombre,
        String formaEntrega,
        String direccionEntrega,
        String notas,
        BigDecimal total,
        BigDecimal costoTotal,
        BigDecimal gananciaEstimada,
        BigDecimal montoPagado,
        BigDecimal saldoPendiente,
        boolean pagado,
        boolean habilitadoParaEntrega,
        boolean requiereReposicion,
        boolean stockDescontado,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaInicioProduccion,
        List<TallerItemDetalleDto> items
) {}
```

### 2.2. Repositorio, Servicio y Controlador
```java
// PedidoRepository
List<Pedido> findColaTaller(EstadoPedidoV3 estadoV3, Boolean requiereReposicion, CanalPedido canal);

// TallerPedidoService
// Constructor: (PedidoRepository, DetallePedidoArchivoRepository, InsumoBaseRepository,
//               MovimientoStockRepository, UsuarioRepository)
public List<TallerPedidoResumenDto> listarColaTaller(EstadoPedidoV3 estadoV3, Boolean requiereReposicion, CanalPedido canal);
public TallerPedidoDetalleResponse obtenerDetalleTaller(Integer pedidoId, String operadorEmail);
public TallerPedidoDetalleResponse avanzarEstado(Integer pedidoId, CambiarEstadoTallerRequest request, String operadorEmail);
public TallerPedidoDetalleResponse cancelarPedido(Integer pedidoId, CancelarPedidoTallerRequest request, String operadorEmail);

// TallerPedidoController (@RestController, @RequestMapping("/api/pedidos/taller"))
// GET  /api/pedidos/taller?estado=&requiereReposicion=&canal= -> 200 OK
// GET  /api/pedidos/taller/{pedidoId}                        -> 200 OK
// POST /api/pedidos/taller/{pedidoId}/estado                 -> 200 OK
// POST /api/pedidos/taller/{pedidoId}/cancelar               -> 200 OK
```

### 2.3. Tabla de Excepciones Tipadas (`ResponseStatusException`)
| Condición | HttpStatus | Mensaje exacto esperado |
| :--- | :---: | :--- |
| `nuevoEstado` nulo al cambiar estado | `400 BAD_REQUEST` | `El nuevo estado de taller es obligatorio` |
| Pedido inexistente | `404 NOT_FOUND` | `Pedido no encontrado` |
| Pasar `TERMINADO -> ENTREGADO` con `saldoPendiente > 0.00` o `!pagado` | `409 CONFLICT` | `No se puede marcar como ENTREGADO un pedido con saldo pendiente` |
| Cualquier otro salto o retroceso inválido en máquina de estados | `409 CONFLICT` | `Transición de estado de taller no permitida` |
| Intentar cancelar pedido `TERMINADO`, `ENTREGADO`, `PAGADO_DISPONIBLE` o ya `CANCELADO` | `409 CONFLICT` | `No se puede cancelar un pedido terminado, entregado, digital pagado o ya cancelado` |

---

## 3. Matriz de Trazabilidad ATDD $\rightarrow$ Tests AAA (JUnit 5)

| Criterio / Bloque | Escenario Gherkin | Clase de Test AAA |
| :--- | :--- | :--- |
| `CA-01`–`CA-05`, `RN-01`–`RN-05` | Cola filtrable, detalle con archivos y visibilidad por rol, transiciones, bloqueo entrega por saldo, cancelación con restitución `InsumoBase` | `TallerPedidoServiceTest` |
| `CA-01`, `CA-02`, `CA-04`, `CA-05` | Serialización JSON `@JsonInclude(NON_NULL)` para `EMPLEADO` vs `ADMIN`, HTTP `200`/`400`/`409` en `/api/pedidos/taller/**` | `TallerPedidoControllerTest` |
| `CA-06`, `RNF01` | RBAC `/api/pedidos/taller/**` (`401` anónimo, `403` `CLIENTE`, acceso `EMPLEADO`/`ADMIN`) | `SecurityAccessTest` |
