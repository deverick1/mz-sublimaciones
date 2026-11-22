-- =====================================================================
-- V11 — Talles opcionales por producto (sin presets obligatorios)
-- MZ Sublimaciones
-- =====================================================================

SET @ddl_prod_talles = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD COLUMN talles VARCHAR(255) NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'talles'
);
PREPARE stmt_prod_talles FROM @ddl_prod_talles;
EXECUTE stmt_prod_talles;
DEALLOCATE PREPARE stmt_prod_talles;

-- Backfill conservador únicamente para prendas textiles legadas ya existentes
UPDATE productos
SET talles = 'S,M,L,XL,XXL'
WHERE talles IS NULL
  AND taza = 0
  AND diseno_listo = 0
  AND LOWER(COALESCE(etiqueta, '')) NOT IN ('taza', 'vaso', 'pack digital');
