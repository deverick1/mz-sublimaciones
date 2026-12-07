-- =====================================================================
-- V16 — Blanqueo seguro de clave de clientes, bloqueo por intentos y auditoría
-- =====================================================================

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'token_version'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN debe_cambiar_clave BIT(1) NOT NULL DEFAULT b''0''',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'debe_cambiar_clave'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN clave_temporal_vence DATETIME NULL',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'clave_temporal_vence'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN intentos_login_fallidos INT NOT NULL DEFAULT 0',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'intentos_login_fallidos'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
    SELECT IF(COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN bloqueo_login_hasta DATETIME NULL',
        'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'bloqueo_login_hasta'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS auditoria_blanqueo_clave (
    id BIGINT NOT NULL AUTO_INCREMENT,
    admin_id BIGINT NULL,
    cliente_id BIGINT NULL,
    fecha DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_auditoria_blanqueo_admin (admin_id),
    KEY idx_auditoria_blanqueo_cliente (cliente_id),
    CONSTRAINT fk_auditoria_blanqueo_admin
        FOREIGN KEY (admin_id) REFERENCES usuarios(id) ON DELETE SET NULL,
    CONSTRAINT fk_auditoria_blanqueo_cliente
        FOREIGN KEY (cliente_id) REFERENCES usuarios(id) ON DELETE SET NULL
);
