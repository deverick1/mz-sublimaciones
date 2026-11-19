# Guía de Verificación y Walkthrough de Aceptación — [M01] Fundación, Seguridad RBAC, Flyway & Object Storage

**Módulo:** `M01` (`v3-01-fundacion-seguridad-storage`)  
**Documentos Relacionados:**  
- [`requirement.md`](requirement.md)  
- [`atdd.md`](atdd.md)  
- [`implementation-plan.md`](implementation-plan.md)  
- [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Matriz de Aceptación y Checklist de Criterios

| Criterio / Regla | Descripción | Evidencia Implementada | Estado |
| :---: | :--- | :--- | :---: |
| **CA-01** | Perfiles, externalización de secretos y Flyway | Secretos removidos de `application.properties`, creados `application-dev.properties`, `application-prod.properties` (`ddl-auto=validate`), `application-test.properties`, `.env.example` y migración idempotente `V1__m01_fundacion_seguridad_cliente_usuario.sql` (aplicada con éxito sobre `mz_2026`). | ✅ Verificado |
| **CA-02** | RBAC estricto de 3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`) | Eliminado `CAJERO` de `Rol`, `DataSeeder`, `SecurityConfig`, `dashboard.js`, `admin.css` y `SecurityAccessTest`. `EMPLEADO` habilitado en `/api/pedidos`, `/api/pagos`, `/api/clientes` y bloqueado (`403`) en `/api/insumos` y `/api/reportes/financiero`. | ✅ Verificado |
| **CA-03** | Autenticación dual JWT + Cookie `HttpOnly` y `/logout` | `AuthController` emite `Set-Cookie: MZ_AUTH_TOKEN=...; Path=/; HttpOnly; SameSite=Lax` (con `Secure` configurable) en `/login` y `/registro`, y expira la cookie con `Max-Age=0` en `POST /api/auth/logout`. | ✅ Verificado |
| **CA-04** | Resolución Bearer + Cookie en `JwtAuthFilter` | `JwtAuthFilter` prioriza `Authorization: Bearer`, usa `MZ_AUTH_TOKEN` como fallback, y limpia el contexto sin provocar HTTP 500 ante tokens expirados o manipulados. | ✅ Verificado |
| **CA-05 / RN-01 / RN-02** | Registro transaccional y vínculo `Usuario <-> Cliente` | `AuthService.registrar()` con `@Transactional`, validaciones `400`/`409`, persistencia de `Usuario.telefono` y vínculo `Cliente.usuario` (`clientes.usuario_id`), reconciliando clientes walk-in previos por email sin duplicar. | ✅ Verificado |
| **CA-06 / RN-04** | `ObjectStorageService` Local y S3 por streaming | Creado paquete `Storage` con `LocalObjectStorageService` (local) y `S3ObjectStorageService` (AWS SDK v2 `S3Client`), `InputStream`/`StoredObject`, prefijos `public/` y `private/`, `PublicStorageController` y borrado idempotente. | ✅ Verificado |
| **CA-07 / RN-03** | Seguridad Anti-Path-Traversal y visibilidad privada | `StorageKeyValidator` bloquea `..`, `\`, rutas absolutas y prefijos inválidos lanzando `IllegalArgumentException`; `resolvePublicUrl()` retorna `Optional.empty()` para cualquier objeto en `private/`. | ✅ Verificado |

---

## 2. Evidencia de Ciclo TDD (RED $\rightarrow$ GREEN $\rightarrow$ Suite Completa)

### Fase 2 — Evidencia RED (antes de implementar `src/main/` ni `pom.xml`)
```powershell
./mvnw.cmd test "-Dtest=AuthServiceTest,AuthControllerTest,LocalObjectStorageServiceTest,S3ObjectStorageServiceTest,SecurityAccessTest"
```
* **Resultado:** `exit code 1` (`BUILD FAILURE` en `testCompile`) con 23 errores por paquetes `com.analista.mzsublimaciones.Storage` y `software.amazon.awssdk.*` aún no implementados.

### Fase 3 & 4 — Evidencia GREEN y Suite Completa
```powershell
node --check src/main/resources/static/js/dashboard.js
node --check src/main/resources/static/js/core/sesion.js
./mvnw.cmd test "-Dtest=AuthServiceTest,AuthControllerTest,LocalObjectStorageServiceTest,S3ObjectStorageServiceTest,SecurityAccessTest"
./mvnw.cmd test
```
* **Suite `M01`:** **47 tests ejecutados**, 0 fallos, 0 errores, 0 omitidos (`AuthControllerTest`: 4, `AuthServiceTest`: 6, `LocalObjectStorageServiceTest`: 7, `S3ObjectStorageServiceTest`: 6, `SecurityAccessTest`: 24).
* **Suite Completa del Proyecto:** **152 tests ejecutados**, 0 fallos, 0 errores, 0 omitidos (`BUILD SUCCESS` en 15.221 s), incluyendo migración automática `Flyway` de `mz_2026` a versión `v1` y validación de sintaxis JS en `ViewRenderingTest`.

---

## 3. Archivos Creados y Modificados en `M01`

### Infraestructura, Dependencias y Migraciones
* [`pom.xml`](../../../pom.xml) (`flyway-core`, `flyway-mysql`, BOM AWS SDK v2 `2.29.52` + `s3`)
* [`.env.example`](../../../.env.example)
* [`application.properties`](../../../src/main/resources/application.properties)
* [`application-dev.properties`](../../../src/main/resources/application-dev.properties)
* [`application-prod.properties`](../../../src/main/resources/application-prod.properties)
* [`application-test.properties`](../../../src/test/resources/application-test.properties)
* [`V1__m01_fundacion_seguridad_cliente_usuario.sql`](../../../src/main/resources/db/migration/V1__m01_fundacion_seguridad_cliente_usuario.sql)

### Paquete `Storage`
* [`StorageVisibility.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/StorageVisibility.java)
* [`ObjectUploadResult.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/ObjectUploadResult.java)
* [`StoredObject.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/StoredObject.java)
* [`StorageProperties.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/StorageProperties.java)
* [`ObjectStorageService.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/ObjectStorageService.java)
* [`StorageKeyValidator.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/StorageKeyValidator.java)
* [`LocalObjectStorageService.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/LocalObjectStorageService.java)
* [`S3ObjectStorageService.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/S3ObjectStorageService.java)
* [`StorageConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/StorageConfig.java)
* [`PublicStorageController.java`](../../../src/main/java/com/analista/mzsublimaciones/Storage/PublicStorageController.java)

### Seguridad, Modelos y Frontend
* [`Rol.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Rol.java) · [`Usuario.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Usuario.java) · [`Cliente.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Cliente.java)
* [`ClienteRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/ClienteRepository.java)
* [`DataSeeder.java`](../../../src/main/java/com/analista/mzsublimaciones/config/DataSeeder.java) · [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) · [`JwtAuthFilter.java`](../../../src/main/java/com/analista/mzsublimaciones/Security/JwtAuthFilter.java)
* [`AuthService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/AuthService.java) · [`AuthController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/AuthController.java) · [`ClientePerfilController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/ClientePerfilController.java)
* [`dashboard.js`](../../../src/main/resources/static/js/dashboard.js) · [`sesion.js`](../../../src/main/resources/static/js/core/sesion.js) · [`admin.css`](../../../src/main/resources/static/css/admin.css)

### Suites de Prueba AAA
* [`SecurityAccessTest.java`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java)
* [`AuthServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/AuthServiceTest.java)
* [`AuthControllerTest.java`](../../../src/test/java/com/analista/mzsublimaciones/AuthControllerTest.java)
* [`LocalObjectStorageServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/LocalObjectStorageServiceTest.java)
* [`S3ObjectStorageServiceTest.java`](../../../src/test/java/com/analista/mzsublimaciones/S3ObjectStorageServiceTest.java)

---

> [!WARNING]
> **Acción Manual Requerida Antes de Producción:** Las credenciales previas de Mercado Pago (`MERCADOPAGO_ACCESS_TOKEN` y `MERCADOPAGO_WEBHOOK_SECRET`) fueron removidas de `application.properties`, pero estuvieron versionadas en commits anteriores del historial de Git. **Deben rotarse en el panel de desarrolladores de Mercado Pago** antes de pasar a producción.
