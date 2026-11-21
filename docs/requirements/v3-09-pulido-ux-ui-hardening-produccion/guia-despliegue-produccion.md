# Guía de Despliegue a Producción — MZ Sublimaciones v3.1

**Módulo:** `M09` (`v3-09-pulido-ux-ui-hardening-produccion`)  
**Perfil Activo Recomendado:** `prod` (`--spring.profiles.active=prod`)  
**Stack:** Java 17+ · Spring Boot 3.5.14 · MySQL 8+ · Flyway (`V1`–`V5`) · Object Storage S3 Compatible · Mercado Pago Checkout Pro · SMTP `@Async`

---

## 1. Checklist Previo de Seguridad (Rotación Obligatoria)

Antes de levantar la instancia en producción:
1. **Generar un `JWT_SECRET` nuevo** criptográficamente aleatorio de al menos 64 caracteres (`openssl rand -base64 48`). Nunca reutilizar secretos usados en desarrollo/tests.
2. **Rotar credenciales en el Panel de Mercado Pago** si se utilizaron tokens de prueba/previos, configurando `MERCADOPAGO_ACCESS_TOKEN` productivo, `MERCADOPAGO_WEBHOOK_SECRET` y `MERCADOPAGO_SANDBOX=false`.
3. **Verificar usuario MySQL dedicado** con permisos limitados a la base productiva (no usar `root`/`root` en producción).
4. **Activar HTTPS/TLS en el Proxy Inverso** (Nginx/Caddy/Cloudflare) para habilitar `AUTH_COOKIE_SECURE=true` en cookies `HttpOnly`.

---

## 2. Variables de Entorno de Producción

| Variable | Obligatoria | Ejemplo / Valor Recomendado | Propósito |
| :--- | :---: | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Sí | `prod` | Activa `application-prod.properties` (`ddl-auto=validate`, caché Thymeleaf, S3) |
| `SERVER_PORT` | No | `8080` | Puerto HTTP interno detrás del proxy |
| `DB_URL` | Sí | `jdbc:mysql://host:3306/mz_prod?useSSL=true&serverTimezone=America/Argentina/Buenos_Aires` | URL JDBC MySQL 8 |
| `DB_USER` | Sí | `mz_app` | Usuario MySQL |
| `DB_PASSWORD` | Sí | *(secreto)* | Contraseña MySQL |
| `JWT_SECRET` | Sí | *(mínimo 32 bytes base64)* | Clave de firma HS256 JWT / Cookie `HttpOnly` |
| `JWT_EXPIRATION_MS` | No | `86400000` | Vigencia del token (24h por defecto) |
| `AUTH_COOKIE_SECURE` | Sí | `true` | Marca cookie `MZ_AUTH_TOKEN` como `Secure` sobre HTTPS |
| `APP_BASE_URL` | Sí | `https://tu-dominio.com` | URL base pública para `back_urls` de Checkout Pro |
| `MERCADOPAGO_ACCESS_TOKEN` | Sí | `APP_USR-...` | Token privado de API Mercado Pago |
| `MERCADOPAGO_WEBHOOK_SECRET` | Sí | *(secreto webhook MP)* | Clave HMAC-SHA256 de validación `/api/publico/mercadopago/webhook` |
| `MERCADOPAGO_SANDBOX` | Sí | `false` | Usa `init_point` productivo (`true` solo en staging/sandbox) |
| `STORAGE_PROVIDER` | Sí | `s3` | Activa `S3ObjectStorageService` (S3/R2/MinIO/Spaces) |
| `STORAGE_S3_ENDPOINT` | Según S3 | `https://<account>.r2.cloudflarestorage.com` | Endpoint S3 compatible (vacío para AWS S3 estándar) |
| `STORAGE_S3_REGION` | Sí | `us-east-1` (o `auto` en R2) | Región del bucket |
| `STORAGE_S3_BUCKET` | Sí | `mz-sublimaciones-prod` | Bucket S3 destino |
| `STORAGE_S3_ACCESS_KEY` | Sí | *(access key)* | Credencial S3 |
| `STORAGE_S3_SECRET_KEY` | Sí | *(secret key)* | Credencial secreta S3 |
| `STORAGE_S3_PATH_STYLE` | No | `true` (MinIO/local) / `false` (AWS/R2) | Path-style vs virtual-host S3 |
| `MAIL_ENABLED` | Sí | `true` | Habilita despacho SMTP real `@Async` |
| `MAIL_HOST` | Sí | `smtp.proveedor.com` | Servidor SMTP |
| `MAIL_PORT` | Sí | `587` | Puerto SMTP |
| `MAIL_USERNAME` | Sí | `notificaciones@tu-dominio.com` | Usuario SMTP |
| `MAIL_PASSWORD` | Sí | *(app password SMTP)* | Credencial SMTP |
| `MAIL_FROM` | Sí | `no-reply@tu-dominio.com` | Remitente mostrado al cliente |
| `MAIL_SMTP_AUTH` | No | `true` | Autenticación SMTP |
| `MAIL_SMTP_STARTTLS` | No | `true` | Cifrado STARTTLS SMTP |
| `MAX_UPLOAD_FILE_SIZE` | No | `250MB` | Límite máximo por archivo (diseños/packs `.rar`) |
| `MAX_UPLOAD_REQUEST_SIZE` | No | `260MB` | Límite máximo por request multipart |

---

## 3. Migraciones Flyway y Validación de Esquema (`V1`–`V5`)

Al arrancar con `--spring.profiles.active=prod`:
- Flyway valida y aplica automáticamente en orden:
  1. `V1__m01_fundacion_seguridad_cliente_usuario.sql` (RBAC 3 roles, `clientes.usuario_id`)
  2. `V2__m02_insumos_tarifas_catalogo.sql` (`insumos_base`, `tarifas_estampado` 3.4 A/B, `movimientos_stock`, `productos`)
  3. `V3__m04_packs_digitales_descarga.sql` (packs digitales y auditoría de descargas)
  4. `V4__m05_checkout_mercadopago_webhooks.sql` (snapshots `BigDecimal`, `detalle_pedido_archivos`, `uk_pagos_mp_payment_id`)
  5. `V5__m08_notificaciones_email.sql` (`notificaciones_email` e índices)
- Hibernate corre con **`spring.jpa.hibernate.ddl-auto=validate`**: si alguna columna o tabla difiere, el arranque aborta de forma segura antes de atender tráfico.

---

## 4. Compilación, Arranque y Proxy Inverso (Nginx + HTTPS)

```bash
# Empaquetado limpio
./mvnw.cmd clean package -DskipTests

# Arranque en producción
java -jar target/mzsublimaciones-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Configuración recomendada en **Nginx** delante de Spring Boot (`server.forward-headers-strategy=framework` ya activado en `prod`):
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

---

## 5. Verificación Post-Despliegue (Smoke Checks)

1. `GET https://tu-dominio.com/api/publico/health` $\rightarrow$ `200 OK` (`"status": "UP"`, `"version": "3.1"`), verificando encabezados `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Content-Security-Policy: frame-ancestors 'none'`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy`.
2. Verificar tienda pública `/`, `/catalogo-personalizado`, `/api/publico/tarifas` y cálculo de carrito `/api/publico/carrito/cotizar`.
3. Verificar login + cookie `Secure; HttpOnly` + `POST /api/auth/logout` con `Clear-Site-Data`.
4. Verificar URL webhook en Mercado Pago apuntando a `https://tu-dominio.com/api/publico/mercadopago/webhook`.
5. Confirmar acceso restringido: `/api/reportes/dashboard` debe responder `401` anónimo, `403` para `EMPLEADO`/`CLIENTE`, y `200` únicamente para `ADMIN`.
