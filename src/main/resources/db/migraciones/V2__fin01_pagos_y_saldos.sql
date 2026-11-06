-- =====================================================================
--  V2 — Inicialización de columnas para FIN-01 (Pagos y Saldos de Pedidos)
--  MZ Sublimaciones
-- =====================================================================

DROP PROCEDURE IF EXISTS mz_agregar_columna_si_no_existe;
DROP PROCEDURE IF EXISTS mz_inicializar_saldos_pedidos;

DELIMITER $$

CREATE PROCEDURE mz_agregar_columna_si_no_existe(
    IN p_tabla VARCHAR(64),
    IN p_columna VARCHAR(64),
    IN p_definicion VARCHAR(255)
)
BEGIN
    SET @ddl = (
        SELECT IF(
            COUNT(*) = 0,
            CONCAT('ALTER TABLE `', p_tabla, '` ADD COLUMN `', p_columna, '` ', p_definicion),
            'DO 0'
        )
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME   = p_tabla
          AND COLUMN_NAME  = p_columna
    );

    PREPARE stmt FROM @ddl;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
END$$

CREATE PROCEDURE mz_inicializar_saldos_pedidos()
BEGIN
    -- Si saldo_restante es NULL en pedidos pagados
    UPDATE pedidos
    SET saldo_restante = 0.0,
        estado_financiero = 'Pagado'
    WHERE pagado = 1 AND (saldo_restante IS NULL OR estado_financiero IS NULL);

    -- Si saldo_restante es NULL en pedidos pendientes
    UPDATE pedidos
    SET saldo_restante = monto,
        estado_financiero = 'Pendiente de pago'
    WHERE (pagado = 0 OR pagado IS NULL) AND (saldo_restante IS NULL OR estado_financiero IS NULL);
END$$

DELIMITER ;

-- 1. Agregar columnas a tabla `pedidos` si no existen
CALL mz_agregar_columna_si_no_existe('pedidos', 'saldo_restante', 'DOUBLE NULL');
CALL mz_agregar_columna_si_no_existe('pedidos', 'estado_financiero', 'VARCHAR(40) NULL');

-- 2. Agregar columnas a tabla `pagos` si no existen
CALL mz_agregar_columna_si_no_existe('pagos', 'canal_recepcion', 'VARCHAR(40) NULL');
CALL mz_agregar_columna_si_no_existe('pagos', 'referencia_comprobante', 'VARCHAR(120) NULL');
CALL mz_agregar_columna_si_no_existe('pagos', 'comprobante', 'LONGTEXT NULL');

-- 3. Inicializar valores por defecto en pedidos preexistentes
CALL mz_inicializar_saldos_pedidos();

-- 4. Limpieza de procedures
DROP PROCEDURE IF EXISTS mz_agregar_columna_si_no_existe;
DROP PROCEDURE IF EXISTS mz_inicializar_saldos_pedidos;
