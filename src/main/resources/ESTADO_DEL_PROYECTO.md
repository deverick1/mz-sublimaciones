# Estado actual del proyecto

Este documento resume las funciones que ya están implementadas y las mejoras recomendadas. El sistema usa Spring Boot, Thymeleaf, MySQL y JavaScript para la interacción de la tienda y del panel.

## Funcionalidades disponibles

### Tienda pública

- La tienda pública y el panel interno tienen vistas y estilos separados.
- El catálogo muestra las categorías **Papelería** y **Sublimación**.
- Se puede abrir el detalle tocando una card y se puede agregar productos al carrito.
- En el carrito se pueden quitar productos, modificar cantidades y adjuntar un diseño distinto a cada unidad.
- El checkout pide nombre y teléfono; email, notas y diseño son opcionales. La dirección se pide al elegir envío.
- No hace falta iniciar sesión como cliente para solicitar un pedido.

### Registro y gestión de pedidos

- Al enviar el checkout, Spring Boot valida que los productos estén publicados, tengan precio válido y haya stock suficiente.
- El servidor calcula los precios y el total; no confía en los importes enviados por el navegador.
- El cliente y el pedido se guardan en MySQL. El pedido se crea como **pendiente** y conserva una copia de los datos de sus artículos.
- Desde el panel, el pedido puede avanzar por **Pendiente → Producción → Terminado → Entregado**, o cancelarse cuando corresponde.
- Al pasar a producción, el sistema valida y descuenta el stock. Si se cancela durante producción, lo repone.
- Se bloquean las modificaciones comerciales y la eliminación de pedidos que ya descontaron inventario.
- El administrador puede revisar los datos de entrega, notas y diseños adjuntos desde el panel.

### Diseños y archivos

- Cada unidad puede tener su propio PNG o JPEG; también puede llevar notas por unidad.
- El servidor comprueba el formato real de imagen, limita cada archivo a 5 MB y el pedido a 20 archivos y 20 MB.
- La base de datos conserva metadatos y claves de almacenamiento; las imágenes no se guardan como Base64.
- Actualmente los archivos se guardan localmente en `./data/designs`. La interfaz [`DisenoStorage`](../java/com/analista/mzsublimaciones/Service/DisenoStorage.java) permite implementar otro proveedor más adelante.
- Al entrar el pedido en producción, se programa la expiración de los diseños siete días después. El proceso automático revisa vencimientos cada cinco minutos y borra los archivos, conservando los metadatos del pedido.
- Los archivos de un pedido cancelado antes de producción se eliminan al cancelarlo.

### Panel y otros módulos existentes

- El panel interno administra pedidos, clientes, productos/stock y pagos.
- Desde el panel se puede publicar u ocultar un producto en la tienda pública; el catálogo público solo devuelve productos publicados con stock disponible.
- El perfil está pensado para clientes; no se muestra como perfil de cliente al usuario administrador.
- La gestión de pagos existente es administrativa: no equivale a cobrar en línea con una pasarela.

## Comportamiento actual que conviene tener presente

- El checkout **todavía abre WhatsApp automáticamente después de registrar el pedido**. El mensaje queda preparado, pero el cliente debe enviarlo desde WhatsApp. El número configurado está en `static/js/script.js`.
- Por lo tanto, actualmente el pedido se guarda aunque el cliente no termine enviando el mensaje. La conversación y la confirmación del negocio todavía pueden quedar fuera del sistema.
- “Pendiente” significa que el sistema recibió el pedido; la aceptación del dueño no está representada todavía como una etapa diferente.
- El stock se valida al crear el pedido y se vuelve a comprobar/descontar cuando el administrador lo confirma. No se reserva durante el tiempo que permanece pendiente.
- El almacenamiento local requiere que `./data/designs` sea persistente y esté incluido en la estrategia de respaldo. No hay object storage cloud configurado todavía.
- Los pedidos antiguos que tengan diseños en el campo legado y no cuenten con fecha de inicio de producción pueden no ajustarse a la nueva retención automática.
- La verificación automatizada enfocada pasa y el proyecto compila; todavía falta completar una prueba integral contra una base local con el flujo real de compra, archivos y cambios de estado.

## Próximas mejoras recomendadas

### Prioridad alta: centralizar la experiencia de compra

1. Reemplazar la redirección obligatoria a WhatsApp por una confirmación dentro de la tienda con el número de pedido, resumen y estado inicial.
2. Separar **solicitud recibida** de **pedido aceptado**. El administrador debería aceptar o rechazar la solicitud antes de iniciar producción y descontar stock.
3. Agregar una vista de seguimiento para el cliente. Para pedidos sin cuenta, usar un código de seguimiento aleatorio y difícil de adivinar; no exponer pedidos por un ID consecutivo.
4. Conservar WhatsApp como acción opcional para quien quiera consultar, no como paso requerido para registrar la compra.

### Prioridad alta: validar el flujo completo

- Probar en una base de desarrollo: enviar pedido, revisar diseños, aceptar, comprobar stock, marcar terminado y entregado, y cancelar pedidos en los estados permitidos.
- Probar falta de stock, archivo inválido, tamaño excedido y errores de almacenamiento/base de datos.
- Confirmar que un reinicio de la aplicación no pierda pedidos ni archivos y que el proceso de limpieza elimine los diseños vencidos.
- Mantener respaldos coordinados de la base de datos y del directorio de diseños.

### Siguientes etapas

- Configurar un proveedor de object storage cuando exista la cuenta cloud, implementando `DisenoStorage` y conservando las mismas reglas de vencimiento.
- Incorporar notificaciones por email sobre recepción, aceptación, rechazo y cambios de estado.
- Agregar pasarela de pago en línea si el negocio decide cobrar desde la tienda.
- Mejorar la disponibilidad: reservas con vencimiento para pedidos pendientes, reglas de stock y registro de auditoría de cambios.
- Migrar los diseños legados y documentar una migración de base de datos antes de producción, en lugar de depender indefinidamente de `ddl-auto=update`.

## Orden de trabajo sugerido

1. Hacer el recorrido de prueba en una base local/de desarrollo y corregir los problemas que aparezcan.
2. Quitar la dependencia obligatoria de WhatsApp y presentar una confirmación clara en la tienda.
3. Agregar aceptación/rechazo administrativo y seguimiento seguro del pedido por el cliente.
4. Después sumar notificaciones, pagos en línea y object storage según las necesidades del negocio.
