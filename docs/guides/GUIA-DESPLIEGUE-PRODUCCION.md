# Guía de Despliegue a Producción — MZ Sublimaciones

**Perfil Activo Recomendado:** `prod` (`SPRING_PROFILES_ACTIVE=prod` o `--spring.profiles.active=prod`)  
**Stack:** Java 17+ · Spring Boot `3.5.14` · MySQL `8.4` · Flyway (`V1`–`V17`) · Object Storage S3 Compatible · Mercado Pago Checkout Pro · SMTP `@Async` · Docker

---

## 1. Checklist Previo de Seguridad

Antes de levantar la instancia productiva:

1. **Generar un `JWT_SECRET` nuevo** criptográficamente aleatorio de al menos 64 caracteres (`openssl rand -base64 48`). Nunca reutilizar claves de desarrollo o pruebas.
2. **Rotar credenciales de Mercado Pago** y configurar tokens productivos (`MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET`, `MERCADOPAGO_SANDBOX=false`).
3. **Crear un usuario MySQL dedicado** con permisos limitados a la base productiva (no usar `root` desde la aplicación).
4. **Habilitar HTTPS/TLS en el proxy inverso** (Nginx, Caddy o Cloudflare) y mantener `AUTH_COOKIE_SECURE=true` para que la cookie `MZ_AUTH_TOKEN` viaje únicamente cifrada (`HttpOnly; Secure; SameSite=Lax`).
5. **Confirmar `MOBILE_ALLOW_EXPO_GO_REDIRECT=false`** (valor por defecto en `prod`) para evitar redirecciones abiertas hacia esquemas de desarrollo `exp://`.
6. **Provisionar el usuario `ADMIN` inicial:** `DataSeeder` está restringido a `@Profile("!prod")` y **no** crea usuarios por defecto en producción.
7. **Garantizar volumen persistente y respaldos** para `DESIGN_STORAGE_DIR` (diseños temporales de pedidos) y para `STORAGE_LOCAL_DIR` si no se usa S3.

---

## 2. Variables de Entorno de Producción

### Base de datos, servidor y seguridad

| Variable | Obligatoria | Ejemplo / Recomendado | Propósito |
| :--- | :---: | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Sí | `prod` | Activa `application-prod.properties` (`ddl-auto=validate`, caché Thymeleaf, S3, errores sin stacktrace) |
| `SERVER_PORT` | No | `8080` | Puerto HTTP interno detrás del proxy inverso |
| `DB_URL` | Sí | `jdbc:mysql://host:3306/mz_prod?useSSL=true&serverTimezone=America/Argentina/Buenos_Aires` | URL JDBC MySQL 8+ |
| `DB_USER` | Sí | `mz_app` | Usuario MySQL de la aplicación |
| `DB_PASSWORD` | Sí | *(secreto)* | Contraseña MySQL |
| `JWT_SECRET` | Sí | *(mínimo 32 bytes aleatorios)* | Clave de firma HS256 para JWT y cookie `HttpOnly` |
| `JWT_EXPIRATION_MS` | No | `86400000` | Vigencia de sesión (24 h por defecto) |
| `AUTH_COOKIE_SECURE` | Sí | `true` | Marca la cookie `MZ_AUTH_TOKEN` como `Secure` sobre HTTPS |
| `APP_BASE_URL` | Sí | `https://tu-dominio.com` | URL pública usada para `back_urls` y retorno de Mercado Pago |
| `MOBILE_ALLOW_EXPO_GO_REDIRECT` | No | `false` | Debe permanecer en `false` en producción |

### Pagos (Mercado Pago Checkout Pro)

| Variable | Obligatoria | Ejemplo / Recomendado | Propósito |
| :--- | :---: | :--- | :--- |
| `MERCADOPAGO_ACCESS_TOKEN` | Sí | `APP_USR-...` | Token privado de API Mercado Pago |
| `MERCADOPAGO_WEBHOOK_SECRET` | Sí | *(secreto webhook MP)* | Clave HMAC-SHA256 para validar `/api/publico/mercadopago/webhook` |
| `MERCADOPAGO_SANDBOX` | Sí | `false` | Usa `init_point` productivo (`true` solo en staging/sandbox) |

### Almacenamiento de archivos y límites HTTP

| Variable | Obligatoria | Ejemplo / Recomendado | Propósito |
| :--- | :---: | :--- | :--- |
| `STORAGE_PROVIDER` | Sí | `s3` | Activa `S3ObjectStorageService` (AWS S3, Cloudflare R2, Spaces, MinIO) |
| `STORAGE_S3_ENDPOINT` | Según S3 | `https://<account>.r2.cloudflarestorage.com` | Endpoint S3 compatible (vacío para AWS S3 estándar) |
| `STORAGE_S3_REGION` | Sí | `us-east-1` (o `auto` en R2) | Región del bucket |
| `STORAGE_S3_BUCKET` | Sí | `mz-sublimaciones-prod` | Nombre del bucket S3 |
| `STORAGE_S3_ACCESS_KEY` | Sí | *(access key)* | Credencial S3 |
| `STORAGE_S3_SECRET_KEY` | Sí | *(secret key)* | Clave secreta S3 |
| `STORAGE_S3_PATH_STYLE` | No | `false` (AWS/R2) / `true` (MinIO) | Estilo de ruta S3 |
| `DESIGN_STORAGE_PROVIDER` | No | `local` | Proveedor de diseños temporales adjuntos a pedidos |
| `DESIGN_STORAGE_DIR` | No | `/app/data/designs` | Volumen persistente para diseños temporales (retención de 7 días tras pasar a producción) |
| `MAX_UPLOAD_FILE_SIZE` | No | `250MB` | Tamaño máximo por archivo (diseños/packs digitales) |
| `MAX_UPLOAD_REQUEST_SIZE` | No | `260MB` | Tamaño máximo por solicitud multipart |

### Notificaciones Email SMTP (`@Async`) y Mapa del taller

| Variable | Obligatoria | Ejemplo / Recomendado | Propósito |
| :--- | :---: | :--- | :--- |
| `MAIL_ENABLED` | Sí | `true` | Habilita el envío asíncrono de notificaciones por correo |
| `MAIL_HOST` | Sí | `smtp.proveedor.com` | Servidor SMTP |
| `MAIL_PORT` | Sí | `587` | Puerto SMTP |
| `MAIL_USERNAME` | Sí | `notificaciones@tu-dominio.com` | Usuario SMTP |
| `MAIL_PASSWORD` | Sí | *(app password)* | Contraseña SMTP |
| `MAIL_FROM` | Sí | `no-reply@tu-dominio.com` | Remitente visible para el cliente |
| `MAIL_SMTP_AUTH` | No | `true` | Autenticación SMTP |
| `MAIL_SMTP_STARTTLS` | No | `true` | Cifrado STARTTLS |
| `BUSINESS_ADDRESS` | No | `Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina` | Dirección mostrada en el mapa del taller |
| `BUSINESS_LAT` / `BUSINESS_LNG` | No | `-27.4472927` / `-58.9669976` | Coordenadas del taller en OpenStreetMap/Leaflet |
| `BUSINESS_MAP_ZOOM` | No | `17` | Nivel de zoom inicial del mapa |

---

## 3. Migraciones Flyway y Validación de Esquema (`V1`–`V17`)

Ubicación: `src/main/resources/db/migration/`. Al iniciar con perfil `prod`, Flyway aplica automáticamente las migraciones pendientes en orden estricto y Hibernate valida el esquema con `spring.jpa.hibernate.ddl-auto=validate`:

| Versión | Archivo | Propósito |
| :---: | :--- | :--- |
| `V1` | `V1__m01_fundacion_seguridad_cliente_usuario.sql` | Esquema base, usuarios, roles RBAC (3 roles) y vínculo cliente-usuario |
| `V2` | `V2__m02_insumos_tarifas_catalogo.sql` | Insumos base, movimientos de stock, tarifas de estampado y catálogo |
| `V3` | `V3__m04_packs_digitales_descarga.sql` | Packs digitales y auditoría de descargas |
| `V4` | `V4__m05_checkout_mercadopago_webhooks.sql` | Checkout Pro, pagos idempotentes (`mp_payment_id` único) y snapshots `BigDecimal` |
| `V5` | `V5__m08_notificaciones_email.sql` | Registro de notificaciones email asíncronas |
| `V6` | `V6__m12_editor_geometria_estampa.sql` | Persistencia de geometría y DPI del editor para taller |
| `V7` | `V7__configuracion_pago_transferencia.sql` | Datos configurables de transferencia bancaria |
| `V8` | `V8__calculadora_costos_admin.sql` | Parámetros de la calculadora interna de costos |
| `V9` | `V9__etiqueta_productos_catalogo.sql` | Etiqueta dinámica visible en catálogo por producto |
| `V10` | `V10__limpiar_tabla_legada_producto_fotos_variantes.sql` | Limpieza de tabla legada `producto_fotos_variantes` |
| `V11` | `V11__talles_opcionales_productos.sql` | Talles opcionales editables por producto |
| `V12` | `V12__precio_bajada_plancha_global.sql` | Tarifa global de bajada de plancha |
| `V12.1` | `V12.1__pedido_item_disenos_base.sql` | Tabla base de diseños por ítem previa a previsualizaciones |
| `V13` | `V13__preview_mockup_disenos.sql` | Claves de previsualización de mockup para diseños |
| `V14` | `V14__variantes_y_relaciones_jpa.sql` | Variantes de producto y relaciones entre pedidos, ítems y pagos |
| `V15` | `V15__tarifas_taza_y_categoria_productos.sql` | Categorías de productos en tarifas y soporte específico de tazas |
| `V16` | `V16__blanqueo_clave_cliente_y_auditoria.sql` | Blanqueo de clave temporal de clientes y auditoría de seguridad |
| `V17` | `V17__notificaciones_cliente_pedido.sql` | Notificaciones de estado de pedidos visibles para el cliente |

> Si existiera cualquier diferencia entre las entidades JPA y la base de datos, Hibernate abortará el arranque de forma segura antes de atender tráfico.

---

## 4. Opciones de Despliegue

### Opción A — Contenedor Docker (Recomendado)

El `Dockerfile` incluido es multi-stage (`maven:3.9-eclipse-temurin-17` $\rightarrow$ `eclipse-temurin:17-jre-jammy`) y ejecuta la aplicación con un usuario no-root (`app`), preparando `/app/data/storage` y `/app/data/designs`.

```bash
# Construir imagen productiva
docker build -t mz-sublimaciones:prod .

# Ejecutar con archivo de entorno productivo y volúmenes persistentes
docker run -d \
  --name mz-app \
  --restart unless-stopped \
  -p 127.0.0.1:8080:8080 \
  --env-file /ruta/segura/prod.env \
  -v mz-storage:/app/data/storage \
  -v mz-designs:/app/data/designs \
  mz-sublimaciones:prod
```

> Si partís de `docker-compose.yml`, adaptá los valores fijos locales (`AUTH_COOKIE_SECURE=true`, `STORAGE_PROVIDER=s3`, `MAIL_ENABLED=true`, `SPRING_PROFILES_ACTIVE=prod`) y exponé el puerto solo en `127.0.0.1:8080` detrás del proxy inverso.

### Opción B — JAR Nativo (Systemd / VPS)

```bash
# Empaquetado limpio
./mvnw clean package -DskipTests

# Arranque en producción
java -jar target/mzsublimaciones-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

### Proxy Inverso (Nginx + HTTPS)

`application-prod.properties` ya configura `server.forward-headers-strategy=framework`. Configuración recomendada en Nginx:

```nginx
location / {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    client_max_body_size 260M;
}

# HSTS progresivo tras verificar TLS completo (300s inicial -> 31536000s en régimen)
add_header Strict-Transport-Security "max-age=300; includeSubDomains" always;
```

> Alternativamente, si exponés el servidor mediante **Cloudflare Tunnel nombrado**, configurá `CLOUDFLARE_TUNNEL_TOKEN` y apuntá el túnel a `http://127.0.0.1:8080`.

---

## 5. Verificación Post-Despliegue (Smoke Checks)

1. **Salud y cabeceras de seguridad:** `GET https://tu-dominio.com/api/publico/health` $\rightarrow$ `200 OK` (`"status": "UP"`, `"service": "mz-sublimaciones"`), verificando encabezados `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy`, `Referrer-Policy`, `Permissions-Policy` y `Cross-Origin-Opener-Policy`.
2. **Tienda pública:** comprobar `/`, `/catalogo-personalizado`, `/api/publico/tarifas` y `/api/publico/carrito/cotizar`.
3. **Autenticación segura:** verificar login + cookie `Secure; HttpOnly` + `POST /api/auth/logout` con limpieza de sesión.
4. **Webhook Mercado Pago:** confirmar en el panel de Mercado Pago Developers que el webhook apunte a `https://tu-dominio.com/api/publico/mercadopago/webhook` (evento `payment`) y que responda `200 OK` ante firmas válidas.
5. **Aislamiento RBAC:** verificar que `/api/reportes/dashboard` responda `401` anónimo, `403` para `EMPLEADO` y `CLIENTE`, y `200` únicamente para `ADMIN`.
6. **App Mobile:** confirmar que la build productiva de `mobile/` apunte `EXPO_PUBLIC_API_BASE_URL` a `https://tu-dominio.com`.
