# Plan de Implementación Técnica — [M01] Fundación, Seguridad RBAC, Flyway & Object Storage

**Módulo:** `M01` (`v3-01-fundacion-seguridad-storage`)  
**Estado Actual:** ⏸️ **EN ESPERA DE APROBACIÓN (STOP GATE)** — *Ningún archivo en `src/` ni `pom.xml` ha sido modificado.*  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M01)

| Componente | Estado Actual Inspeccionado | Brecha a Resolver en `M01` |
| :--- | :--- | :--- |
| [`pom.xml`](../../../pom.xml) | Carece de Flyway y de AWS SDK v2 S3 (`software.amazon.awssdk:s3`). | Agregar `flyway-core`, `flyway-mysql` y `software.amazon.awssdk:s3` (vía `bom` 2.29.x). |
| [`application.properties`](../../../src/main/resources/application.properties) | Expone `MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET`, `jwt.secret` y password MySQL en texto plano; `ddl-auto=update`; sin perfiles ni Flyway. | Externalizar secretos a env vars con defaults seguros solo en `dev`/`test`; crear `application-dev.properties`, `application-prod.properties` (`ddl-auto=validate`), `src/test/resources/application-test.properties` y `.env.example`. |
| Migraciones SQL (`db/migraciones/`) | Solo scripts manuales `V1__limpiar_esquema.sql` y `V2__fin01_pagos_y_saldos.sql`. | Configurar Flyway en `classpath:db/migration` con `baseline-on-migrate=true` y crear `V1__m01_fundacion_seguridad_cliente_usuario.sql` idempotente (`usuarios.telefono`, `clientes.usuario_id`, migración `CAJERO -> EMPLEADO`). |
| [`Rol.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Rol.java) | Incluye `ADMIN, CLIENTE, EMPLEADO, CAJERO`. | Eliminar `CAJERO` dejando exactamente `ADMIN, EMPLEADO, CLIENTE`. |
| [`DataSeeder.java`](../../../src/main/java/com/analista/mzsublimaciones/config/DataSeeder.java) | Siembra usuario `cajero@mzsublimaciones.com` con `Rol.CAJERO`. | Eliminar bloque de `CAJERO`; mantener semillas `ADMIN` y `EMPLEADO` bajo `@Profile("!prod")`. |
| [`SecurityConfig.java`](../../../src/main/java/com/analista/mzsublimaciones/config/SecurityConfig.java) | `/api/pedidos/**` incluye `"CAJERO"`, `/api/pagos/**` y `/api/clientes/**` exigen `"ADMIN", "CAJERO"`. | Reemplazar por `hasAnyRole("ADMIN", "EMPLEADO")` en `/api/pedidos/**`, `/api/pagos/**`, `/api/clientes/**`, manteniendo `/api/insumos/**`, `/api/reportes/**` y `/api/admin/**` en `ADMIN`. |
| [`JwtAuthFilter.java`](../../../src/main/java/com/analista/mzsublimaciones/Security/JwtAuthFilter.java) | Solo lee header `Authorization: Bearer`. | Leer `Authorization: Bearer` con fallback automático a cookie `MZ_AUTH_TOKEN`. |
| [`Usuario.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Usuario.java), [`Cliente.java`](../../../src/main/java/com/analista/mzsublimaciones/Model/Cliente.java) & [`ClienteRepository.java`](../../../src/main/java/com/analista/mzsublimaciones/Repository/ClienteRepository.java) | `Usuario` no tiene `telefono`; `Cliente` no tiene FK `usuario_id`; `ClienteRepository` no tiene `findByUsuarioId`. | Añadir `telefono` en `Usuario`, `@OneToOne usuario` en `Cliente` y `findByUsuarioId` en `ClienteRepository`. |
| [`AuthController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/AuthController.java) & [`AuthService.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/AuthService.java) | `AuthService` usa `RuntimeException`, no es `@Transactional`, no guarda `telefono` en `Usuario`, no vincula `Cliente.usuario` y no emite cookie `HttpOnly`; falta `/logout`. | Usar `@Transactional`, validar con `ResponseStatusException` (`400`/`409`), reconciliar `Cliente`, y emitir/limpiar cookie `HttpOnly` en `AuthController` (`/registro`, `/login`, `/logout`). |
| [`ClientePerfilController.java`](../../../src/main/java/com/analista/mzsublimaciones/Controller/ClientePerfilController.java) | Busca `Cliente` solo por email (`findByEmailIgnoreCase`), sin usar `usuario_id`. | Resolver por `findByUsuarioId(usuario.getId())` con fallback/vinculación automática por email. |
| [`LocalDisenoStorage.java`](../../../src/main/java/com/analista/mzsublimaciones/Service/LocalDisenoStorage.java) | Solo guarda `byte[]` en `./data/designs` sin soporte S3, streaming ni segregación `public/` vs `private/`. | Crear paquete `Storage` con `ObjectStorageService`, `LocalObjectStorageService`, `S3ObjectStorageService`, `PublicStorageController` y conservar `DisenoStorage` en `M01` para retrocompatibilidad. |
| [`dashboard.js`](../../../src/main/resources/static/js/dashboard.js), [`sesion.js`](../../../src/main/resources/static/js/core/sesion.js) & [`admin.css`](../../../src/main/resources/static/css/admin.css) | `dashboard.js` y `admin.css` tienen lógica y estilos de `CAJERO` y ocultan pagos/clientes a `EMPLEADO`; `sesion.js` no llama `/api/auth/logout`. | Actualizar `PERMISOS_POR_ROL` para que `EMPLEADO` vea `['pedidos', 'clientes', 'pagos']` (sin `stock` ni `reportes`), remover `CAJERO`, y llamar `/api/auth/logout` al cerrar sesión. |
| [`SecurityAccessTest.java`](../../../src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java) | Testea `CAJERO` y espera `403` de `EMPLEADO` en `/api/pagos` y `/api/clientes`. | Actualizar a matriz de 3 roles (`ADMIN`, `EMPLEADO`, `CLIENTE`) + añadir tests de cookie `HttpOnly` y tokens inválidos. |

---

## 2. Diagramas de Arquitectura

### 2.1. Autenticación Dual (Bearer + Cookie `HttpOnly`)
```mermaid
sequenceDiagram
    autonumber
    actor Client as Navegador / Cliente
    participant Ctrl as AuthController
    participant Svc as AuthService
    participant Filter as JwtAuthFilter
    participant API as Endpoint Protegido (/api/cliente/**)

    Client->>Ctrl: POST /api/auth/login (email, password)
    Ctrl->>Svc: login(request)
    Svc-->>Ctrl: AuthResponse(token, nombre, rol)
    Ctrl-->>Client: 200 OK + JSON + Set-Cookie: MZ_AUTH_TOKEN=jwt (HttpOnly, SameSite=Lax)

    Client->>Filter: GET /api/cliente/datos (Cookie MZ_AUTH_TOKEN o Bearer)
    Filter->>Filter: resolverToken() -> 1. Header Bearer, 2. Cookie MZ_AUTH_TOKEN
    Filter->>Filter: Validar firma/expiración -> SecurityContextHolder
    Filter->>API: Request autenticado con UsuarioDetails
    API-->>Client: 200 OK
```

### 2.2. Segregación y Proveedores de `ObjectStorageService`
```mermaid
flowchart LR
    APP["Servicios / Controladores"] --> PORT["ObjectStorageService (Interfaz)"]
    PORT -->|"app.storage.provider=local (dev/test)"| LOCAL["LocalObjectStorageService (./data/storage)"]
    PORT -->|"app.storage.provider=s3 (prod)"| S3["S3ObjectStorageService (AWS SDK v2 S3Client)"]

    LOCAL --> PUB["public/... -> PublicStorageController (/storage/public/**)"]
    LOCAL --> PRIV["private/... -> Solo streaming autenticado (resolvePublicUrl = empty)"]
    S3 --> S3PUB["public/... -> CDN / S3 Public URL"]
    S3 --> S3PRIV["private/... -> Solo streaming autenticado (resolvePublicUrl = empty)"]
```

---

## 3. Plan de Ejecución TDD por Fases (Post-Aprobación)

### Fase 2: TDD RED (Tests Primero bajo Patrón AAA)
Antes de editar código en `src/main/` o `pom.xml`, se escribirán/actualizarán los siguientes tests con bloques explícitos `// ARRANGE`, `// ACT`, `// ASSERT`, nomenclatura `should..._when...()`, `@ParameterizedTest` y `assertThrows` validando `HttpStatus` + mensaje:
1. `src/test/java/com/analista/mzsublimaciones/SecurityAccessTest.java` (actualizado a 3 roles + tests de cookie `HttpOnly` y token inválido en header/cookie).
2. `src/test/java/com/analista/mzsublimaciones/AuthServiceTest.java` (nuevo: registro válido, reconciliación walk-in, conflicto `409` case-insensitive, validaciones `400`).
3. `src/test/java/com/analista/mzsublimaciones/AuthControllerTest.java` (nuevo `@WebMvcTest`: `Set-Cookie: MZ_AUTH_TOKEN` en `/login` y `/registro`, expiración en `/logout`).
4. `src/test/java/com/analista/mzsublimaciones/LocalObjectStorageServiceTest.java` (nuevo: subida/streaming público y privado, URL pública vs vacía en privado, borrado idempotente, rechazo Path Traversal).
5. `src/test/java/com/analista/mzsublimaciones/S3ObjectStorageServiceTest.java` (nuevo con Mockito `S3Client`: `PutObjectRequest`, `GetObjectRequest`, `DeleteObjectRequest`, resolución de URL).

* **Comando de Evidencia RED:**
  ```powershell
  ./mvnw.cmd test "-Dtest=AuthServiceTest,AuthControllerTest,LocalObjectStorageServiceTest,S3ObjectStorageServiceTest,SecurityAccessTest"
  ```

### Fase 3: TDD GREEN (Implementación Mínima Viable)
1. **Dependencias (`pom.xml`):** Añadir `org.flywaydb:flyway-core`, `org.flywaydb:flyway-mysql` y `software.amazon.awssdk:s3` (gestionado por `software.amazon.awssdk:bom`).
2. **Perfiles, `.env.example` y Flyway:**
   - Limpiar secretos de `application.properties`, habilitar `spring.flyway.enabled=true`, `spring.flyway.locations=classpath:db/migration`, `spring.flyway.baseline-on-migrate=true`.
   - Crear `application-dev.properties`, `application-prod.properties` (`ddl-auto=validate`, `cookie-secure=true`), `src/test/resources/application-test.properties` y `.env.example`.
   - Crear `src/main/resources/db/migration/V1__m01_fundacion_seguridad_cliente_usuario.sql` idempotente (crea columnas `usuarios.telefono` y `clientes.usuario_id` si no existen, agrega FK/índice único cuando aplica y convierte cualquier `rol = 'CAJERO'` a `'EMPLEADO'`).
3. **Paquete `com.analista.mzsublimaciones.Storage`:**
   - Implementar `StorageVisibility`, `ObjectUploadResult`, `StoredObject`, `StorageProperties`, `ObjectStorageService`, `LocalObjectStorageService`, `S3ObjectStorageService`, `S3StorageConfig` y `PublicStorageController` (`GET /storage/public/**` sirviendo solo prefijo `public/` en modo local y bloqueando cualquier traversal).
4. **Seguridad, Roles y Vínculo Cliente:**
   - Actualizar `Rol` (`ADMIN`, `EMPLEADO`, `CLIENTE`), `DataSeeder`, `SecurityConfig`, `JwtAuthFilter`, `Usuario`, `Cliente`, `ClienteRepository`, `AuthService`, `AuthController` y `ClientePerfilController`.
   - Actualizar `dashboard.js`, `sesion.js` y `admin.css` eliminando `CAJERO`, habilitando vistas operativas a `EMPLEADO` (`pedidos`, `clientes`, `pagos`) y llamando a `POST /api/auth/logout` en logout.

### Fase 4: TDD REFACTOR & Cierre de Módulo
1. Revisar eliminación de código duplicado (helper de cookie compartida en `AuthController`, validación centralizada de claves en storage, limpieza de imports).
2. Ejecutar la suite completa (incluyendo `ViewRenderingTest` que valida sintaxis JS con `node --check`):
   ```powershell
   ./mvnw.cmd test
   ```
3. Crear `docs/requirements/v3-01-fundacion-seguridad-storage/walkthrough.md` con evidencia real de pruebas.
4. Actualizar [`docs/ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md) marcando `M01` como `✅ Completado`.

---

## 4. Riesgos y Mitigaciones

| Riesgo | Impacto | Mitigación |
| :--- | :--- | :--- |
| Base de datos `mz_2026` preexistente con tablas creadas por Hibernate (`ddl-auto=update`) | Flyway fallaría si intenta correr sobre esquema no vacío sin baseline o si ejecuta `ALTER TABLE` no idempotente. | Activar `spring.flyway.baseline-on-migrate=true` y escribir `V1__m01...sql` consultando `information_schema` antes de alterar columnas/constraints. |
| Tests en entorno sin MySQL o sin AWS S3 | Fallos de conexión al levantar `SpringBootTest` o intentar conectar a S3. | `S3StorageConfig` condicional a `app.storage.provider=s3`; en `M01` mantener `application.properties` compatible con la config de tests actual y validar `S3ObjectStorageService` con mocks de `S3Client`. |
| Ruptura de `DisenoServiceTest` existente | `DisenoService` usa `DisenoStorage`. | Conservar `DisenoStorage` / `LocalDisenoStorage` intactos durante `M01` y migrar `DisenoService` a `ObjectStorageService` recién en `M03`. |
| Credenciales reales de Mercado Pago ya presentes en el historial de Git | Exposición de token si no se rota. | Eliminarlas de `application.properties` en `M01` y dejar aviso explícito al dueño para rotar Access Token y Webhook Secret en el panel de Mercado Pago. |
