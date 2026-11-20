-- =====================================================================
-- V4 — Checkout Pro Mercado Pago, Webhooks Idempotentes y Stock "A Producir"
-- MZ Sublimaciones v3.1 [M05]
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 preexistente.
-- =====================================================================

-- 1. Asegurar tablas base heredadas en entornos limpios
CREATE TABLE IF NOT EXISTS pedidos (
    id INT NOT NULL AUTO_INCREMENT,
    cliente_id INT NULL,
    producto_id INT NULL,
    detalle VARCHAR(255) NULL,
    cantidad INT NOT NULL DEFAULT 1,
    fecha_entrega DATE NULL,
    monto DOUBLE NOT NULL DEFAULT 0,
    saldo_restante DOUBLE NULL,
    estado_financiero VARCHAR(40) NULL,
    estado VARCHAR(255) NULL,
    fecha_inicio_produccion DATETIME NULL,
    pagado BIT(1) NOT NULL DEFAULT 0,
    foto_diseno LONGTEXT NULL,
    email_contacto VARCHAR(255) NULL,
    forma_entrega VARCHAR(255) NULL,
    direccion_entrega VARCHAR(255) NULL,
    notas VARCHAR(2000) NULL,
    mercado_pago_order_id VARCHAR(100) NULL,
    PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS pagos (
    id INT NOT NULL AUTO_INCREMENT,
    cliente_id INT NULL,
    pedido_id INT NULL,
    monto DOUBLE NOT NULL DEFAULT 0,
    metodo VARCHAR(255) NULL,
    canal_recepcion VARCHAR(40) NULL,
    referencia_comprobante VARCHAR(120) NULL,
    fecha DATE NULL,
    comprobante LONGTEXT NULL,
    PRIMARY KEY (id)
);

-- 2. Columnas aditivas v3.1 en pedidos
SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN codigo VARCHAR(40) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'codigo');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD CONSTRAINT uk_pedidos_codigo UNIQUE (codigo)', 'DO 0')
    FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'codigo' AND NON_UNIQUE = 0);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN canal VARCHAR(20) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'canal');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN estado_v3 VARCHAR(30) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'estado_v3');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN total_decimal DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'total_decimal');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN costo_total DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'costo_total');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN ganancia_estimada DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'ganancia_estimada');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN monto_pagado DECIMAL(12,2) NOT NULL DEFAULT 0.00', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'monto_pagado');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN saldo_pendiente DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'saldo_pendiente');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN requiere_reposicion BIT(1) NOT NULL DEFAULT 0', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'requiere_reposicion');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN stock_descontado BIT(1) NOT NULL DEFAULT 0', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'stock_descontado');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN mp_preference_id VARCHAR(120) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'mp_preference_id');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedidos ADD COLUMN fecha_creacion DATETIME NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedidos' AND COLUMN_NAME = 'fecha_creacion');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- 3. Columnas aditivas v3.1 (snapshots inmutables) en pedido_items
SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN tarifa_estampado_id BIGINT NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'tarifa_estampado_id');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN insumo_base_id BIGINT NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'insumo_base_id');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN tecnica_aplicada VARCHAR(30) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'tecnica_aplicada');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN precio_unitario_aplicado DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'precio_unitario_aplicado');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN costo_unitario_aplicado DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'costo_unitario_aplicado');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pedido_items ADD COLUMN subtotal_decimal DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_items' AND COLUMN_NAME = 'subtotal_decimal');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- 4. Columnas aditivas v3.1 e índice idempotente UNIQUE(mp_payment_id) en pagos
SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD COLUMN monto_decimal DECIMAL(12,2) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'monto_decimal');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD COLUMN tipo_pago VARCHAR(30) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'tipo_pago');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD COLUMN mp_payment_id VARCHAR(120) NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'mp_payment_id');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD CONSTRAINT uk_pagos_mp_payment_id UNIQUE (mp_payment_id)', 'DO 0')
    FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'mp_payment_id' AND NON_UNIQUE = 0);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD COLUMN registrado_por_id BIGINT NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'registrado_por_id');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE pagos ADD COLUMN fecha_hora DATETIME NULL', 'DO 0')
    FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pagos' AND COLUMN_NAME = 'fecha_hora');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- 5. Tabla detalle_pedido_archivos (caras UNICA / FRENTE / ESPALDA en Object Storage privado)
CREATE TABLE IF NOT EXISTS detalle_pedido_archivos (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_item_id INT NOT NULL,
    cara VARCHAR(20) NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    nombre_original VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NULL,
    tamano_bytes BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dpa_storage_key (storage_key),
    CONSTRAINT fk_dpa_pedido_item FOREIGN KEY (pedido_item_id) REFERENCES pedido_items(id) ON DELETE CASCADE
);
