-- =====================================================================
-- V13 — Previsualización de Mockup por Diseño de Pedido
-- MZ Sublimaciones
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 activo.
-- =====================================================================

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE detalle_pedido_archivos ADD COLUMN preview_storage_key VARCHAR(512) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_pedido_archivos' AND COLUMN_NAME = 'preview_storage_key');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE pedido_item_disenos ADD COLUMN clave_preview VARCHAR(512) NULL',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pedido_item_disenos' AND COLUMN_NAME = 'clave_preview');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
