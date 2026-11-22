-- =====================================================================
-- V9 — Etiqueta única dinámica de productos para filtros de catálogo y admin
-- MZ Sublimaciones
-- =====================================================================

SET @ddl_prod_etiqueta = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE productos ADD COLUMN etiqueta VARCHAR(80) NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'productos'
      AND COLUMN_NAME = 'etiqueta'
);
PREPARE stmt_prod_etiqueta FROM @ddl_prod_etiqueta;
EXECUTE stmt_prod_etiqueta;
DEALLOCATE PREPARE stmt_prod_etiqueta;

UPDATE productos
SET etiqueta = CASE
    WHEN taza = 1 OR categoria_comercial = 'TAZA' OR LOWER(nombre) LIKE '%taza%' THEN 'Taza'
    WHEN diseno_listo = 1 OR tipo = 'DIGITAL_PACK' OR categoria_comercial = 'DIGITAL' THEN 'Pack digital'
    WHEN LOWER(nombre) LIKE '%campera%' THEN 'Campera'
    WHEN LOWER(nombre) LIKE '%buzo%' THEN 'Buzo'
    WHEN LOWER(nombre) LIKE '%gorra%' THEN 'Gorra'
    WHEN remera = 1 OR LOWER(nombre) LIKE '%remera%' THEN 'Remera'
    ELSE 'Prenda'
END
WHERE etiqueta IS NULL OR TRIM(etiqueta) = '';
