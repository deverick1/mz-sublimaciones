-- =====================================================================
-- V7 — Configuración dinámica de datos bancarios / transferencia (ADMIN)
-- MZ Sublimaciones
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 activo.
-- =====================================================================

CREATE TABLE IF NOT EXISTS configuracion_pago (
    id BIGINT NOT NULL PRIMARY KEY,
    titular VARCHAR(140) NOT NULL,
    alias VARCHAR(100) NOT NULL,
    cbu VARCHAR(40) NOT NULL,
    banco VARCHAR(120) NOT NULL,
    whatsapp_comprobante VARCHAR(30) NOT NULL,
    instrucciones_extra VARCHAR(400) NULL,
    actualizado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

INSERT IGNORE INTO configuracion_pago (
    id,
    titular,
    alias,
    cbu,
    banco,
    whatsapp_comprobante,
    instrucciones_extra
) VALUES (
    1,
    'MZ Sublimaciones (Alexis Marangoni)',
    'MZ.SUBLIMACIONES.MP',
    '0000003100010002000300',
    'Mercado Pago / Banco del Chaco',
    '5493624941616',
    'Al confirmar te damos el enlace directo para enviar el comprobante por WhatsApp.'
);
