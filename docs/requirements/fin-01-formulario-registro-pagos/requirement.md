# Requerimiento de Negocio — [FIN-01] Formulario de Registro de Pagos

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[FIN-01] Formulario de Registro de Pagos` |
| **ID Tarjeta** | `6a2b103ec0d20637aff2bb83` |
| **Lista Actual** | `Backlog` (`6a19de3a589d8aea921c0957`) |
| **Prioridad / Label** | `Bajo` (Verde) |
| **Enlace Trello** | [Ver en Trello](https://trello.com/c/OWkaPIFw) |
| **Roles Autorizados** | `CAJERO`, `ADMIN` |
| **Módulo Funcional** | Finanzas y Control de Caja |

---

## 2. Historia de Usuario Original

> **Como** Cajero de MZ Sublimaciones,  
> **necesito** registrar manualmente cuando un cliente abona la seña del 50% o el saldo restante (ya sea en efectivo en el taller o por una transferencia que avisó por WhatsApp),  
> **para** mantener las cuentas del pedido al día.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Crear un formulario rápido accesible desde el detalle del pedido o desde un módulo de caja.
2. **CA-02:** Campos obligatorios: *Pedido asociado*, *Monto abonado*, *Tipo de pago (Efectivo / Transferencia)*.
3. **CA-03:** Al guardar el pago, el sistema debe restar automáticamente ese monto del *"Saldo restante"* del pedido.
4. **CA-04:** Si el saldo restante llega a 0, el estado financiero del pedido debe cambiar automáticamente a *"Pagado"*.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

- **RN-01 (Seña Inicial Mínima del 50%):**  
  Todo pedido nuevo sin pagos previos exige una seña mínima equivalente al 50% del importe total presupuestado para habilitar su paso al estado operativo de producción. Cualquier intento de registrar un primer pago inferior al 50% debe ser bloqueado con un mensaje explícito:  
  `"La seña inicial no puede ser inferior al 50% del total del pedido"`.

- **RN-02 (Tope de Saldo Restante):**  
  Ningún pago registrado (sea seña o saldo posterior) puede superar el saldo restante actual del pedido. Si se ingresa un monto superior, el sistema debe abortar la transacción con el mensaje:  
  `"El monto ingresado excede el saldo restante del pedido"`.

- **RN-03 (Monto Estrictamente Positivo):**  
  El importe a registrar debe ser un valor numérico estrictamente mayor a cero (`monto > 0.00`). Si el monto es nulo, cero o negativo, se rechazará con el mensaje:  
  `"El monto del pago debe ser mayor a cero"`.

- **RN-04 (Comprobante / Referencia Bancaria Obligatoria en Transferencias):**  
  Cuando el tipo de pago seleccionado sea *"Transferencia"*, es obligatorio ingresar el número de referencia, número de comprobante o transacción bancaria para auditoría interna. Si se omite o está en blanco, se rechazará con:  
  `"El número de comprobante o referencia es obligatorio para transferencias"`.

- **RN-05 (Reversión Contable al Eliminar Pagos):**  
  Si un pago registrado erróneamente es eliminado por un Administrador o Cajero autorizado, el sistema debe recalcular el saldo restante sumando el valor del pago eliminado, revertir el estado financiero si el pedido estaba en `"Pagado"` hacia `"Señado"` (o `"Pendiente de pago"` si ya no quedan pagos) y sincronizar la bandera `pagado = false`.

---

## 5. Requerimientos No Funcionales y Restricciones Técnicas

1. **Concurrencia e Integridad Transaccional:**  
   La operación de registro de pago debe ejecutarse bajo una transacción atómica `@Transactional` con bloqueo pesimista de escritura (`PESSIMISTIC_WRITE`) sobre la fila del pedido (`findByIdForUpdate`), garantizando que dos cobros concurrentes sobre el mismo pedido no generen sobrepagos ni inconsistencias de saldo.
2. **Precisión Numérica:**  
   Todos los cálculos contables deben realizarse utilizando aritmética de punto fijo con redondeo a dos decimales (`RoundingMode.HALF_UP`) o `BigDecimal` para evitar errores de redondeo de punto flotante IEEE 754.
3. **Auditoría del Canal:**  
   Debe persistirse el canal de recepción del pago (`"Taller"` vs `"WhatsApp"`), el usuario/cajero que registra la transacción, la fecha del movimiento y el comprobante adjunto opcional.
4. **Seguridad y Control de Acceso:**  
   Los endpoints `/api/pagos/**` solo deben admitir solicitudes autenticadas con roles `ROLE_ADMIN` o `ROLE_CAJERO`. Usuarios con rol `CLIENTE` o `EMPLEADO` deben recibir `403 Forbidden`.
