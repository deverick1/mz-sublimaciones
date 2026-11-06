# [FIN-01] Formulario de Registro de Pagos - Especificación BDD / ATDD

## 1. Ficha del Requerimiento y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **Origen** | Trello - Tablero: *MZ Sublimaciones* |
| **Tarjeta** | `[FIN-01] Formulario de Registro de Pagos` |
| **ID Trello** | `6a2b103ec0d20637aff2bb83` |
| **Lista** | Backlog |
| **Etiqueta** | `Bajo` (Verde) |
| **Enlace** | [Tarjeta Trello](https://trello.com/c/OWkaPIFw) |
| **Rol Funcional** | Cajero / Administrador |
| **Metodología** | BDD / ATDD (Acceptance Test-Driven Development) |
| **Estado** | Especificación de Aceptación para Revisión |

---

## 2. Historia de Usuario Original

> **Como** Cajero,  
> **necesito** registrar manualmente cuando un cliente abona la seña del 50% o el saldo restante (ya sea en efectivo en el taller o por una transferencia que avisó por WhatsApp),  
> **para** mantener las cuentas del pedido al día.

---

## 3. Criterios de Aprobación (Checklist Trello)

1. **CA-01:** Crear un formulario rápido accesible desde el detalle del pedido o desde un módulo de caja.
2. **CA-02:** Campos obligatorios: *Pedido asociado*, *Monto abonado*, *Tipo de pago (Efectivo / Transferencia)*.
3. **CA-03:** Al guardar el pago, el sistema debe restar automáticamente ese monto del *"Saldo restante"* del pedido.
4. **CA-04:** Si el saldo restante llega a 0, el estado financiero del pedido debe cambiar automáticamente a *"Pagado"*.

### Reglas de Negocio Derivadas (Casos Borde y Validación)
- **RN-01 (Monto de Seña Mínima):** La seña mínima para dar inicio al procesamiento de un pedido nuevo debe ser igual o superior al 50% del monto total. Señas menores deben ser rechazadas.
- **RN-02 (Límite Máximo de Pago):** Ningún pago puede exceder el saldo restante actual del pedido.
- **RN-03 (Monto Positivo):** Todo pago registrado debe ser estrictamente mayor a 0.00.
- **RN-04 (Comprobante en Transferencias):** Cuando el tipo de pago sea "Transferencia", el campo de número de comprobante o referencia bancaria es obligatorio para auditoría.

---

## 4. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [FIN-01] Registro manual de pagos para pedidos de clientes
  Como Cajero de MZ Sublimaciones
  Quiero registrar pagos manuales de seña o saldo restante en efectivo o transferencia
  Para mantener actualizado el saldo contable y el estado financiero de cada pedido

  Antecedentes:
    Dado que existe un pedido con identificador "PED-101" para el cliente "Juan Pérez"
    Y el monto total presupuestado del pedido es de 10000.00 pesos
    Y el saldo restante actual del pedido es de 10000.00 pesos
    Y el estado financiero del pedido es "Pendiente de pago"
    Y el estado operativo del pedido es "pendiente"

  # ============================================================================
  # CAMINOS FELICES (HAPPY PATHS)
  # ============================================================================

  @happy-path @seña @efectivo
  Escenario: Registro exitoso de la seña del 50% en efectivo en el taller
    Dado que el cajero accede al formulario de registro rápido de pagos desde el detalle del pedido "PED-101"
    Cuando ingresa los siguientes datos en el formulario:
      | Campo              | Valor    |
      | Pedido asociado    | PED-101  |
      | Monto abonado      | 5000.00  |
      | Tipo de pago       | Efectivo |
      | Canal de recepción | Taller   |
    Y confirma el registro del pago
    Entonces el sistema debe registrar el comprobante de pago exitosamente
    Y el saldo restante del pedido "PED-101" debe actualizarse a 5000.00 pesos
    Y el estado financiero del pedido debe cambiar a "Señado"
    Y el estado operativo del pedido debe quedar habilitado para "produccion"
    Y la bandera "pagado" del pedido debe mantenerse en falso

  @happy-path @cancelacion @transferencia @whatsapp
  Escenario: Cancelación total del saldo restante por transferencia informada por WhatsApp
    Dado que el pedido "PED-101" cuenta con un pago de seña previo de 5000.00 pesos
    Y su saldo restante actual es de 5000.00 pesos
    Y su estado financiero actual es "Señado"
    Cuando el cajero accede al formulario de registro rápido de pagos
    Y registra el pago con los siguientes datos:
      | Campo               | Valor            |
      | Pedido asociado     | PED-101          |
      | Monto abonado       | 5000.00          |
      | Tipo de pago        | Transferencia    |
      | Canal de recepción  | WhatsApp         |
      | Nro de comprobante  | TRANSF-89472190  |
    Y confirma el registro del pago
    Entonces el sistema debe registrar el comprobante con la referencia "TRANSF-89472190"
    Y el saldo restante del pedido "PED-101" debe calcularse automáticamente en 0.00 pesos
    Y el estado financiero del pedido debe cambiar automáticamente a "Pagado"
    Y la bandera "pagado" del pedido debe actualizarse a verdadero

  # ============================================================================
  # REGLAS DE NEGOCIO Y CASOS DE BORDE (EDGE CASES)
  # ============================================================================

  @edge-case @validacion @regla-seña
  Esquema del escenario: Rechazo de pago de seña inicial cuando es inferior al 50% del total
    Dado que el pedido "PED-101" no registra pagos previos y requiere una seña mínima de 5000.00 pesos
    Cuando el cajero intenta registrar un pago de seña por un monto de <monto_seña> con tipo de pago "<tipo_pago>"
    Entonces el sistema debe rechazar la operación mostrando el mensaje "<mensaje_error>"
    Y el saldo restante del pedido debe mantenerse inalterado en 10000.00 pesos
    Y el estado financiero del pedido debe permanecer como "Pendiente de pago"

    Ejemplos:
      | monto_seña | tipo_pago     | mensaje_error                                                      |
      | 1000.00    | Efectivo      | La seña inicial no puede ser inferior al 50% del total del pedido  |
      | 2500.00    | Transferencia | La seña inicial no puede ser inferior al 50% del total del pedido  |
      | 4999.99    | Efectivo      | La seña inicial no puede ser inferior al 50% del total del pedido  |

  @edge-case @validacion @exceso-saldo
  Esquema del escenario: Prevención de pagos por montos que superen el saldo restante
    Dado que el pedido "PED-101" presenta un saldo restante de <saldo_actual> pesos
    Cuando el cajero intenta registrar un pago por un monto de <monto_pago> con tipo de pago "<tipo_pago>"
    Entonces el sistema debe impedir la transacción con la alerta "<mensaje_error>"
    Y no debe persistirse ningún movimiento de pago en el pedido "PED-101"
    Y el saldo restante del pedido debe conservarse en <saldo_actual> pesos

    Ejemplos:
      | saldo_actual | monto_pago | tipo_pago     | mensaje_error                                         |
      | 10000.00     | 10000.01   | Efectivo      | El monto ingresado excede el saldo restante del pedido |
      | 5000.00      | 5000.50    | Transferencia | El monto ingresado excede el saldo restante del pedido |
      | 5000.00      | 8000.00    | Efectivo      | El monto ingresado excede el saldo restante del pedido |

  @edge-case @validacion @montos-invalidos
  Esquema del escenario: Rechazo de registros con montos menores o iguales a cero
    Cuando el cajero ingresa un monto de pago inválido de <monto_invalido>
    Y envía el formulario de pago
    Entonces el sistema debe rechazar la solicitud indicando "<mensaje_error>"
    Y los valores contables del pedido "PED-101" no deben modificarse

    Ejemplos:
      | monto_invalido | mensaje_error                            |
      | 0.00           | El monto del pago debe ser mayor a cero  |
      | -1.00          | El monto del pago debe ser mayor a cero  |
      | -5000.00       | El monto del pago debe ser mayor a cero  |

  @edge-case @validacion @campos-obligatorios
  Esquema del escenario: Validación de campos obligatorios en el formulario de pago
    Cuando el cajero envía el formulario omitiendo el campo obligatorio "<campo_faltante>"
    Entonces el sistema debe impedir el guardado del pago
    Y debe señalar el campo "<campo_faltante>" con el mensaje de validación "<mensaje_validacion>"

    Ejemplos:
      | campo_faltante  | mensaje_validacion                       |
      | Pedido asociado | El pedido asociado es obligatorio        |
      | Monto abonado   | El monto abonado es obligatorio          |
      | Tipo de pago    | Debe seleccionar un tipo de pago válido  |

  @edge-case @validacion @transferencia @comprobante-requerido
  Escenario: Rechazo de pago por transferencia sin número de comprobante o referencia
    Cuando el cajero selecciona el tipo de pago "Transferencia"
    Y deja en blanco el campo de número de comprobante o referencia
    Y confirma el envío del formulario
    Entonces el sistema debe bloquear el registro del pago
    Y debe advertir que "El número de comprobante o referencia es obligatorio para transferencias"
```

---

## 5. Matriz de Cobertura de Criterios (ATDD Traceability)

| Criterio de Aceptación (Trello) | Escenarios Gherkin Asociados | Tipo de Prueba |
| :--- | :--- | :--- |
| **CA-01: Formulario rápido accesible** | `Registro exitoso de la seña del 50%...`, `Cancelación total del saldo restante...` | Funcional / Integración UI |
| **CA-02: Campos obligatorios** | `Validación de campos obligatorios en el formulario de pago`, `Rechazo de pago por transferencia sin comprobante` | Validación de Negocio / Frontend & Backend |
| **CA-03: Restar automáticamente de Saldo restante** | `Registro exitoso de la seña del 50%...`, `Cancelación total del saldo restante...` | Cálculo Contable / Servicio de Pagos |
| **CA-04: Saldo 0 -> Estado "Pagado"** | `Cancelación total del saldo restante por transferencia informada por WhatsApp` | Transición de Estados / Ciclo de Vida |
| **RN-01: Seña mínima 50%** | `Rechazo de pago de seña inicial cuando es inferior al 50% del total` | Validación de Regla de Negocio (Edge Case) |
| **RN-02: No exceder saldo** | `Prevención de pagos por montos que superen el saldo restante` | Integridad de Datos (Edge Case) |
| **RN-03: Monto > 0** | `Rechazo de registros con montos menores o iguales a cero` | Validación de Dominio (Boundary Value) |
