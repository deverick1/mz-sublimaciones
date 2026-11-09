# Walkthrough de Verificación Técnica — [FIN-01] Formulario de Registro de Pagos

**Fecha:** Noviembre 2026  
**Rol:** Desarrollador Senior / Arquitecto de Software  
**Requerimiento Base:** [`docs/requirements/FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/requirements/FIN-01-formulario-registro-pagos.md)  
**Plan Técnico:** [`docs/PLAN-FIN-01-formulario-registro-pagos.md`](file:///C:/Users/Alexis/Desktop/MZ%20Sublimaciones/docs/PLAN-FIN-01-formulario-registro-pagos.md)  
**Estado:** **100% COMPLETADO Y VERIFICADO**

---

## 1. Resumen de Implementación

Se completó de forma integral la funcionalidad para el registro manual de cobros (seña mínima del 50%, pagos parciales o cancelación total del saldo restante) en Efectivo o Transferencia, tanto en mostrador (Taller) como vía WhatsApp.

### Componentes Implementados

1. **Modelo de Dominio y Persistencia (Backend):**
   - Entidad `Pedido`: campos `saldoRestante`, `estadoFinanciero` (`"Pendiente de pago"`, `"Señado"`, `"Pagado"`), getters seguros y métodos de compatibilidad (`getTotalPagado()`, `isHabilitadoParaProduccion()`).
   - Entidad `Pago`: campos `canalRecepcion` (`"Taller"`, `"WhatsApp"`), `referenciaComprobante` (obligatoria para transferencias) y `comprobante` (foto/recibo opcional).
   - DTO `RegistrarPagoRequest`: normalización y validación estricta de métodos, canales y referencias.
   - Migración SQL `V2__fin01_pagos_y_saldos.sql`.

2. **Servicio Transaccional y Reglas de Negocio ATDD (Backend):**
   - `PagoService`: bloqueo pesimista `findByIdForUpdate` sobre el pedido para evitar condiciones de carrera, validación de montos positivos (RN-03), seña inicial mínima del 50% (RN-01), tope de saldo restante (RN-02) y obligatoriedad de comprobante/referencia en transferencias (RN-04). Transición de estado financiero a `"Señado"` o `"Pagado"` (CA-03, CA-04). Recálculo de saldos y reversión de estado al eliminar un pago.
   - `PagoController`: endpoints RESTful con captura centralizada de `ResponseStatusException`.

3. **Interfaz de Usuario y Experiencia en Panel de Gestión (Frontend):**
   - `pagos.html`: formulario con selección de cliente y pedido, tarjeta de resumen dinámico de estado de cuenta (Total, Abonado, Saldo pendiente, seña mínima requerida), botones rápidos de cobro de seña (50%) o saldo total, selector de canal (`Taller` / `WhatsApp`), selector de tipo de pago con validación dinámica de comprobante obligatorio en transferencias, y visor de comprobantes en lightbox para pagos recientes.
   - `pedidos.html` y `pedidos.js`: incorporación de la columna **Saldo pendiente** en la tabla de pedidos (`[PED-01]`), desglose de Total abonado / Saldo restante / Estado financiero en el drawer de detalle, y botón **"Registrar pago"** directo desde el drawer para pedidos con saldo pendiente (`[FIN-01]`, CA-01).
   - `clientes.js`: corrección del cálculo de deuda considerando `p.saldoRestante` y excluyendo pedidos cancelados (`[CLI-01]`), junto con etiquetas informativas de seña/saldo en el historial del cliente.
   - `dashboard.js`: función `window.switchView` para navegación entre vistas administrativas y sincronización de eventos.
   - `admin.css`: estilos para la tarjeta de resumen contable, badges de estado financiero (`.pay-flag.senia`), mensajes de error accesibles y botones de comprobante.

---

## 2. Matriz de Verificación y Trazabilidad

| ID | Criterio de Aceptación / Regla | Estado | Evidencia de Verificación |
| :--- | :--- | :---: | :--- |
| **CA-01** | Acceso desde detalle de pedido y desde módulo de caja | ✅ | Botón `#pedidoRegistrarPago` en `pedidoDrawer` navega a caja y precarga pedido. |
| **CA-02** | Campos obligatorios (`Pedido`, `Monto`, `Tipo de pago`) | ✅ | Validado en `PagoService` y en frontend (`pagos.html` / `pagos.js`). |
| **CA-03** | Descuento automático de saldo restante | ✅ | `PagoServiceTest.registraSenia50PorcientoEnEfectivo` |
| **CA-04** | Transición automática a `"Pagado"` al saldar 100% | ✅ | `PagoServiceTest.cancelaSaldoRestantePorTransferencia` |
| **RN-01** | Rechazo de seña inicial `< 50%` | ✅ | `PagoServiceTest.rechazaSeniaInicialMenorAl50Porciento` |
| **RN-02** | Rechazo de pago `> saldoRestante` | ✅ | `PagoServiceTest.rechazaPagoQueExcedeSaldoRestante` |
| **RN-03** | Rechazo de monto `<= 0` | ✅ | `PagoServiceTest.rechazaMontosMenoresOIgualesACero` |
| **RN-04** | Obligatoriedad de referencia en transferencias | ✅ | `PagoServiceTest.rechazaTransferenciaSinComprobante` |

---

## 3. Pruebas Automatizadas

```
[INFO] Results:
[INFO] Tests run: 62, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
Todas las suites unitarias y de integración del proyecto compilaron y ejecutaron exitosamente.
