# Guía de Desarrollo Local — MZ Sublimaciones

Guía práctica para levantar el backend, la base de datos, las pruebas automatizadas y la app móvil en tu máquina de desarrollo.

---

## 1. Requisitos Previos

- **Opción Docker (recomendada):** Docker Desktop (con Docker Compose v2).
- **Opción local nativa:**
  - **JDK 17+**
  - **MySQL 8+** ejecutándose localmente
- **App Mobile (`mobile/`):** Node.js 20+ y npm (más **Expo Go** en tu celular o emulador Android/iOS).
- **Opcional (pruebas con webhooks de Mercado Pago o acceso remoto):** `cloudflared` (`scoop install cloudflared` en Windows).

---

## 2. Opción A — Arrancar todo con Docker Compose (Recomendado)

Levanta MySQL `8.4` y la aplicación Spring Boot con volúmenes persistentes para base de datos, almacenamiento y diseños.

### Paso 1: Crear el archivo `.env`
Copiá la plantilla `.env.example` en la raíz del proyecto y reemplazá todos los valores marcados como `CAMBIAR_...`:

```powershell
# Windows (PowerShell)
Copy-Item .env.example .env
```

```bash
# Linux / macOS
cp .env.example .env
```

Variables obligatorias para Docker Compose en `.env`:
- `MYSQL_PASSWORD`
- `MYSQL_ROOT_PASSWORD`
- `JWT_SECRET` (mínimo 32 caracteres aleatorios)

> **Importante:** Nunca subas `.env` a Git (ya está excluido en `.gitignore`).

### Paso 2: Construir la imagen local y levantar servicios
```powershell
docker build -t mz-sublimaciones:local .
docker compose up -d
```

El contenedor `mz-app` espera automáticamente a que `mz-mysql` pase su *healthcheck*, ejecuta las migraciones Flyway (`V1`–`V17`) y expone la web en **`http://localhost:8080`**.

### Comandos útiles de Docker
```powershell
# Ver logs de la aplicación en tiempo real
docker compose logs -f app

# Detener los contenedores conservando los datos
docker compose down

# Reconstruir la imagen tras cambios de código
docker build -t mz-sublimaciones:local .
docker compose up -d --force-recreate app
```

---

## 3. Opción B — Ejecutar el Backend Localmente (Maven + MySQL 8)

El perfil activo por defecto es `dev` (`spring.profiles.default=dev`), definido en `src/main/resources/application-dev.properties`.

### Paso 1: Preparar la base de datos MySQL
Asegurate de tener la base `mz_2026` creada en tu servidor MySQL local:

```sql
CREATE DATABASE IF NOT EXISTS mz_2026
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Por defecto en perfil `dev`, Spring Boot se conecta a `jdbc:mysql://localhost:3306/mz_2026` con `DB_USER=root` y `DB_PASSWORD=root`. Si usás otras credenciales, exportá `DB_URL`, `DB_USER` y `DB_PASSWORD` antes de iniciar.

### Paso 2: Iniciar Spring Boot
```powershell
# Windows (PowerShell)
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
./mvnw spring-boot:run
```

Al arrancar, Flyway aplica automáticamente todas las migraciones ubicadas en `src/main/resources/db/migration/` (`V1`–`V17`) y Hibernate valida el esquema (`ddl-auto=validate`).

- **Tienda pública:** `http://localhost:8080/`
- **Panel de gestión:** `http://localhost:8080/admin`
- **Health check:** `http://localhost:8080/api/publico/health`

---

## 4. Usuarios Iniciales de Desarrollo (`DataSeeder`)

En cualquier perfil distinto de `prod` (`@Profile("!prod")`), el sistema crea automáticamente dos usuarios de prueba si todavía no existen en la base:

| Rol | Email | Contraseña por defecto | Variable para personalizar |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin@mzsublimaciones.com` | `Admin1234` | `SEED_ADMIN_PASSWORD` |
| `EMPLEADO` | `empleado@mzsublimaciones.com` | `Empleado1234` | `SEED_EMPLEADO_PASSWORD` |

> En el perfil `prod`, `DataSeeder` **no se ejecuta**.

---

## 5. Pruebas de Mercado Pago y Acceso desde Celular (Cloudflare Tunnel)

Si necesitás recibir webhooks reales de Mercado Pago o abrir la tienda desde otro dispositivo fuera de tu red local, el repositorio incluye `scripts/tunel-cloudflare.ps1`:

```powershell
# Inicia un Quick Tunnel HTTPS apuntando a http://localhost:8080
.\scripts\tunel-cloudflare.ps1
```

Al obtener la URL pública (`https://<subdominio>.trycloudflare.com`), iniciá el backend con esa URL en `APP_BASE_URL` (y tus credenciales de prueba en `MERCADOPAGO_ACCESS_TOKEN` / `MERCADOPAGO_WEBHOOK_SECRET`) para que las `back_urls` y el webhook `/api/publico/mercadopago/webhook` funcionen correctamente.

---

## 6. App Mobile (`mobile/`)

Para ejecutar la aplicación móvil en Expo junto al backend local:

```powershell
cd mobile
npm install
Copy-Item .env.example .env.local
```

Editá `mobile/.env.local` y colocá la **IP LAN de tu PC** (nunca `localhost` si probás en un celular físico) o la URL del túnel HTTPS:

```env
EXPO_PUBLIC_API_BASE_URL=http://192.168.1.20:8080
```

Luego iniciá Expo:

```powershell
npm start
```

Para más detalles de scripts, estructura y pruebas de la app móvil, consultá [`mobile/README.md`](../../mobile/README.md).

---

## 7. Almacenamiento Local en Desarrollo

Con `STORAGE_PROVIDER=local` y `DESIGN_STORAGE_PROVIDER=local` (valores por defecto en `dev`):
- **`./data/storage`:** Portadas de catálogo (`public/`) y packs digitales/archivos privados (`private/`).
- **`./data/designs`:** Diseños temporales adjuntos a pedidos (se limpian automáticamente a los 7 días de entrar a producción).

Ambos directorios están excluidos de Git en `.gitignore`.

---

## 8. Ejecutar Pruebas Automatizadas

### Backend (JUnit 5 + Maven)
```powershell
# Suite completa (PowerShell)
.\mvnw.cmd test

# Ejecutar clases específicas (usar comillas en PowerShell)
.\mvnw.cmd test "-Dtest=ViewRenderingTest,FrontendDesignSystemYPerfilTest"
```

### App Mobile (Jest + TypeScript)
```powershell
cd mobile
npm test
npm run typecheck
npm run lint
```
