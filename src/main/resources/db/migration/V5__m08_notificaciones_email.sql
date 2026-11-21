-- =====================================================================
-- V5 — Notificaciones Email Asincronas y Auditoria SMTP [M08]
-- MZ Sublimaciones v3.1
-- Idempotente tanto sobre base vacia como sobre esquema mz_2026 activo.
-- =====================================================================

CREATE TABLE IF NOT EXISTS notificaciones_email (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_id INT NOT NULL,
    destinatario VARCHAR(255) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    intentos INT NOT NULL DEFAULT 0,
    ultimo_error TEXT NULL,
    fecha_creacion DATETIME NOT NULL,
    fecha_envio DATETIME NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notif_email_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id) ON DELETE CASCADE
);

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'CREATE INDEX idx_notif_email_pedido ON notificaciones_email (pedido_id)',
    'DO 0')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'notificaciones_email'
      AND INDEX_NAME = 'idx_notif_email_pedido');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'CREATE INDEX idx_notif_email_estado_fecha ON notificaciones_email (estado, fecha_creacion)',
    'DO 0')
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'notificaciones_email'
      AND INDEX_NAME = 'idx_notif_email_estado_fecha');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
