# Requerimiento de Negocio — [PED-02] Detalle de Pedido, Control de Estados y Stock

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[PED-02] Detalle de Pedido y Control de Estados` |
| **Roles Autorizados** | `ADMIN`, `CAJERO`, `EMPLEADO` |
| **Módulo Funcional** | Producción y Ciclo de Vida de Pedidos |

---

## 2. Historia de Usuario Original

> **Como** Administrador o Empleado de MZ Sublimaciones,  
> **necesito** gestionar el avance de los pedidos a través de su ciclo operativo (`pendiente` -> `produccion` -> `terminado` -> `entregado` o `cancelado`), garantizando el descuento atómico de stock y el resguardo de las reglas financieras de pedidos web,  
> **para** mantener el control real del taller y del inventario sin inconsistencias.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Al confirmar un pedido en estado `"pendiente"` hacia `"produccion"`, el sistema debe descontar el stock de cada producto incluido y fijar la fecha de expiración de sus diseños a +7 días.
2. **CA-02:** Permitir avanzar de forma secuencial el ciclo operativo: `"produccion"` -> `"terminado"` -> `"entregado"`.
3. **CA-03:** Al cancelar un pedido que ya se encuentra en `"produccion"`, el sistema debe reponer el stock previamente descontado; si estaba en `"pendiente"` o `"pendiente_pago"`, debe eliminar sus diseños sin alterar el stock.
4. **CA-04:** Al confirmar un pago verificado desde el webhook de Mercado Pago (`total` o `seña 50%`), el sistema debe actualizar saldo, estado financiero, registrar el `Pago`, descontar el stock e iniciar producción de forma idempotente.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

- **RN-01 (Bloqueo de Stock Insuficiente):**  
  Si el stock actual de cualquiera de los artículos del pedido es menor a la cantidad requerida, la confirmación debe abortarse con `409 CONFLICT` y mensaje `"No hay stock suficiente de <producto>. Disponible: <stock>."`, sin modificar stock ni estado.
- **RN-02 (Requisito Financiero para Pedidos Web):**  
  Un pedido web (`formaEntrega != null`) en estado `"pendiente"` no puede pasar a `"produccion"` si no registra al menos una seña verificada o pago total (`409 CONFLICT`: `"No se puede confirmar el pedido web sin un pago o seña verificado."`).
- **RN-03 (Ciclo de Vida Estricto e Idempotencia de Transiciones):**  
  No se permiten saltos ni repeticiones de transición:
  - Confirmar un pedido que no está en `"pendiente"` -> `409 CONFLICT` (`"Solo se pueden confirmar pedidos pendientes."`).
  - Marcar terminado un pedido que no está en `"produccion"` -> `409 CONFLICT` (`"Solo se pueden terminar pedidos en producción."`).
  - Marcar entregado un pedido que no está en `"terminado"` -> `409 CONFLICT` (`"Solo se pueden entregar pedidos terminados."`).
  - Cancelar un pedido que no está en `"pendiente"`, `"pendiente_pago"` o `"produccion"` -> `409 CONFLICT` (`"Solo se pueden cancelar pedidos pendientes o en producción."`).
- **RN-04 (Inmutabilidad Comercial Post-Confirmación):**  
  Una vez que el pedido salió de `"pendiente"` / `"pendiente_pago"`, no se permite alterar cliente, producto, detalle, cantidad ni importe (`409 CONFLICT`: `"No se pueden modificar productos, cantidades ni importes después de confirmar el pedido."`).
- **RN-05 (Protección ante Eliminación con Stock Descontado):**  
  Los pedidos en `"produccion"`, `"terminado"` o `"entregado"` no pueden eliminarse directamente sin cancelarse antes (`409 CONFLICT`: `"No se puede eliminar un pedido que ya descontó stock. Cancelalo antes si todavía está en producción."`).
