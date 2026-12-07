-- =====================================================================
-- V15 — Categoría de producto en tarifas de estampado y normalización de tazas
-- =====================================================================

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE tarifas_estampado ADD COLUMN categoria_producto VARCHAR(30) NOT NULL DEFAULT ''TEXTIL'' AFTER tecnica',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'tarifas_estampado'
      AND COLUMN_NAME = 'categoria_producto'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) > 0,
        'ALTER TABLE tarifas_estampado DROP INDEX uk_tarifa_tecnica_nombre',
        'DO 0')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'tarifas_estampado'
      AND INDEX_NAME = 'uk_tarifa_tecnica_nombre'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE tarifas_estampado ADD CONSTRAINT uk_tarifa_categoria_tecnica_nombre UNIQUE (tecnica, categoria_producto, nombre_estampa)',
        'DO 0')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'tarifas_estampado'
      AND INDEX_NAME = 'uk_tarifa_categoria_tecnica_nombre'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE productos
SET categoria_comercial = 'TAZA'
WHERE taza = 1
  AND tipo <> 'DIGITAL_PACK';

INSERT INTO tarifas_estampado (
    tecnica,
    categoria_producto,
    nombre_estampa,
    medida_cm,
    entran_por_metro,
    costo_insumo_total,
    precio_tramo_1,
    precio_tramo_2,
    precio_tramo_3,
    activo
)
SELECT
    'SUBLIMACION',
    'TAZA',
    'Envolvente',
    '20 x 9.5',
    NULL,
    COALESCE((
        SELECT textil.costo_insumo_total
        FROM tarifas_estampado textil
        WHERE textil.tecnica = 'SUBLIMACION'
          AND textil.categoria_producto = 'TEXTIL'
          AND textil.nombre_estampa = 'Logo bolsillo'
        LIMIT 1
    ), 0.00),
    11000.00,
    NULL,
    NULL,
    1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1
    FROM tarifas_estampado taza
    WHERE taza.tecnica = 'SUBLIMACION'
      AND taza.categoria_producto = 'TAZA'
      AND taza.nombre_estampa = 'Envolvente'
);
