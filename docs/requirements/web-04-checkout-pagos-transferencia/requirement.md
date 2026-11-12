# Requerimiento de Negocio — [WEB-04] Checkout con API de Mercado Pago y Datos de Transferencia

## 1. Ficha Técnica y Trazabilidad de Trello

| Atributo | Detalle |
| :--- | :--- |
| **Tablero Trello** | [MZ Sublimaciones](https://trello.com/b/PRxbDOp6/mz-sublimaciones) (ID: `6a19de2e7d2336d08a068428`) |
| **Tarjeta** | `[WEB-04] Checkout con API de Mercado Pago y Datos de Transferencia` |
| **Roles Autorizados** | Público / `CLIENTE` |
| **Módulo Funcional** | Tienda Online y Pasarela de Checkout |

---

## 2. Historia de Usuario Original

> **Como** Cliente de la tienda web de MZ Sublimaciones,  
> **necesito** confirmar mi carrito de compra eligiendo entre pagar con Mercado Pago (el 100% del total o una seña del 50%) o mediante Transferencia Bancaria (visualizando CBU/Alias),  
> **para** asegurar mi pedido personalizado con el medio de pago y modalidad que me resulte más conveniente.

---

## 3. Criterios de Aceptación (Checklist de Trello)

1. **CA-01:** Registrar el pedido web validando datos de contacto, modalidad de entrega (`retiro` / `envio`), variantes (`talle`, `color`, `modelo`), diseños por unidad y aplicación automática de precios minoristas o mayoristas.
2. **CA-02:** Permitir abonar a través de **Mercado Pago** seleccionando entre pago total (`100%`) o seña inicial (`50%`), generando la orden y retornando el `initPoint` de redirección.
3. **CA-03:** Permitir elegir **Transferencia Bancaria**, dejando el pedido en estado `"pendiente"` y retornando las instrucciones bancarias con CBU y Alias (`MZ.SUBLIMACIONES.MP`) sin invocar la API de Mercado Pago.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

- **RN-01 (Validación de Stock sin Descuento Prematuro):**  
  Durante el checkout se debe verificar que la cantidad total solicitada por producto no supere el stock disponible (`409 CONFLICT` con mensaje `"No hay stock suficiente de <producto>. Disponible: <stock>."`), pero **no se debe descontar el stock** hasta que el pedido sea confirmado a producción.
- **RN-02 (Limpieza de Carritos Abandonados):**  
  Al iniciar un nuevo checkout para un cliente existente, cualquier pedido previo del mismo cliente que haya quedado en estado `"pendiente_pago"` debe pasar automáticamente a `"cancelado"` y sus archivos de diseño asociados deben eliminarse.
- **RN-03 (Algoritmo de Precio Efectivo Mayorista/Minorista):**  
  Si la cantidad total solicitada de un mismo producto alcanza o supera su `cantidadMinimaMayorista`, se aplica `precioMayorista`; en caso contrario, se aplica el `precio` minorista de catálogo.
- **RN-04 (Obligatoriedad de Dirección en Envío a Domicilio):**  
  Si `formaEntrega` es `"envio"`, el campo `direccionEntrega` es obligatorio (`400 BAD_REQUEST` con mensaje `"La dirección es obligatoria para el envío."`).
- **RN-05 (Cálculo Exacto de Seña del 50% en Mercado Pago):**  
  Cuando `metodoPago` es `"mercadopago"` y `tipoCobro` es `"senia"`, el monto enviado a `MercadoPagoService.crearOrder` debe ser exactamente el 50% del total del pedido (`Math.round(total * 50.0) / 100.0`).
