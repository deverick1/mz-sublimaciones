-- =====================================================================
-- V12 — Configuración global de precio de bajada de plancha
-- MZ Sublimaciones (aplica globalmente a Sublimación y DTF)
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 activo.
-- =====================================================================

CREATE TABLE IF NOT EXISTS configuracion_tarifa_estampado (
    id BIGINT NOT NULL PRIMARY KEY,
    precio_bajada_plancha DECIMAL(12,2) NOT NULL,
    actualizado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

INSERT IGNORE INTO configuracion_tarifa_estampado (
    id,
    precio_bajada_plancha
) VALUES (
    1,
    2500.00
);
