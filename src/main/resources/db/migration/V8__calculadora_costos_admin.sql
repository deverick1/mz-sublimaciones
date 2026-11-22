-- =====================================================================
-- V8 — Calculadora Interna de Costos Solo-Diseño (DTF y Sublimación)
-- MZ Sublimaciones (Exclusivo ADMIN)
-- =====================================================================

CREATE TABLE IF NOT EXISTS calculadora_costos_config (
    id BIGINT NOT NULL PRIMARY KEY,
    costo_metro_dtf DECIMAL(12,2) NOT NULL,
    margen_dtf_pct DECIMAL(6,2) NOT NULL,
    merma_dtf_pct DECIMAL(6,2) NOT NULL,
    redondeo_dtf INT NOT NULL,
    costo_hoja_a4_sublimacion DECIMAL(12,2) NOT NULL,
    costo_bajada_plancha DECIMAL(12,2) NOT NULL,
    margen_sub_tramo1_pct DECIMAL(6,2) NOT NULL,
    margen_sub_tramo2_pct DECIMAL(6,2) NOT NULL,
    margen_sub_tramo3_pct DECIMAL(6,2) NOT NULL,
    redondeo_sublimacion INT NOT NULL,
    actualizado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

INSERT IGNORE INTO calculadora_costos_config (
    id,
    costo_metro_dtf,
    margen_dtf_pct,
    merma_dtf_pct,
    redondeo_dtf,
    costo_hoja_a4_sublimacion,
    costo_bajada_plancha,
    margen_sub_tramo1_pct,
    margen_sub_tramo2_pct,
    margen_sub_tramo3_pct,
    redondeo_sublimacion
) VALUES (
    1,
    23000.00,
    50.00,
    0.00,
    100,
    420.00,
    500.00,
    120.00,
    90.00,
    75.00,
    100
);

CREATE TABLE IF NOT EXISTS calculadora_dimension_precio (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tecnica VARCHAR(30) NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    medida_cm VARCHAR(60) NOT NULL,
    entran_por_metro INT NULL,
    factor_hoja_a4 DECIMAL(8,4) NULL,
    bajadas_plancha INT NULL,
    costo_unitario DECIMAL(12,2) NOT NULL,
    precio_tramo_1 DECIMAL(12,2) NOT NULL,
    precio_tramo_2 DECIMAL(12,2) NULL,
    precio_tramo_3 DECIMAL(12,2) NULL,
    activo BIT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uk_calc_dim_tecnica_nombre (tecnica, nombre)
);

INSERT IGNORE INTO calculadora_dimension_precio (
    tecnica, nombre, medida_cm, entran_por_metro, factor_hoja_a4, bajadas_plancha,
    costo_unitario, precio_tramo_1, precio_tramo_2, precio_tramo_3, activo
) VALUES
    ('SUBLIMACION', 'Logo bolsillo', '8 x 8', NULL, 0.1500, 1, 563.00, 1300.00, 1100.00, 1000.00, 1),
    ('SUBLIMACION', 'Logo chico', '10 x 10', NULL, 0.2000, 1, 584.00, 1300.00, 1200.00, 1100.00, 1),
    ('SUBLIMACION', 'Media hoja', '21 x 14.8', NULL, 0.5000, 1, 710.00, 1600.00, 1400.00, 1300.00, 1),
    ('SUBLIMACION', 'Hoja A4 completa', '21 x 29.7', NULL, 1.0000, 1, 920.00, 2100.00, 1800.00, 1700.00, 1),
    ('SUBLIMACION', 'Frente + espalda', '2 hojas A4', NULL, 2.0000, 2, 1840.00, 4100.00, 3500.00, 3300.00, 1),
    ('DTF', 'Logo chico', '10 x 10', 12, NULL, 1, 1916.67, 2900.00, NULL, NULL, 1),
    ('DTF', 'Pecho / A4', '21 x 30', 6, NULL, 1, 3833.33, 5800.00, NULL, NULL, 1),
    ('DTF', 'Grande', '28 x 35', 4, NULL, 1, 5750.00, 8700.00, NULL, NULL, 1),
    ('DTF', 'Espalda', '40 x 50', 2, NULL, 1, 11500.00, 17300.00, NULL, NULL, 1),
    ('DTF', 'Metro completo (1m)', '1m completo', 1, NULL, 1, 23000.00, 34500.00, NULL, NULL, 1);
