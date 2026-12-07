-- =====================================================================
-- V14 — Alinear tablas de diseños, variantes y relaciones con JPA
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 activo.
-- =====================================================================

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

CREATE TABLE IF NOT EXISTS producto_variantes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    producto_id INT NOT NULL,
    color VARCHAR(255) NULL,
    talle VARCHAR(255) NULL,
    modelo VARCHAR(255) NULL,
    stock INT NOT NULL DEFAULT 0,
    foto LONGTEXT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_producto_variantes_producto
        FOREIGN KEY (producto_id) REFERENCES productos(id)
);

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE producto_variantes ADD CONSTRAINT fk_producto_variantes_producto FOREIGN KEY (producto_id) REFERENCES productos(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'producto_variantes'
      AND COLUMN_NAME = 'producto_id'
      AND REFERENCED_TABLE_NAME = 'productos'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @fk_variante_id = (
    SELECT CONSTRAINT_NAME
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'variante_id'
      AND REFERENCED_TABLE_NAME IS NOT NULL
    LIMIT 1
);
SET @ddl = IF(
    @fk_variante_id IS NULL,
    'DO 0',
    CONCAT('ALTER TABLE pedido_items DROP FOREIGN KEY `',
           REPLACE(@fk_variante_id, '`', '``'), '`')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

ALTER TABLE pedido_items MODIFY COLUMN variante_id BIGINT NULL;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pedido_items ADD CONSTRAINT fk_pedido_items_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'pedido_id'
      AND REFERENCED_TABLE_NAME = 'pedidos'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pedido_items ADD CONSTRAINT fk_pedido_items_variante FOREIGN KEY (variante_id) REFERENCES producto_variantes(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'variante_id'
      AND REFERENCED_TABLE_NAME = 'producto_variantes'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pedidos ADD CONSTRAINT fk_pedidos_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedidos'
      AND COLUMN_NAME = 'cliente_id'
      AND REFERENCED_TABLE_NAME = 'clientes'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pedidos ADD CONSTRAINT fk_pedidos_producto FOREIGN KEY (producto_id) REFERENCES productos(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedidos'
      AND COLUMN_NAME = 'producto_id'
      AND REFERENCED_TABLE_NAME = 'productos'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pagos ADD CONSTRAINT fk_pagos_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pagos'
      AND COLUMN_NAME = 'cliente_id'
      AND REFERENCED_TABLE_NAME = 'clientes'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE pagos ADD CONSTRAINT fk_pagos_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id)',
        'DO 0')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pagos'
      AND COLUMN_NAME = 'pedido_id'
      AND REFERENCED_TABLE_NAME = 'pedidos'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
