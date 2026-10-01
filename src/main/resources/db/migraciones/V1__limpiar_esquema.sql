-- =====================================================================
--  V1 — Limpieza del esquema de `productos` e `insumos`
--  MZ Sublimaciones
--
--  Pasos a paso y guía: ./README.md
-- =====================================================================
--
--  POR QUÉ HAY QUE CORRER ESTO A MANO
--
--  La app usa spring.jpa.hibernate.ddl-auto=update, y eso SOLO crea
--  tablas y AGREGA columnas. Nunca borra ni modifica una. Por eso hay
--  columnas de versiones anteriores de las entidades que quedaron
--  vivas en algunas bases y que el código actual ya no usa.
--
--  La grave es productos.minimo:
--
--      minimo int NOT NULL      <- sin valor por defecto
--
--  La entidad `producto` ya no tiene ese campo, entonces Hibernate lo
--  omite al insertar. Resultado: TODO INSERT de un producto nuevo
--  falla con
--
--      Field 'minimo' doesn't have a default value
--
--  y no se puede publicar nada desde el panel. Ni Java ni `ddl-auto`
--  pueden resolver esto; hace falta SQL.
--
--  ---------------------------------------------------------------------
--  ESTE SCRIPT ES IDEMPOTENTE
--  ---------------------------------------------------------------------
--  Cada operación consulta information_schema y omite lo que ya está
--  hecho. Podés correrlo las veces que quieras, en cualquier orden, y
--  sobre una base que ya esté limpia: no rompe nada.
--
--  ---------------------------------------------------------------------
--  CÓMO CORRERLO  (una vez, en tu base LOCAL de desarrollo)
--  ---------------------------------------------------------------------
--      mysql -u root -p mz_2026 < src/main/resources/db/migraciones/V1__limpiar_esquema.sql
--
--  O, si ya estás adentro de mysql:
--      SOURCE src/main/resources/db/migraciones/V1__limpiar_esquema.sql;
--
--  Nunca contra una base de producción.
--  Backup antes, por las dudas:
--      mysqldump -u root -p mz_2026 > backup-antes-de-V1.sql
--
-- =====================================================================


-- ---------------------------------------------------------------------
-- Helpers reutilizables.
-- Se crean al principio y se borran al final: no quedan en tu base.
-- ---------------------------------------------------------------------

DROP PROCEDURE IF EXISTS mz_borrar_columna_si_existe;
DROP PROCEDURE IF EXISTS mz_publicar_con_stock;
DROP PROCEDURE IF EXISTS mz_verificar_v1;

DELIMITER $$

-- Borra una columna sólo si existe.
CREATE PROCEDURE mz_borrar_columna_si_existe(IN p_tabla VARCHAR(64), IN p_columna VARCHAR(64))
BEGIN
    SET @ddl = (
        SELECT IF(
            COUNT(*) = 0,
            'DO 0',
            CONCAT('ALTER TABLE `', p_tabla, '` DROP COLUMN `', p_columna, '`')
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

-- Publica lo que ya estaba en la base pero quedó en 0 cuando
-- `update` agregó la columna `publicado`. Es un no-op si la columna
-- `publicado` todavía no existe.
CREATE PROCEDURE mz_publicar_con_stock()
BEGIN
    SET @ddl = (
        SELECT IF(
            COUNT(*) = 1,
            'UPDATE productos SET publicado = 1 WHERE stock > 0',
            'DO 0'
        )
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME   = 'productos'
          AND COLUMN_NAME  = 'publicado'
    );

    PREPARE stmt FROM @ddl;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
END$$

-- Al final muestra cómo quedó todo.
CREATE PROCEDURE mz_verificar_v1()
BEGIN
    SELECT '--- columnas de productos ---' AS '';
    SHOW COLUMNS FROM productos;

    SELECT '--- columnas de insumos ---' AS '';
    SHOW COLUMNS FROM insumos;

    SELECT
        COUNT(*)                                AS total,
        SUM(publicado = 1)                      AS publicados,
        SUM(publicado = 1 AND stock > 0)        AS visibles_en_la_tienda
    FROM productos;
END$$

DELIMITER ;


-- =====================================================================
-- 1. productos — sacar las columnas que la entidad ya no usa
-- =====================================================================
--    minimo                            -> la que rompe los INSERT
--    costo, porcentaje_ganancia,
--    proveedor, unidad                 -> limpieza

CALL mz_borrar_columna_si_existe('productos', 'minimo');
CALL mz_borrar_columna_si_existe('productos', 'costo');
CALL mz_borrar_columna_si_existe('productos', 'porcentaje_ganancia');
CALL mz_borrar_columna_si_existe('productos', 'proveedor');
CALL mz_borrar_columna_si_existe('productos', 'unidad');

-- productos.foto NO va acá: la entidad ya la tiene, así que Hibernate
-- la crea solo al arrancar la app. Si este script corre antes de que
-- arranques la app por primera vez, no pasa nada.


-- =====================================================================
-- 2. productos — recuperar lo que quedó sin publicar
-- =====================================================================
--    Cuando `update` agregó la columna `publicado` a una base que ya
--    tenía productos, MySQL los dejó en 0, y el catálogo público
--    aparece vacío.
--
--    OJO: esto publica todo lo que tenga stock. Si ya ajustaste
--    publicaciones a mano desde el panel, comentá la línea de abajo
--    y corré el resto del script sin ella.

CALL mz_publicar_con_stock();


-- =====================================================================
-- 3. insumos — columnas huérfanas
-- =====================================================================
--    No rompen nada (son NULL y nadie las lee). Es solo limpieza,
--    opcional: si preferís no tocar `insumos`, comentá este bloque.

CALL mz_borrar_columna_si_existe('insumos', 'descripcion');
CALL mz_borrar_columna_si_existe('insumos', 'costo');
CALL mz_borrar_columna_si_existe('insumos', 'porcentaje_ganancia');


-- =====================================================================
-- Verificación
-- =====================================================================

CALL mz_verificar_v1();


-- ---------------------------------------------------------------------
-- Limpieza: estos procedures son de la migración, no de la app.
-- ---------------------------------------------------------------------

DROP PROCEDURE IF EXISTS mz_borrar_columna_si_existe;
DROP PROCEDURE IF EXISTS mz_publicar_con_stock;
DROP PROCEDURE IF EXISTS mz_verificar_v1;
