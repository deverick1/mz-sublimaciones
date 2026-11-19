# Requerimiento de Negocio — [M01] Fundación, Seguridad RBAC, Flyway & Object Storage

## 1. Ficha Técnica y Trazabilidad

| Atributo | Detalle |
| :--- | :--- |
| **ID Módulo** | `M01` |
| **Module Slug** | `v3-01-fundacion-seguridad-storage` |
| **Referencias Spec / ADR** | `RF01` (base), `RNF01`, `RNF04`, `ADR-001.2`, `ADR-001.3`, `ADR-001.4` |
| **Documentos Relacionados** | [`atdd.md`](atdd.md) · [`implementation-plan.md`](implementation-plan.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) |
| **Roles Autorizados** | `ADMIN`, `EMPLEADO`, `CLIENTE` *(se elimina `CAJERO`)* |
| **Módulo Funcional** | Infraestructura Base, Seguridad, Migraciones BD y Almacenamiento de Objetos |

---

## 2. Historias de Usuario

1. **Como** Administrador / Arquitecto del sistema,  
   **necesito** externalizar todos los secretos a variables de entorno, separar perfiles de ejecución (`dev`, `test`, `prod`), activar migraciones SQL versionadas con Flyway y contar con un puerto `ObjectStorageService` intercambiable (Local y AWS S3 compatible),  
   **para** garantizar despliegues seguros, reproducibles y sin almacenamiento Base64 en MySQL antes de salir a producción.

2. **Como** Dueño de MZ Sublimaciones,  
   **necesito** simplificar el control de acceso a **3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`)** eliminando `CAJERO`, donde el `EMPLEADO` opere taller, mostrador y caja sin acceso a reportes financieros, costos ni ganancias,  
   **para** reflejar la estructura real del negocio sin exponer información confidencial de márgenes.

3. **Como** Cliente de la tienda,  
   **necesito** registrarme e iniciar sesión con mis datos vinculados 1:1 a mi perfil de `Cliente` y recibiendo una cookie `HttpOnly` además del JWT,  
   **para** que mi historial, pedidos y futuras descargas digitales queden protegidos contra accesos de terceros (anti-IDOR) sin exponer credenciales en URLs.

---

## 3. Criterios de Aceptación

1. **CA-01 (Configuración por Perfiles, Secretos y Flyway):**
   - `application.properties` no debe contener credenciales reales de Mercado Pago, claves JWT ni contraseñas hardcodeadas; todos los secretos se resuelven vía variables de entorno documentadas en `.env.example`.
   - Deben existir perfiles `dev`, `test` (`src/test/resources/application-test.properties`) y `prod` (`ddl-auto=validate`).
   - Flyway debe quedar habilitado en el proyecto (`flyway-core` + `flyway-mysql`) con script inicial idempotente `V1__m01_fundacion_seguridad_cliente_usuario.sql`.

2. **CA-02 (RBAC Estricto de 3 Roles — Sin `CAJERO`):**
   - El rol `CAJERO` debe eliminarse completamente de `Rol`, `DataSeeder`, `SecurityConfig`, frontend (`dashboard.js`, `admin.css`) y tests (`SecurityAccessTest`), migrando en BD cualquier registro legado `CAJERO` $\rightarrow$ `EMPLEADO`.
   - Usuarios anónimos reciben `401 Unauthorized` en endpoints protegidos (`/api/pedidos/**`, `/api/pagos/**`, `/api/clientes/**`, `/api/insumos/**`, `/api/reportes/**`, `/api/admin/**`, `/api/cliente/**`).
   - `EMPLEADO` recibe `200` en `/api/pedidos`, `/api/pagos`, `/api/clientes` y `403 Forbidden` en `/api/insumos`, `/api/reportes/financiero`, `/api/admin/**`.
   - `CLIENTE` recibe `200` en `/api/cliente/datos` y `403 Forbidden` en todos los endpoints administrativos internos.
   - `ADMIN` accede con `200 OK` a todas las APIs administrativas.

3. **CA-03 (Autenticación Dual JWT + Cookie `HttpOnly` y Logout):**
   - `POST /api/auth/login` y `POST /api/auth/registro` devuelven `AuthResponse` JSON (`token`, `nombre`, `rol`) y además establecen la cookie `MZ_AUTH_TOKEN` con flags `HttpOnly`, `SameSite=Lax`, `Path=/` (y `Secure=true` cuando `app.security.cookie-secure=true`).
   - `POST /api/auth/logout` limpia la cookie estableciendo `Max-Age=0` y valor vacío.

4. **CA-04 (Resolución de Token y Resiliencia en `JwtAuthFilter`):**
   - `JwtAuthFilter` resuelve el JWT priorizando el header `Authorization: Bearer <token>` y usando la cookie `MZ_AUTH_TOKEN` como fallback automático cuando no hay header.
   - Un token vencido, malformado o con firma inválida (tanto en header como en cookie) limpia el contexto de seguridad y permite que Spring Security responda `401 Unauthorized` en JSON, nunca `500`.

5. **CA-05 (Registro Transaccional y Vínculo `Usuario <-> Cliente`):**
   - `AuthService.registrar()` se ejecuta dentro de `@Transactional`, guarda `telefono` en `Usuario`, normaliza `email` (`trim().toLowerCase()`) y valida nombre obligatorio, formato de email y contraseña de al menos 6 caracteres (`400 Bad Request`).
   - Si el email ya existe en `usuarios` (case-insensitive), responde `409 Conflict` con el mensaje `"El email ya está registrado"`.
   - Si existe previamente un `Cliente` walk-in/mostrador con el mismo email y `usuario_id IS NULL`, reconcilia y vincula ese `Cliente` existente con el nuevo `Usuario` en lugar de crear un cliente duplicado.

6. **CA-06 (`ObjectStorageService` Local y S3 con Streaming):**
   - Existe el puerto `ObjectStorageService` con implementaciones `LocalObjectStorageService` (`app.storage.provider=local`) y `S3ObjectStorageService` (`app.storage.provider=s3` usando AWS SDK v2 `S3Client`).
   - Soporta subida (`upload(StorageVisibility, String folder, String originalFilename, String contentType, InputStream content, long contentLength)`), descarga streaming (`openStream(String key)` retornando `StoredObject` `AutoCloseable`) y borrado idempotente (`deleteIfExists(String key)`).
   - Segrega estrictamente los objetos bajo los prefijos `public/<folder>/<uuid>.<ext>` y `private/<folder>/<uuid>.<ext>`.

7. **CA-07 (Seguridad Anti-Path-Traversal y Visibilidad en Storage):**
   - Cualquier intento de lectura, borrado o resolución con claves manipuladas (`..`, `\`, rutas absolutas `/...`, o prefijos fuera de `public/` y `private/`) lanza `IllegalArgumentException`.
   - `resolvePublicUrl(String key)` retorna `Optional.empty()` para cualquier objeto bajo `private/` y retorna la URL pública configurada únicamente para claves bajo `public/`.

---

## 4. Reglas de Negocio Derivadas y Condiciones de Borde

* **RN-01 (Unicidad de Email Case-Insensitive):** Dos cuentas no pueden compartir email aun variando mayúsculas/minúsculas; la verificación y almacenamiento normalizan a minúsculas sin espacios externos.
* **RN-02 (Reconciliación 1:1 `Usuario <-> Cliente`):** Un cliente atendido primero en mostrador por email hereda su historial al registrarse en la web, vinculando `clientes.usuario_id` con `usuarios.id`. Si el `Cliente` encontrado ya estuviera vinculado a otro `Usuario`, se aborta con `409 Conflict`.
* **RN-03 (Segregación Público/Privado en Object Storage):** Ningún diseño de cliente ni futuro pack digital bajo `private/` puede ser expuesto mediante `PublicStorageController` ni mediante `resolvePublicUrl()`.
* **RN-04 (Idempotencia de Borrado):** `deleteIfExists(key)` sobre una clave válida que ya no existe en disco o S3 no debe lanzar error.
* **RN-05 (Prioridad Bearer sobre Cookie):** Si una solicitud incluye ambos (`Authorization: Bearer` y cookie `MZ_AUTH_TOKEN`), prevalece el header `Authorization`.
* **RN-06 (Bloqueo Financiero a `EMPLEADO`):** `EMPLEADO` mantiene acceso operativo a pedidos/pagos/clientes, pero nunca a `/api/reportes/**`, `/api/admin/**` ni CRUD de `/api/insumos/**`.
* **RN-07 (Retrocompatibilidad de `DisenoStorage` en `M01`):** Durante `M01` se mantiene operativa la interfaz `DisenoStorage` para que `DisenoServiceTest` y el flujo previo sigan pasando sin regresiones hasta su migración en `M03`.

---

## 5. Requerimientos No Funcionales y Restricciones Técnicas

1. **Retrocompatibilidad de Suite Actual:** Los **125 tests existentes** (con el ajuste esperado de `SecurityAccessTest` al eliminar `CAJERO`) deben permanecer 100% en verde tras finalizar `M01`.
2. **Sin Credenciales en Control de Versiones:** Los valores actuales de `MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET` y `jwt.secret` en `application.properties` deben eliminarse del código versionado y **rotarse manualmente en Mercado Pago antes del despliegue a producción**.
3. **Zero-Buffering en Storage:** `ObjectStorageService` opera con `InputStream` para permitir en módulos posteriores (`M03`/`M04`) la carga y descarga de archivos pesados sin cargarlos completos en memoria heap.
