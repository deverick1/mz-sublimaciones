# Diagrama y Modelo de Base de Datos `mz_2026`

Este documento detalla la reestructuración completa aplicada en la rama `refactor/database-models`. Se unificó el inventario en una única fuente de verdad, se introdujeron variantes estructuradas y se consolidó el modelo de pedidos multilínea.

---

## 1. Diagrama Entidad-Relación (ER)

```mermaid
erDiagram
    CLIENTES ||--o{ PEDIDOS : realiza
    PEDIDOS ||--|{ PEDIDO_ITEMS : contiene
    PRODUCTOS ||--o{ PRODUCTO_VARIANTES : posee
    PRODUCTOS ||--o{ PEDIDO_ITEMS : referencia
    PRODUCTO_VARIANTES ||--o{ PEDIDO_ITEMS : variante_elegida
    PEDIDO_ITEMS ||--o{ PEDIDO_ITEM_DISENOS : adjunta
    PEDIDOS ||--o{ PAGOS : registra
    USUARIOS {
        int id PK
        string email UK
        string password
        string rol
    }

    CLIENTES {
        int id PK
        string nombre
        string email
        string telefono
        string direccion
    }

    PRODUCTOS {
        int id PK
        string nombre
        string categoria
        double precio
        int stock
        int minimo
        string unidad
        string proveedor
        boolean personalizable
        boolean basico
        boolean diseno_listo
        boolean publicado
        string foto "Clave/URL Object Storage o Base64 legado"
    }

    PRODUCTO_VARIANTES {
        bigint id PK
        int producto_id FK
        string color
        string talle
        string modelo
        int stock
        string foto
    }

    PEDIDOS {
        int id PK
        int cliente_id FK
        string estado "pendiente | produccion | terminado | entregado | cancelado"
        double monto
        int cantidad
        date fecha_entrega
        datetime fecha_inicio_produccion
        boolean pagado
        string forma_entrega "retiro | envio"
        string direccion_entrega
        string email_contacto
        string notas
        string detalle
        int producto_id FK "Opcional retrocompatible"
    }

    PEDIDO_ITEMS {
        int id PK
        int pedido_id FK
        int producto_id
        bigint variante_id FK "Opcional"
        string nombre_producto
        double precio_unitario
        int cantidad
        string color "Snapshot histórico"
        string talle "Snapshot histórico"
        string modelo "Snapshot histórico"
        string notas
    }

    PEDIDO_ITEM_DISENOS {
        int id PK
        int pedido_item_id FK
        int numero_unidad
        string nombre_archivo
        string tipo_contenido
        boolean disponible
        string clave_almacenamiento UK "Key para Object Storage / FS"
        datetime fecha_expiracion
        string notas
    }

    PAGOS {
        int id PK
        int pedido_id FK
        double monto
        date fecha
        string metodo
        string estado
    }
```

---

## 2. Decisiones de Diseño y Buenas Prácticas Aplicadas

### A. Unificación de `Insumo` y `Producto` (Single Source of Truth)
- **Problema previo:** Existían dos tablas separadas (`insumos` y `productos`). Cuando se creaba o editaba un insumo en el stock del taller, un proceso secundario intentaba sincronizar y duplicar registros en `productos`, lo que causaba inconsistencias de stock, IDs desfasados y errores de concurrencia.
- **Solución implementada:** Se eliminó la entidad y repositorio `Insumo`. La entidad `Producto.java` absorbió todos los campos de gestión de stock (`minimo`, `unidad`, `proveedor`, etc.). Los controladores siguen respondiendo tanto en `/api/insumos` (para el panel de administración) como en `/api/publico/productos` (para la tienda), operando sobre la **misma tabla `productos`**.

### B. Variantes Normalizadas (`producto_variantes`)
- **Problema previo:** Los talles y colores se concatenaban como texto en las notas del carrito `"(Color: Blanco, Talle: M)"`, o se manejaban como un JSON en un mapa auxiliar sin integridad referencial.
- **Solución implementada:** Se creó la entidad `ProductoVariante.java` (`producto_variantes`). Cada variante posee su propio color, talle, modelo, stock individual y foto específica.
- En `pedido_items`, se asocia opcionalmente a la variante (`variante_id`) y se guardan snapshots de `color`, `talle` y `modelo` para garantizar la integridad histórica del pedido aunque el catálogo cambie después.

### C. Pedidos con Ítems Multilínea (`pedido_items`)
- **Problema previo:** La tabla `pedidos` tenía campos heredados de cuando una orden sólo permitía un único producto (`producto_id`, `cantidad`, `detalle`).
- **Solución implementada:** Todos los pedidos (tanto desde el checkout web como los cargados manualmente por el administrador en el panel) generan sus registros en `pedido_items`. Las validaciones de stock y las cancelaciones operan mediante las líneas reales de compra.

### D. Preparación para Cloud Object Storage (`pedido_item_disenos`)
- Los archivos adjuntos de clientes no se guardan como texto Base64 en la base de datos (lo cual saturaría MySQL rápidamente).
- La tabla `pedido_item_disenos` almacena únicamente metadatos y una `clave_almacenamiento` única (`UUID`).
- Actualmente, la interfaz `DisenoStorage` guarda los archivos en disco local mediante `LocalDisenoStorage`. Cuando se contrate el Object Storage cloud (S3 / Cloudflare R2 / Supabase Storage), sólo se implementará dicha interfaz con el SDK cloud correspondiente, sin alterar la base de datos ni los controladores.
- Las imágenes de productos (`foto`) soportan URLs directas al bucket o Base64 legado sin romper compatibilidad.

---

## 3. Estado de Pruebas y Validación
- **Suite completa:** 26/26 pruebas unitarias e integración en verde (`mvn test` exitoso).
- **Control de versiones:** Commits en la rama `refactor/database-models`.
