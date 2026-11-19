-- =====================================================================
-- V1 — Fundación Seguridad (3 Roles), Teléfono Usuario y Vínculo Cliente <-> Usuario
-- MZ Sublimaciones v3.1 [M01]
-- Idempotente tanto sobre base vacía como sobre esquema mz_2026 preexistente.
-- =====================================================================

CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    nombre VARCHAR(255) NULL,
    telefono VARCHAR(30) NULL,
    rol VARCHAR(30) NOT NULL,
    activo BIT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuarios_email (email)
);

CREATE TABLE IF NOT EXISTS clientes (
    id INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(255) NULL,
    apellido VARCHAR(255) NULL,
    telefono VARCHAR(255) NULL,
    direccion VARCHAR(255) NULL,
    email VARCHAR(255) NULL,
    fecha_alta DATE NULL,
    usuario_id BIGINT NULL,
    PRIMARY KEY (id)
);

-- 1. Agregar columna telefono en usuarios si no existe
SET @ddl_tel = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE usuarios ADD COLUMN telefono VARCHAR(30) NULL',
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'telefono'
);
PREPARE stmt_tel FROM @ddl_tel;
EXECUTE stmt_tel;
DEALLOCATE PREPARE stmt_tel;

-- 2. Detectar tipo exacto de usuarios.id para mantener compatibilidad FK
SET @usuario_pk_type = (
    SELECT COALESCE(
        (SELECT COLUMN_TYPE
         FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE()
           AND TABLE_NAME = 'usuarios'
           AND COLUMN_NAME = 'id'
         LIMIT 1),
        'bigint'
    )
);

-- 3. Agregar columna usuario_id en clientes si no existe
SET @ddl_cli_uid = (
    SELECT IF(
        COUNT(*) = 0,
        CONCAT('ALTER TABLE clientes ADD COLUMN usuario_id ', @usuario_pk_type, ' NULL'),
        'DO 0'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'clientes'
      AND COLUMN_NAME = 'usuario_id'
);
PREPARE stmt_cli_uid FROM @ddl_cli_uid;
EXECUTE stmt_cli_uid;
DEALLOCATE PREPARE stmt_cli_uid;

-- 4. Índice único sobre clientes(usuario_id) si no existe aún
SET @ddl_uk_cli = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE clientes ADD CONSTRAINT uk_clientes_usuario_id UNIQUE (usuario_id)',
        'DO 0'
    )
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'clientes'
      AND COLUMN_NAME = 'usuario_id'
      AND NON_UNIQUE = 0
);
PREPARE stmt_uk_cli FROM @ddl_uk_cli;
EXECUTE stmt_uk_cli;
DEALLOCATE PREPARE stmt_uk_cli;

-- 5. FK clientes(usuario_id) -> usuarios(id) si no existe aún
SET @ddl_fk_cli = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE clientes ADD CONSTRAINT fk_clientes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL',
        'DO 0'
    )
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'clientes'
      AND COLUMN_NAME = 'usuario_id'
      AND REFERENCED_TABLE_NAME = 'usuarios'
);
PREPARE stmt_fk_cli FROM @ddl_fk_cli;
EXECUTE stmt_fk_cli;
DEALLOCATE PREPARE stmt_fk_cli;

-- 6. Migrar usuarios legados con rol CAJERO hacia EMPLEADO (RBAC 3 roles)
UPDATE usuarios
SET rol = 'EMPLEADO'
WHERE rol = 'CAJERO';
