# Migraciones de base de datos

Scripts SQL que hay que correr **a mano**, una vez por máquina, en tu base
local de desarrollo.

IGUAL HAGAN QUE SU IA LEA ESTO Y SE LOS RESUMA

---

## Por qué esta carpeta existe

La app está configurada con:

```properties
spring.jpa.hibernate.ddl-auto=update
```

`update` **solo crea tablas y agrega columnas**. No borra ni modifica
columnas que ya existen. Consecuencia: si en el pasado las entidades
cambiaron, quedaron columnas viejas en tu base que el código actual ya no
usa, y **Hibernate no las puede limpiar**.

La más grave es `productos.minimo`:

```sql
minimo int NOT NULL     -- sin valor por defecto
```

La entidad `producto` ya no tiene ese campo, así que Hibernate lo omite al
insertar. Entonces **todo intento de crear un producto nuevo falla**:

```
Field 'minimo' doesn't have a default value
```

Y como no se puede crear productos, **no se puede publicar nada desde el
panel**. Ni Java ni `ddl-auto` resuelven esto: hace falta SQL. Eso es lo que
hay en esta carpeta.

---

## Cómo se usa

1. Entrá a la carpeta del proyecto y quedate en la rama que te corresponda.
2. **Hacé un backup** :
   ```bash
   mysqldump -u root -p mz_2026 > backup-antes-de-migracion.sql
   ```
3. Corré el script:
   ```bash
   mysql -u root -p mz_2026 < src/main/resources/db/migraciones/V1__limpiar_esquema.sql
   ```
   Si ya estás adentro de `mysql`, usá:
   ```sql
   SOURCE src/main/resources/db/migraciones/V1__limpiar_esquema.sql;
   ```
4. Revisá la salida: el script **imprime las columnas resultantes** y un
   resumen con cuántos productos quedaron publicados. Eso es tu
   verificación.

Listo. No hay que hacer nada más: no hay dependencias nuevas, no cambia
`application.properties`, no hay que tocar la configuración de la app.

> **Nunca lo corras contra una base de producción.** Es para desarrollo
> local.

---


## Qué hace exactamente

### 1. `productos`: saca columnas que la entidad ya no usa

| Columna | Por qué |
|---|---|
| `minimo` | **La que rompe los INSERT.** `NOT NULL` sin default. |
| `costo` | No está en la entidad. |
| `porcentaje_ganancia` | No está en la entidad. |
| `proveedor` | No está en la entidad. |
| `unidad` | No está en la entidad. |

### 2. `productos`: recupera lo que quedó sin publicar

Cuando `update` agregó la columna `publicado` a una base que ya tenía
productos, MySQL los dejó en `0`. Eso hace que el catálogo público
aparezca vacío.

```sql
UPDATE productos SET publicado = 1 WHERE stock > 0;
```

> **Ojo:** esto publica todo lo que tenga stock. Si ya ajustaste
> publicaciones a mano desde el panel, comentá esa línea antes de correr y
> seguí con el resto.

### 3. `insumos`: columnas huérfanas

`descripcion`, `costo` y `porcentaje_ganancia` no están en la entidad
`Insumo`. **No rompen nada** (son NULL y nadie las lee), es solo limpieza.
Si preferís no tocar `insumos`, comentá ese bloque.

### Lo que el script **no** hace

- **No agrega `productos.foto`.** La entidad ya tiene ese campo, así que
  Hibernate la crea solo al arrancar la app. Si corrés el script antes de
  haber arrancado la app por primera vez, no pasa nada.
- **No crea tablas.** Si tu base está vacía, el script no hace nada y
  Hibernate arma todo cuando arrancás la app.

---

## Cómo sé si funcionó

El final del script ya te lo dice, pero si querés comprobarlo a mano:

```bash
mysql -u root -p mz_2026 -e "SHOW COLUMNS FROM productos;"
```

`productos` debería tener **9 columnas**:

```
id, categoria, descripcion, nombre, precio, stock, foto, fecha_creacion, publicado
```

Y la prueba real de que el bug se fue: entrá al panel, publicá un insumo con
el checkbox de "poner en venta", y fijate que ahora aparece en el catálogo
de la home. Antes fallaba con un error 500.

---

## Si algo sale mal

**`ERROR 1049 (42000): Unknown database 'mz_2026'`**
Tu base no existe. Fijate el nombre en `application.properties`
(`spring.datasource.url=...`) y creá la base vacía, o arrancá la app una
vez para que Hibernate la cree.

**`ERROR 1045: Access denied`**
Usuario o contraseña incorrectos. Son los de `application.properties`.

**`ERROR 1064: You have an error in your SQL syntax`**
El cliente no está procesando el `DELIMITER`, que es una directiva del
cliente `mysql` para separar los `CREATE PROCEDURE`. Corré el archivo con
el comando de la terminal en vez de pegarlo a mano:

```bash
mysql -u root -p mz_2026 < src/main/resources/db/migraciones/V1__limpiar_esquema.sql
```

Si usás **DBeaver** o **phpMyAdmin** y te pasa lo mismo, no es un problema
del script: es que esos clientes manejan `DELIMITER` distinto. Usá la
terminal.

**`ERROR 1364: Field 'minimo' doesn't have a default value`**
Todavía tenés `minimo` en `productos`. Significa que el script no llegó a
esa línea, o que estás corriendo contra **otra base** a la que creés que
estás. Verificá con:

```bash
mysql -u root -p mz_2026 -e "SHOW COLUMNS FROM productos;"
```

---

## Para agregar una migración nueva

1. Creá `V2_<descripcion_corta>.sql` en esta carpeta.
2. Reutilizá los helpers `mz_borrar_columna_si_existe` y
   `mz_publicar_con_stock`: son idempotentes, así que no tenés que
   reinventar la lógica de "si existe, hacelo".
3. Si el problema es que Java no puede resolverlo (borrar columnas,
   cambiar tipos, agregar índices, backfills de datos), va acá.
4. Si el problema es que Java lo resuelve solo (agregar una columna nueva,
   crear una tabla), **no hace falta un script**: `ddl-auto=update` se
   encarga cuando la app arranca.

Y acordate de actualizar la tabla de arriba cuando agregues una migración
nueva, para que el que llegue nuevo sepa qué correr.
