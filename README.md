# mz-sublimaciones

## Diseños personalizados de pedidos

El checkout admite adjuntar una imagen distinta a cada unidad desde el carrito. Se aceptan imágenes PNG y JPEG de hasta 5 MB por archivo, con un máximo de 20 archivos y 20 MB en total por pedido. Los diseños se conservan siete días desde que el pedido entra en producción; un proceso programado los elimina y mantiene sus metadatos en el pedido. El proceso revisa los vencimientos cada cinco minutos.

Las imágenes no se guardan en MySQL. Por defecto se almacenan localmente en `./data/designs`; se puede cambiar la ruta con `DESIGN_STORAGE_DIR`. Ese directorio debe estar en un volumen persistente y contemplarse en los respaldos. Los archivos pendientes de producción no vencen automáticamente; cancelar un pedido pendiente elimina sus archivos.

El almacenamiento se abstrae mediante `DisenoStorage`. Para migrar a object storage, se puede implementar esa interfaz y proveerla como bean, junto con `DESIGN_STORAGE_PROVIDER` configurado con el valor del proveedor. La aplicación usa `local` por defecto. La limpieza programada eliminará objetos vencidos usando la implementación configurada.
