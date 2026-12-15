-- Crea la tabla JPA antes de que V13 agregue los metadatos de previsualizacion.
CREATE TABLE IF NOT EXISTS pedido_item_disenos (
    id INT NOT NULL AUTO_INCREMENT,
    pedido_item_id INT NOT NULL,
    numero_unidad INT NOT NULL,
    nombre_archivo VARCHAR(500) NULL,
    tipo_contenido VARCHAR(100) NULL,
    disponible BIT(1) NOT NULL,
    clave_almacenamiento VARCHAR(100) NULL,
    clave_preview VARCHAR(512) NULL,
    notas VARCHAR(500) NULL,
    fecha_expiracion DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pedido_item_disenos_clave_almacenamiento (clave_almacenamiento),
    CONSTRAINT fk_pedido_item_disenos_pedido_item
        FOREIGN KEY (pedido_item_id) REFERENCES pedido_items(id)
);
