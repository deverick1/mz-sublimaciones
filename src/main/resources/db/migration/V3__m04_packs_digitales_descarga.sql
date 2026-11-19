-- =====================================================================
-- V3 — Packs Digitales (.rar/.zip/.pdf) y Descarga Segura Anti-IDOR
-- MZ Sublimaciones v3.1 [M04]
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 preexistente.
-- =====================================================================

-- 1. Metadatos del archivo binario privado en productos (DIGITAL_PACK)
SET @ddl_p_adn = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD COLUMN archivo_digital_nombre VARCHAR(255) NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'archivo_digital_nombre'
);
PREPARE stmt_p_adn FROM @ddl_p_adn;
EXECUTE stmt_p_adn;
DEALLOCATE PREPARE stmt_p_adn;

SET @ddl_p_adct = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD COLUMN archivo_digital_content_type VARCHAR(120) NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'archivo_digital_content_type'
);
PREPARE stmt_p_adct FROM @ddl_p_adct;
EXECUTE stmt_p_adct;
DEALLOCATE PREPARE stmt_p_adct;

SET @ddl_p_adtb = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD COLUMN archivo_digital_tamano_bytes BIGINT NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'archivo_digital_tamano_bytes'
);
PREPARE stmt_p_adtb FROM @ddl_p_adtb;
EXECUTE stmt_p_adtb;
DEALLOCATE PREPARE stmt_p_adtb;

-- 2. Asegurar existencia de tabla pedido_items y añadir control/auditoría de descargas
CREATE TABLE IF NOT EXISTS pedido_items (
    id INT NOT NULL AUTO_INCREMENT,
    pedido_id INT NOT NULL,
    producto_id INT NOT NULL,
    nombre_producto VARCHAR(255) NOT NULL,
    precio_unitario DOUBLE NOT NULL DEFAULT 0,
    cantidad INT NOT NULL DEFAULT 1,
    notas VARCHAR(1000) NULL,
    variante_id INT NULL,
    color VARCHAR(100) NULL,
    talle VARCHAR(50) NULL,
    modelo VARCHAR(100) NULL,
    PRIMARY KEY (id)
);

SET @ddl_pi_dh = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE pedido_items ADD COLUMN descarga_habilitada BIT(1) NOT NULL DEFAULT 0',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'descarga_habilitada'
);
PREPARE stmt_pi_dh FROM @ddl_pi_dh;
EXECUTE stmt_pi_dh;
DEALLOCATE PREPARE stmt_pi_dh;

SET @ddl_pi_dr = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE pedido_items ADD COLUMN descargas_realizadas INT NOT NULL DEFAULT 0',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'descargas_realizadas'
);
PREPARE stmt_pi_dr FROM @ddl_pi_dr;
EXECUTE stmt_pi_dr;
DEALLOCATE PREPARE stmt_pi_dr;

SET @ddl_pi_ude = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE pedido_items ADD COLUMN ultima_descarga_en DATETIME NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido_items'
      AND COLUMN_NAME = 'ultima_descarga_en'
);
PREPARE stmt_pi_ude FROM @ddl_pi_ude;
EXECUTE stmt_pi_ude;
DEALLOCATE PREPARE stmt_pi_ude;
