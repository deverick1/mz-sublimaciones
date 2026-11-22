-- =====================================================================
-- V6 — Geometría de Estampa en Editor Gelato (Posición, Rotación, cm, DPI)
-- MZ Sublimaciones v3.2 [M12]
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 activo.
-- =====================================================================

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN pos_x_pct DECIMAL(6,2) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'pos_x_pct');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN pos_y_pct DECIMAL(6,2) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'pos_y_pct');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN angulo_grados DECIMAL(6,2) NULL DEFAULT 0.00',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'angulo_grados');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN ancho_cm DECIMAL(6,2) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'ancho_cm');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN alto_cm DECIMAL(6,2) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'alto_cm');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN dpi_calculado INT NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'dpi_calculado');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
