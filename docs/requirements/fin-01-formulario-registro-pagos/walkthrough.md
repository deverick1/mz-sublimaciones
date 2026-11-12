# Guía de Verificación y Walkthrough de Aceptación — [FIN-01]

**Módulo:** Formulario de Registro de Pagos  
**Tarjeta Trello:** `[FIN-01] Formulario de Registro de Pagos` (ID: `6a2b103ec0d20637aff2bb83`)  
**Documentos Relacionados:**  
- [`requirement.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/requirement.md)  
- [`atdd.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/atdd.md)  
- [`implementation-plan.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/fin-01-formulario-registro-pagos/implementation-plan.md)  

---

## 1. Matriz de Aceptación y Checklist de Criterios

| Criterio / Regla | Descripción | Evidencia de Aceptación | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Formulario rápido accesible desde el detalle del pedido o desde un módulo de caja. | Botón `#pedidoRegistrarPago` en el drawer de detalle de pedido redirige a la vista de caja con el pedido precargado. | ✅ Verificado |
| **CA-02** | Campos obligatorios: Pedido asociado, Monto abonado, Tipo de pago (Efectivo / Transferencia). | Validación en DTO, Backend (`PagoService`) y Frontend con advertencias contextuales. | ✅ Verificado |
| **CA-03** | Al guardar el pago, restar automáticamente del *"Saldo restante"*. | Cálculo atómico con descuento del saldo y actualización en tiempo real en la base de datos y la UI. | ✅ Verificado |
| **CA-04** | Si el saldo restante llega a 0, el estado financiero cambia a *"Pagado"*. | Transición automática de `estadoFinanciero` a `"Pagado"` y `pagado = true`. | ✅ Verificado |
| **RN-01** | Seña inicial mínima del 50% para pedidos nuevos sin pagos previos. | Rechazo con HTTP 400 y mensaje `"La seña inicial no puede ser inferior al 50% del total del pedido"`. | ✅ Verificado |
| **RN-02** | Prevención de pagos por montos que superen el saldo restante. | Rechazo con HTTP 400 y mensaje `"El monto ingresado excede el saldo restante del pedido"`. | ✅ Verificado |
| **RN-03** | Importe de pago estrictamente mayor a cero. | Rechazo con HTTP 400 y mensaje `"El monto del pago debe ser mayor a cero"`. | ✅ Verificado |
| **RN-04** | Comprobante / Referencia obligatoria en transferencias. | Rechazo si el método es `"Transferencia"` y la referencia está vacía con mensaje explícito. | ✅ Verificado |
| **RN-05** | Reversión de saldos y estados contables al suprimir un pago. | Al invocar `DELETE /api/pagos/{id}`, el saldo restante se restaura y el estado retrocede. | ✅ Verificado |

---

## 2. Ejecución de Pruebas Automatizadas (ATDD / TDD)

Para verificar la solución técnica contra la suite automatizada de pruebas unitarias e integración:

```bash
# Ejecutar exclusivamente la suite de pruebas del módulo de pagos
./mvnw.cmd test "-Dtest=PagoServiceTest,PagoControllerTest"

# O ejecutar toda la suite del proyecto
./mvnw.cmd test
```

### Salida Esperada en Terminal

```
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.analista.mzsublimaciones.PagoControllerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.28 s -- in com.analista.mzsublimaciones.PagoControllerTest
[INFO] Running com.analista.mzsublimaciones.PagoServiceTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.50 s -- in com.analista.mzsublimaciones.PagoServiceTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

---

## 3. Protocolo de Verificación Manual Paso a Paso (UI Walkthrough)

### Paso 1: Acceso Rápido desde Detalle de Pedido (CA-01)
1. Iniciar sesión como usuario con rol `CAJERO` o `ADMIN`.
2. Dirigirse a la sección **Pedidos** (`/admin/panelGestion#pedidos`).
3. En la tabla de pedidos, hacer clic sobre cualquier pedido con estado financiero `"Pendiente de pago"` o `"Señado"` para abrir el Drawer de detalle lateral.
4. En el drawer, observar el desglose financiero:
   - **Total:** `$10.000,00`
   - **Abonado:** `$0,00`
   - **Saldo pendiente:** `$10.000,00`
   - **Estado:** `Pendiente de pago`
5. Presionar el botón **"Registrar pago"** (`#pedidoRegistrarPago`).
6. **Resultado esperado:** La aplicación conmuta suavemente a la vista de **Caja / Pagos** (`#pagos`), seleccionando de forma automática el pedido correspondiente en el selector y desplegando la tarjeta de estado contable.

---

### Paso 2: Registro de Seña del 50% en Efectivo (CA-02, CA-03, RN-01)
1. En el formulario de cobro con el pedido seleccionado:
   - Observar que el botón rápido **"Cobrar Seña (50%)"** muestra el valor `$5.000,00`.
   - Hacer clic en **"Cobrar Seña (50%)"** para autocompletar el campo de importe.
   - Seleccionar **Canal de recepción:** `Taller`.
   - Seleccionar **Método de pago:** `Efectivo`.
2. Hacer clic en **"Confirmar y Asentar Pago"**.
3. **Resultado esperado:**
   - Notificación emergente de éxito: *"Pago registrado correctamente"*.
   - El saldo restante del pedido disminuye a `$5.000,00`.
   - El estado financiero cambia a `"Señado"`.
   - El pedido queda habilitado operativamente para pasar a estado de producción.
   - En la tabla de pagos recientes aparece el nuevo registro con canal `"Taller"` y método `"Efectivo"`.

---

### Paso 3: Cancelación Total de Saldo por Transferencia (CA-04, RN-04)
1. Para el mismo pedido con saldo pendiente de `$5.000,00`:
   - Hacer clic en el botón rápido **"Cobrar Saldo Total"** (`$5.000,00`).
   - Seleccionar **Canal de recepción:** `WhatsApp`.
   - Seleccionar **Método de pago:** `Transferencia`.
   - Observar que el campo **"Nro. Comprobante / Referencia"** pasa a ser obligatorio (marcado con asterisco).
   - Ingresar el valor `TRANSF-89472190`.
   - (Opcional) Adjuntar captura del comprobante.
2. Hacer clic en **"Confirmar y Asentar Pago"**.
3. **Resultado esperado:**
   - Notificación de confirmación exitosa.
   - El saldo restante del pedido llega a `$0,00`.
   - El estado financiero cambia automáticamente a `"Pagado"`.
   - La bandera `pagado` se marca como `true`.
   - En la tabla de pedidos, la columna *Saldo Pendiente* refleja `$0,00` con badge verde `"Pagado"`.

---

### Paso 4: Comprobación de Casos de Borde y Validaciones Preventivas
1. **Intento de seña inferior al 50% (RN-01):**  
   Seleccionar un pedido nuevo de `$10.000,00` e intentar ingresar `$2.000,00`.  
   *Resultado:* Alerta en rojo indicando *"La seña inicial no puede ser inferior al 50% del total del pedido"*. La transacción se cancela.
2. **Intento de pago superior al saldo restante (RN-02):**  
   Con un saldo restante de `$5.000,00`, intentar ingresar `$6.000,00`.  
   *Resultado:* Alerta indicando *"El monto ingresado excede el saldo restante del pedido"*.
3. **Intento de pago en cero o negativo (RN-03):**  
   Ingresar `$0,00` o `$-500,00`.  
   *Resultado:* Alerta indicando *"El monto del pago debe ser mayor a cero"*.
4. **Transferencia sin referencia bancaria (RN-04):**  
   Seleccionar `Transferencia` y dejar vacío el número de comprobante.  
   *Resultado:* Alerta indicando *"El número de comprobante o referencia es obligatorio para transferencias"*.

---

## 4. Criterio de Cierre y Aprobación

- [x] Especificación BDD/ATDD formalizada en `atdd.md`.
- [x] Contratos de DTO, Servicio y excepciones documentados en `implementation-plan.md`.
- [x] Cobertura de tests unitarios e integración implementada con estructura AAA y pasando al 100%.
- [x] STOP GATE respetado: artefactos documentales resguardados bajo `docs/requirements/fin-01-formulario-registro-pagos/` a la espera de aprobación del usuario.
