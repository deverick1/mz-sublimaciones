-- =====================================================================
-- V2 — Insumos Base, Movimientos de Stock, Tarifas Oficiales y Catálogo v3.1
-- MZ Sublimaciones v3.1 [M02]
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 preexistente.
-- =====================================================================

-- 1. Tabla insumos_base
CREATE TABLE IF NOT EXISTS insumos_base (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(150) NOT NULL,
    categoria VARCHAR(40) NOT NULL,
    talle VARCHAR(30) NULL,
    color VARCHAR(60) NULL,
    stock_actual INT NOT NULL DEFAULT 0,
    stock_minimo INT NOT NULL DEFAULT 0,
    costo_unitario DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    es_consumible BIT(1) NOT NULL DEFAULT 0,
    activo BIT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id)
);

-- 2. Detectar tipo exacto de usuarios.id para compatibilidad FK en movimientos_stock
SET @usuario_pk_type = (
    SELECT COALESCE(
        (SELECT COLUMN_TYPE
         FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE()
           AND TABLE_NAME = 'usuarios'
           AND COLUMN_NAME = 'id'
         LIMIT 1),
        'bigint'
    )
);

-- Crear tabla movimientos_stock si no existe
CREATE TABLE IF NOT EXISTS movimientos_stock (
    id BIGINT NOT NULL AUTO_INCREMENT,
    insumo_base_id BIGINT NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    cantidad_delta INT NOT NULL,
    stock_resultante INT NOT NULL,
    pedido_id INT NULL,
    motivo VARCHAR(500) NOT NULL,
    usuario_id BIGINT NULL,
    fecha DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_mov_stock_insumo FOREIGN KEY (insumo_base_id) REFERENCES insumos_base(id)
);

-- Ajustar usuario_id en movimientos_stock al tipo real de usuarios.id y crear FK si falta
SET @ddl_mov_uid = CONCAT('ALTER TABLE movimientos_stock MODIFY COLUMN usuario_id ', @usuario_pk_type, ' NULL');
PREPARE stmt_mov_uid FROM @ddl_mov_uid;
EXECUTE stmt_mov_uid;
DEALLOCATE PREPARE stmt_mov_uid;

SET @ddl_fk_mov_usr = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE movimientos_stock ADD CONSTRAINT fk_mov_stock_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL',
        'DO 0'
    )
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'movimientos_stock'
      AND COLUMN_NAME = 'usuario_id'
      AND REFERENCED_TABLE_NAME = 'usuarios'
);
PREPARE stmt_fk_mov_usr FROM @ddl_fk_mov_usr;
EXECUTE stmt_fk_mov_usr;
DEALLOCATE PREPARE stmt_fk_mov_usr;

-- 3. Tabla tarifas_estampado
CREATE TABLE IF NOT EXISTS tarifas_estampado (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tecnica VARCHAR(30) NOT NULL,
    nombre_estampa VARCHAR(120) NOT NULL,
    medida_cm VARCHAR(60) NOT NULL,
    entran_por_metro INT NULL,
    costo_insumo_total DECIMAL(12,2) NOT NULL,
    precio_tramo_1 DECIMAL(12,2) NOT NULL,
    precio_tramo_2 DECIMAL(12,2) NULL,
    precio_tramo_3 DECIMAL(12,2) NULL,
    activo BIT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tarifa_tecnica_nombre (tecnica, nombre_estampa)
);

-- 4. Asegurar existencia de tabla productos y añadir columnas v3.1 de forma idempotente
CREATE TABLE IF NOT EXISTS productos (
    id INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(255) NOT NULL,
    descripcion VARCHAR(2000) NULL,
    precio DOUBLE NOT NULL DEFAULT 0,
    precio_mayorista DOUBLE NULL,
    cantidad_minima_mayorista INT NULL DEFAULT 10,
    stock INT NOT NULL DEFAULT 0,
    minimo INT NOT NULL DEFAULT 0,
    unidad VARCHAR(255) NULL DEFAULT 'unid',
    categoria VARCHAR(255) NULL DEFAULT 'Sublimación',
    proveedor VARCHAR(255) NULL,
    personalizable BOOLEAN NOT NULL DEFAULT 0,
    basico BOOLEAN NOT NULL DEFAULT 0,
    diseno_listo BOOLEAN NOT NULL DEFAULT 0,
    remera BOOLEAN NOT NULL DEFAULT 0,
    taza BOOLEAN NOT NULL DEFAULT 0,
    publicado BOOLEAN NOT NULL DEFAULT 1,
    foto LONGTEXT NULL,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

SET @ddl_p_tipo = (SELECT IF(COUNT(*) = 0, "ALTER TABLE productos ADD COLUMN tipo VARCHAR(40) NOT NULL DEFAULT 'FISICO_PERSONALIZADO'", 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'tipo');
PREPARE s1 FROM @ddl_p_tipo; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @ddl_p_cat = (SELECT IF(COUNT(*) = 0, "ALTER TABLE productos ADD COLUMN categoria_comercial VARCHAR(30) NOT NULL DEFAULT 'TEXTIL'", 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'categoria_comercial');
PREPARE s2 FROM @ddl_p_cat; EXECUTE s2; DEALLOCATE PREPARE s2;

SET @ddl_p_tec = (SELECT IF(COUNT(*) = 0, "ALTER TABLE productos ADD COLUMN tecnica_default VARCHAR(30) NOT NULL DEFAULT 'SUBLIMACION'", 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'tecnica_default');
PREPARE s3 FROM @ddl_p_tec; EXECUTE s3; DEALLOCATE PREPARE s3;

SET @ddl_p_pfijo = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN precio_fijo DECIMAL(12,2) NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'precio_fijo');
PREPARE s4 FROM @ddl_p_pfijo; EXECUTE s4; DEALLOCATE PREPARE s4;

SET @ddl_p_cfijo = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN costo_fijo DECIMAL(12,2) NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'costo_fijo');
PREPARE s5 FROM @ddl_p_cfijo; EXECUTE s5; DEALLOCATE PREPARE s5;

SET @ddl_p_dig = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN archivo_digital_key VARCHAR(500) NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'archivo_digital_key');
PREPARE s6 FROM @ddl_p_dig; EXECUTE s6; DEALLOCATE PREPARE s6;

SET @ddl_p_port = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN imagen_portada_url VARCHAR(500) NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'imagen_portada_url');
PREPARE s7 FROM @ddl_p_port; EXECUTE s7; DEALLOCATE PREPARE s7;

SET @ddl_p_ib = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN insumo_base_id BIGINT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'insumo_base_id');
PREPARE s8 FROM @ddl_p_ib; EXECUTE s8; DEALLOCATE PREPARE s8;

SET @ddl_p_act = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE productos ADD COLUMN activo BOOLEAN NOT NULL DEFAULT 1', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND COLUMN_NAME = 'activo');
PREPARE s9 FROM @ddl_p_act; EXECUTE s9; DEALLOCATE PREPARE s9;

SET @ddl_fk_prod_ib = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD CONSTRAINT fk_productos_insumo_base FOREIGN KEY (insumo_base_id) REFERENCES insumos_base(id) ON DELETE SET NULL',
        'DO 0'
    )
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'insumo_base_id'
      AND REFERENCED_TABLE_NAME = 'insumos_base'
);
PREPARE s10 FROM @ddl_fk_prod_ib; EXECUTE s10; DEALLOCATE PREPARE s10;

-- 5. Seed Oficial Matriz 3.4 A (Textil Sublimación) y 3.4 B (Textil DTF)
INSERT IGNORE INTO tarifas_estampado
    (tecnica, nombre_estampa, medida_cm, entran_por_metro, costo_insumo_total, precio_tramo_1, precio_tramo_2, precio_tramo_3, activo)
VALUES
    ('SUBLIMACION', 'Logo bolsillo', '8 x 8', NULL, 8542.00, 11000.00, 9500.00, 9000.00, 1),
    ('SUBLIMACION', 'Logo chico', '10 x 10', NULL, 8567.00, 11000.00, 9500.00, 9000.00, 1),
    ('SUBLIMACION', 'Media hoja', '21 x 14.8', NULL, 8710.00, 11200.00, 9700.00, 9200.00, 1),
    ('SUBLIMACION', 'Hoja A4 completa', '21 x 29.7', NULL, 8920.00, 11500.00, 10000.00, 9500.00, 1),
    ('SUBLIMACION', 'Frente + espalda', '2 hojas A4', NULL, 11840.00, 15000.00, 13500.00, 12800.00, 1),
    ('DTF', 'Logo chico', '10 x 10', 12, 13917.00, 17375.00, NULL, NULL, 1),
    ('DTF', 'Pecho / A4', '21 x 30', 6, 15833.00, 20250.00, NULL, NULL, 1),
    ('DTF', 'Grande', '28 x 35', 4, 17750.00, 23125.00, NULL, NULL, 1),
    ('DTF', 'Espalda', '40 x 50', 2, 23500.00, 31750.00, NULL, NULL, 1),
    ('DTF', 'Pedido mínimo (1 remera = 1m)', '1m completo', 1, 35000.00, 49000.00, NULL, NULL, 1);
