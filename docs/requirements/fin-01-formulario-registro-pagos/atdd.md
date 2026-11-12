# Especificación ATDD y Contratos de Prueba — [FIN-01]

**Módulo:** Registro Manual de Pagos  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`  

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [FIN-01] Formulario de Registro de Pagos Manuales
  Como Cajero de MZ Sublimaciones
  Quiero registrar cobros parciales de seña o cancelaciones totales en efectivo o transferencia
  Para mantener al día los saldos contables y habilitar el avance operativo de los pedidos

  Antecedentes:
    Dado que existe en el sistema un pedido identificado con el ID "101"
    Y el monto total presupuestado del pedido es de 10000.00 pesos
    Y el cliente asociado es "Juan Pérez"
    Y el pedido inicia con un saldo restante de 10000.00 pesos
    Y el estado financiero inicial es "Pendiente de pago"
    Y el estado operativo inicial es "pendiente"
    Y la bandera "pagado" es falso

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @seña @efectivo @taller
  Escenario: Registro exitoso de seña del 50% en efectivo en el taller
    Dado que el cajero accede al formulario de cobro para el pedido "101"
    Cuando registra un pago con los siguientes datos:
      | Campo              | Valor    |
      | Pedido ID          | 101      |
      | Monto              | 5000.00  |
      | Método de pago     | Efectivo |
      | Canal de recepción | Taller   |
    Entonces el sistema debe guardar el pago satisfactoriamente
    Y el saldo restante del pedido "101" debe actualizarse a 5000.00 pesos
    Y el estado financiero del pedido debe cambiar a "Señado"
    Y el pedido debe quedar habilitado para pasar a estado de producción
    Y la bandera "pagado" del pedido debe permanecer en falso

  @happy-path @saldo-total @transferencia @whatsapp
  Escenario: Cancelación total del saldo restante por transferencia informada por WhatsApp
    Dado que el pedido "101" posee una seña previa registrada de 5000.00 pesos
    Y su saldo restante actual es de 5000.00 pesos
    Y su estado financiero es "Señado"
    Cuando el cajero registra el pago final con los siguientes datos:
      | Campo                  | Valor           |
      | Pedido ID              | 101             |
      | Monto                  | 5000.00         |
      | Método de pago         | Transferencia   |
      | Canal de recepción     | WhatsApp        |
      | Referencia comprobante | TRANSF-89472190 |
    Entonces el sistema debe registrar el comprobante bancario "TRANSF-89472190"
    Y el saldo restante del pedido "101" debe calcularse automáticamente en 0.00 pesos
    Y el estado financiero del pedido debe actualizarse a "Pagado"
    Y la bandera "pagado" del pedido debe actualizarse a verdadero

  # ============================================================================
  # CASOS DE BORDE Y REGLAS DE NEGOCIO (EDGE CASES)
  # ============================================================================

  @edge-case @regla-negocio @seña-minima
  Esquema del escenario: Rechazo de pago inicial de seña inferior al 50% del pedido
    Dado que el pedido "101" no registra ningún pago previo y su monto total es 10000.00 pesos
    Cuando el cajero intenta registrar un pago de seña por un monto de <monto_seña> con método "<metodo>"
    Entonces el sistema debe lanzar una excepción de validación con el mensaje "La seña inicial no puede ser inferior al 50% del total del pedido"
    Y no debe persistirse ningún pago en la base de datos
    Y el saldo restante del pedido debe permanecer en 10000.00 pesos
    Y el estado financiero debe mantenerse en "Pendiente de pago"

    Ejemplos:
      | monto_seña | metodo        |
      | 1000.00    | Efectivo      |
      | 2500.00    | Transferencia |
      | 4999.99    | Efectivo      |

  @edge-case @regla-negocio @sobrepago
  Esquema del escenario: Prevención de cobros que excedan el saldo restante del pedido
    Dado que el pedido "101" tiene un saldo restante actual de <saldo_actual> pesos
    Cuando el cajero intenta registrar un pago por un monto de <monto_pago> con método "<metodo>"
    Entonces el sistema debe bloquear la transacción indicando "El monto ingresado excede el saldo restante del pedido"
    Y el saldo restante del pedido debe conservarse intacto en <saldo_actual> pesos
    Y no debe generarse ningún registro de pago asociado

    Ejemplos:
      | saldo_actual | monto_pago | metodo        |
      | 10000.00     | 10000.01   | Efectivo      |
      | 5000.00      | 5000.50    | Transferencia |
      | 5000.00      | 8000.00    | Efectivo      |

  @edge-case @validacion @montos-invalidos
  Esquema del escenario: Rechazo de montos menores o iguales a cero
    Cuando el cajero envía la solicitud de cobro con un monto de <monto_invalido>
    Entonces el sistema debe rechazar la operación indicando "El monto del pago debe ser mayor a cero"
    Y no debe realizarse ninguna consulta de bloqueo sobre el pedido

    Ejemplos:
      | monto_invalido |
      | 0.00           |
      | -1.00          |
      | -5000.00       |

  @edge-case @validacion @campos-obligatorios
  Esquema del escenario: Validación estricta de campos obligatorios en el formulario
    Cuando el cajero envía la solicitud omitiendo el campo obligatorio "<campo_omitido>"
    Entonces el sistema debe responder con error de validación HTTP 400 y el mensaje "<mensaje_error>"

    Ejemplos:
      | campo_omitido | mensaje_error                           |
      | pedidoId      | El pedido asociado es obligatorio       |
      | monto         | El monto abonado es obligatorio         |
      | metodo        | Debe seleccionar un tipo de pago válido |

  @edge-case @validacion @transferencia @comprobante-requerido
  Escenario: Rechazo de pago por transferencia sin número de comprobante o referencia
    Cuando el cajero selecciona el método "Transferencia" pero el campo referencia está en blanco
    Entonces el sistema debe bloquear el registro indicando "El número de comprobante o referencia es obligatorio para transferencias"

  @edge-case @reversion @auditoria
  Escenario: Reversión automática de saldo y estado financiero al eliminar un pago erróneo
    Dado que un pedido finalizó con saldo 0.00 y estado "Pagado" tras dos pagos de 5000.00 cada uno
    Cuando el administrador elimina el segundo pago de 5000.00 pesos
    Entonces el sistema debe eliminar el registro del pago
    Y el saldo restante del pedido debe reajustarse a 5000.00 pesos
    Y el estado financiero del pedido debe retroceder a "Señado"
    Y la bandera "pagado" debe cambiar a falso
```

---

## 2. Contratos de Interfaz y Excepciones de Dominio

### 2.1. Contrato del DTO de Entrada (`RegistrarPagoRequest`)

```java
package com.analista.mzsublimaciones.Dto;

import java.time.LocalDate;

public class RegistrarPagoRequest {
    private Integer pedidoId;              // Obligatorio, > 0
    private Double monto;                  // Obligatorio, > 0.00
    private String metodo;                 // "Efectivo" | "Transferencia"
    private String canalRecepcion;         // "Taller" | "WhatsApp" (default: "Taller")
    private String referenciaComprobante;  // Obligatorio si metodo == "Transferencia"
    private String comprobante;            // Base64 Data URL (Opcional)
    private LocalDate fecha;               // Opcional (default: LocalDate.now())

    // Getters, Setters y Constructores
}
```

### 2.2. Contrato de Servicio Transaccional (`PagoService`)

```java
package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.RegistrarPagoRequest;
import com.analista.mzsublimaciones.Model.Pago;
import org.springframework.web.server.ResponseStatusException;

public interface PagoServiceContract {

    /**
     * Registra un pago manual sobre un pedido con bloqueo pesimista y actualización de saldos.
     *
     * @param request Datos del pago a procesar
     * @return Pago entidad persistida con ID generado
     * @throws ResponseStatusException HTTP 400 si falla alguna regla de negocio (RN-01 a RN-04, CA-02)
     * @throws ResponseStatusException HTTP 404 si el pedidoId no existe
     */
    Pago registrarPago(RegistrarPagoRequest request) throws ResponseStatusException;

    /**
     * Elimina un pago previamente asentado y revierte los saldos y estados contables del pedido.
     *
     * @param pagoId Identificador del pago a suprimir
     * @throws ResponseStatusException HTTP 404 si el pagoId no existe
     */
    void eliminarPago(int pagoId) throws ResponseStatusException;
}
```

### 2.3. Excepciones Tipadas de Dominio

| Condición Disparadora | Excepción HTTP Lanzada | Mensaje Exacto |
| :--- | :--- | :--- |
| `request.getPedidoId() == null` | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"El pedido asociado es obligatorio"` |
| `request.getMonto() == null` | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"El monto abonado es obligatorio"` |
| `request.getMonto() <= 0.0` | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"El monto del pago debe ser mayor a cero"` |
| `metodo` nulo o inválido | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"Debe seleccionar un tipo de pago válido"` |
| `Transferencia` sin referencia | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"El número de comprobante o referencia es obligatorio para transferencias"` |
| Primer pago < 50% de `total` | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"La seña inicial no puede ser inferior al 50% del total del pedido"` |
| `monto > saldoRestante` | `ResponseStatusException(HttpStatus.BAD_REQUEST)` | `"El monto ingresado excede el saldo restante del pedido"` |
| `pedidoId` inexistente | `ResponseStatusException(HttpStatus.NOT_FOUND)` | `"Pedido no encontrado"` |

---

## 3. Matriz de Trazabilidad ATDD (Criterios vs. Pruebas)

| Requisito / Regla | Escenario Gherkin | Método de Prueba (AAA Pattern) | Nivel de Prueba |
| :--- | :--- | :--- | :---: |
| **CA-01** Formulario rápido accesible | `Registro exitoso de seña...` | `shouldNavigateToCashFormWithPreloadedOrder_whenQuickActionClicked()` | Integración UI / Web |
| **CA-02** Campos obligatorios | `Validación estricta de campos obligatorios...` | `shouldThrowBadRequest_whenMandatoryFieldsMissing()` | Unitario / Controller |
| **CA-03** Descuento automático de saldo | `Registro exitoso de seña...` | `shouldDeductFromRemainingBalance_whenPaymentRegistered()` | Unitario (`PagoServiceTest`) |
| **CA-04** Saldo 0 -> "Pagado" | `Cancelación total del saldo...` | `shouldTransitionToPagado_whenRemainingBalanceBecomesZero()` | Unitario (`PagoServiceTest`) |
| **RN-01** Seña mínima 50% | `Rechazo de pago inicial de seña...` | `shouldRejectDeposit_whenAmountIsLessThanFiftyPercent()` | Unitario (`PagoServiceTest`) |
| **RN-02** Tope de saldo restante | `Prevención de cobros que excedan...` | `shouldRejectPayment_whenAmountExceedsRemainingBalance()` | Unitario (`PagoServiceTest`) |
| **RN-03** Monto > 0 | `Rechazo de montos menores o iguales a cero` | `shouldRejectPayment_whenAmountIsZeroOrNegative()` | Unitario (`PagoServiceTest`) |
| **RN-04** Comprobante en transferencia | `Rechazo de pago por transferencia...` | `shouldRejectTransferPayment_whenReferenceIsBlank()` | Unitario (`PagoServiceTest`) |
| **RN-05** Reversión al eliminar | `Reversión automática de saldo...` | `shouldRevertBalanceAndStatus_whenPaymentIsDeleted()` | Unitario (`PagoServiceTest`) |

---

## 4. Estándar de Estructura AAA para Casos de Prueba

Todos los métodos de prueba unitarios deben seguir estrictamente el patrón **AAA** delimitado por comentarios explícitos:

```java
@Test
@DisplayName("CA-03/CA-04: shouldTransitionToPagado_whenRemainingBalanceBecomesZero")
void shouldTransitionToPagado_whenRemainingBalanceBecomesZero() {
    // ARRANGE
    Pedido pedido = crearPedidoBase(101, 10000.00, 5000.00, Pedido.FINANCIERO_SENIADO, false);
    Pago pagoPrevio = new Pago(1, pedido.getCliente(), pedido, 5000.00, "Efectivo", "Taller", null, LocalDate.now(), null);

    when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
    when(pagoRepository.findByPedidoId(101)).thenReturn(List.of(pagoPrevio));
    when(pagoRepository.save(any(Pago.class))).thenAnswer(inv -> inv.getArgument(0));
    when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

    RegistrarPagoRequest request = new RegistrarPagoRequest();
    request.setPedidoId(101);
    request.setMonto(5000.00);
    request.setMetodo("Transferencia");
    request.setCanalRecepcion("WhatsApp");
    request.setReferenciaComprobante("TRANSF-89472190");

    // ACT
    Pago resultado = pagoService.registrarPago(request);

    // ASSERT
    assertNotNull(resultado);
    assertEquals("TRANSF-89472190", resultado.getReferenciaComprobante());
    assertEquals(0.00, pedido.getSaldoRestante());
    assertEquals(Pedido.FINANCIERO_PAGADO, pedido.getEstadoFinanciero());
    assertTrue(pedido.isPagado());
    assertTrue(pedido.isHabilitadoParaProduccion());

    verify(pagoRepository).save(any(Pago.class));
    verify(pedidoRepository).save(pedido);
}
```
