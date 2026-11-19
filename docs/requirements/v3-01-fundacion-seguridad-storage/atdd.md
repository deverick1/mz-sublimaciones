# Especificación ATDD y Contratos de Prueba — [M01] Fundación, Seguridad RBAC, Flyway & Object Storage

**Módulo:** `M01` (`v3-01-fundacion-seguridad-storage`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M01] Fundación de Seguridad RBAC (3 Roles), Cookie HttpOnly, Vínculo Cliente y Object Storage
  Como equipo de MZ Sublimaciones
  Quiero contar con una base segura de roles, autenticación dual, migraciones Flyway y almacenamiento de objetos Local/S3
  Para construir el resto de los módulos del MVP v3.1 listos para producción sin deuda técnica ni secretos expuestos

  # ============================================================================
  # BLOQUE A: RBAC DE 3 ROLES Y COOKIE HTTP-ONLY (CA-02, CA-03, CA-04)
  # ============================================================================

  @seguridad @rbac @edge-case
  Esquema del escenario: Usuario anónimo es rechazado con 401 en APIs protegidas
    Dado un usuario no autenticado sin header Bearer ni cookie de sesión
    Cuando solicita GET "<endpoint>"
    Entonces el sistema responde HTTP 401 Unauthorized con cuerpo JSON de error

    Ejemplos:
      | endpoint                 |
      | /api/pedidos             |
      | /api/pagos               |
      | /api/clientes            |
      | /api/insumos             |
      | /api/reportes/financiero |
      | /api/cliente/datos       |

  @seguridad @rbac @happy-path
  Esquema del escenario: Matriz de autorización para el rol EMPLEADO (taller, mostrador y caja sin reportes)
    Dado un usuario autenticado con rol "EMPLEADO"
    Cuando solicita GET "<endpoint>"
    Entonces el sistema responde HTTP <codigo_esperado>

    Ejemplos:
      | endpoint                 | codigo_esperado |
      | /api/pedidos             | 200             |
      | /api/pagos               | 200             |
      | /api/clientes            | 200             |
      | /api/insumos             | 403             |
      | /api/reportes/financiero | 403             |

  @seguridad @rbac @happy-path
  Esquema del escenario: Matriz de autorización para el rol CLIENTE
    Dado un usuario autenticado con rol "CLIENTE"
    Cuando solicita GET "<endpoint>"
    Entonces el sistema responde HTTP <codigo_esperado>

    Ejemplos:
      | endpoint                 | codigo_esperado |
      | /api/cliente/datos       | 200             |
      | /api/pedidos             | 403             |
      | /api/pagos               | 403             |
      | /api/clientes            | 403             |
      | /api/insumos             | 403             |
      | /api/reportes/financiero | 403             |

  @seguridad @rbac @happy-path
  Esquema del escenario: Rol ADMIN posee acceso total a todos los endpoints administrativos
    Dado un usuario autenticado con rol "ADMIN"
    Cuando solicita GET "<endpoint>"
    Entonces el sistema responde HTTP 200

    Ejemplos:
      | endpoint                 |
      | /api/pedidos             |
      | /api/pagos               |
      | /api/clientes            |
      | /api/insumos             |
      | /api/reportes/financiero |

  @seguridad @cookie @happy-path
  Escenario: Login exitoso devuelve JWT en JSON y emite cookie HttpOnly autenticando peticiones posteriores
    Dado que existe un usuario activo "ana@mz.com" con rol "CLIENTE"
    Cuando envía POST "/api/auth/login" con credenciales válidas
    Entonces el sistema responde HTTP 200 con AuthResponse JSON
    Y la cabecera "Set-Cookie" incluye "MZ_AUTH_TOKEN=", "HttpOnly", "Path=/" y "SameSite=Lax"
    Y al realizar GET "/api/cliente/datos" enviando únicamente esa cookie sin header Authorization el acceso es autorizado

  @seguridad @cookie @happy-path
  Escenario: Logout invalida la cookie de sesión
    Cuando el usuario envía POST "/api/auth/logout"
    Entonces el sistema responde HTTP 204 o 200
    Y la cabecera "Set-Cookie" expira "MZ_AUTH_TOKEN" con "Max-Age=0"

  @seguridad @cookie @edge-case
  Esquema del escenario: Token JWT expirado o manipulado en header o cookie no provoca error 500
    Dado una solicitud GET "/api/pedidos" con token inválido enviado vía "<medio>"
    Cuando pasa por el filtro JwtAuthFilter
    Entonces el contexto de seguridad queda limpio
    Y el sistema responde HTTP 401 Unauthorized en JSON

    Ejemplos:
      | medio  |
      | header |
      | cookie |

  # ============================================================================
  # BLOQUE B: REGISTRO TRANSACCIONAL Y VÍNCULO USUARIO <-> CLIENTE (CA-05)
  # ============================================================================

  @happy-path @auth @cliente
  Escenario: Registro exitoso de cliente crea Usuario con teléfono y Cliente vinculado por usuario_id
    Dado que no existe ningún usuario ni cliente con email "nuevo@cliente.com"
    Cuando envía POST "/api/auth/registro" con nombre "Lucía", apellido "Gómez", email "  NUEVO@Cliente.com ", teléfono "1155667788" y password "secreto"
    Entonces se persiste un Usuario con rol "CLIENTE", email "nuevo@cliente.com", teléfono "1155667788" y password encriptado con BCrypt
    Y se persiste un Cliente vinculado 1:1 a ese Usuario mediante usuario_id
    Y la respuesta incluye el JWT y la cookie HttpOnly "MZ_AUTH_TOKEN"

  @happy-path @auth @reconciliacion
  Escenario: Registro reconcilia un cliente mostrador previo con el mismo email sin duplicarlo
    Dado que existe un Cliente walk-in con email "mostrador@mz.com" y usuario_id nulo
    Y no existe ningún Usuario con email "mostrador@mz.com"
    Cuando envía POST "/api/auth/registro" con email "mostrador@mz.com" y datos completos
    Entonces se crea el Usuario con rol "CLIENTE"
    Y el Cliente preexistente se actualiza vinculando su usuario_id al nuevo Usuario sin insertar un segundo Cliente

  @edge-case @auth @conflicto
  Escenario: Rechazo de registro cuando el email ya pertenece a un Usuario registrado
    Dado que ya existe un Usuario con email "repetido@mz.com"
    Cuando intenta registrarse con email "REPETIDO@mz.com"
    Entonces el sistema lanza ResponseStatusException con HTTP 409 CONFLICT y mensaje "El email ya está registrado"
    Y no se crea ningún nuevo Usuario ni Cliente

  @edge-case @auth @validacion
  Esquema del escenario: Validación de campos inválidos al registrar usuario
    Cuando envía una solicitud de registro con nombre "<nombre>", email "<email>" y password "<password>"
    Entonces el sistema responde HTTP 400 BAD_REQUEST con mensaje "<mensaje_error>"

    Ejemplos:
      | nombre | email             | password | mensaje_error                                      |
      |        | valido@mz.com     | 123456   | El nombre es obligatorio                           |
      | Juan   | correo-invalido   | 123456   | Ingresá un email válido                            |
      | Juan   | valido@mz.com     | 12345    | La contraseña debe tener al menos 6 caracteres     |

  # ============================================================================
  # BLOQUE C: OBJECT STORAGE SERVICE LOCAL Y S3 (CA-06, CA-07)
  # ============================================================================

  @happy-path @storage @local
  Escenario: Subida de objeto público en LocalObjectStorageService genera clave public/ y URL pública
    Dado un almacenamiento local limpio
    Cuando sube un archivo "remera.png" de tipo "image/png" con visibilidad PUBLIC y carpeta "productos"
    Entonces la clave generada comienza con "public/productos/" y termina en ".png"
    Y el método resolvePublicUrl retorna "/storage/public/productos/..."
    Y openStream devuelve exactamente los bytes almacenados

  @happy-path @storage @local
  Escenario: Subida de objeto privado oculta URL pública y permite streaming e idempotencia al borrar
    Dado un almacenamiento local limpio
    Cuando sube un archivo "pack.rar" con visibilidad PRIVATE y carpeta "packs-digitales"
    Entonces la clave generada comienza con "private/packs-digitales/" y termina en ".rar"
    Y resolvePublicUrl retorna vacío
    Y openStream lee el stream completo del archivo
    Y al invocar deleteIfExists dos veces sobre la misma clave no se lanza ninguna excepción

  @edge-case @storage @seguridad
  Esquema del escenario: Rechazo de claves inválidas o intentos de Path Traversal en ObjectStorageService
    Cuando intenta leer o eliminar la clave "<clave_maliciosa>"
    Entonces el sistema lanza IllegalArgumentException indicando clave de almacenamiento inválida

    Ejemplos:
      | clave_maliciosa             |
      | ../secreto.txt              |
      | private/../../etc/passwd    |
      | /etc/passwd                 |
      | public\\..\\private\\x.png  |
      | carpeta-sin-visibilidad/a.p |

  @happy-path @storage @s3
  Escenario: S3ObjectStorageService delega carga, descarga y borrado al S3Client con bucket y clave esperados
    Dado un S3Client configurado para el bucket "mz-sublimaciones-prod"
    Cuando sube un archivo privado de carpeta "disenos-clientes" mediante S3ObjectStorageService
    Entonces invoca S3Client.putObject con bucket "mz-sublimaciones-prod" y clave bajo "private/disenos-clientes/"
    Y resolvePublicUrl para esa clave retorna vacío
    Y al invocar openStream y deleteIfExists delega getObject y deleteObject sobre el mismo bucket y clave
```

---

## 2. Contratos de Interfaz Exactos (Java)

### 2.1. Paquete `com.analista.mzsublimaciones.Storage`

```java
package com.analista.mzsublimaciones.Storage;

public enum StorageVisibility {
    PUBLIC("public"),
    PRIVATE("private");

    private final String prefix;

    StorageVisibility(String prefix) {
        this.prefix = prefix;
    }

    public String getPrefix() {
        return prefix;
    }
}
```

```java
package com.analista.mzsublimaciones.Storage;

public record ObjectUploadResult(
        String key,
        String contentType,
        long sizeBytes,
        String publicUrl
) {}
```

```java
package com.analista.mzsublimaciones.Storage;

import java.io.IOException;
import java.io.InputStream;

public record StoredObject(
        String key,
        String contentType,
        long sizeBytes,
        InputStream inputStream
) implements AutoCloseable {
    @Override
    public void close() throws IOException {
        if (inputStream != null) {
            inputStream.close();
        }
    }
}
```

```java
package com.analista.mzsublimaciones.Storage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public interface ObjectStorageService {

    ObjectUploadResult upload(
            StorageVisibility visibility,
            String folder,
            String originalFilename,
            String contentType,
            InputStream content,
            long contentLength
    ) throws IOException;

    StoredObject openStream(String key) throws IOException;

    /**
     * Operación idempotente: no falla si el objeto ya fue eliminado.
     */
    void deleteIfExists(String key) throws IOException;

    /**
     * Retorna URL pública únicamente para claves bajo prefijo "public/".
     * Para claves "private/" retorna siempre Optional.empty().
     */
    Optional<String> resolvePublicUrl(String key);
}
```

```java
package com.analista.mzsublimaciones.Storage;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String provider,           // "local" | "s3"
        String localDirectory,     // ej: "./data/storage"
        String publicBaseUrl,      // ej: "/storage" (local) o "https://cdn.mz.com" (S3)
        S3Properties s3
) {
    public record S3Properties(
            String endpoint,       // nullable para AWS S3 estándar; requerido para R2/MinIO
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            boolean pathStyleAccess
    ) {}
}
```

### 2.2. Contratos de Autenticación, Roles y Dominio Base

* **`Rol` (`com.analista.mzsublimaciones.Model.Rol`):**
  ```java
  public enum Rol { ADMIN, EMPLEADO, CLIENTE }
  ```
* **`Usuario` (`com.analista.mzsublimaciones.Model.Usuario`):**
  * Agrega campo `@Column(length = 30) private String telefono;` con getters/setters correspondientes.
* **`Cliente` (`com.analista.mzsublimaciones.Model.Cliente`):**
  * Agrega vínculo 1:1 opcional con usuario:
    ```java
    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "usuario_id", nullable = true, unique = true)
    @JsonIgnore
    private Usuario usuario;
    ```
* **`ClienteRepository` (`com.analista.mzsublimaciones.Repository.ClienteRepository`):**
  * Agrega `Optional<Cliente> findByUsuarioId(Long usuarioId);`.
* **`AuthService` (`com.analista.mzsublimaciones.Service.AuthService`):**
  * `@Transactional public AuthResponse registrar(RegistroRequest req)` — Lanza `ResponseStatusException(HttpStatus.BAD_REQUEST, ...)` ante datos inválidos y `ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado")` ante duplicado; reconcilia `Cliente` por email si `usuario == null`.
  * `public AuthResponse login(LoginRequest req)` — Normaliza email (`trim().toLowerCase()`) y retorna `AuthResponse`.
* **`AuthController` (`com.analista.mzsublimaciones.Controller.AuthController`):**
  * `POST /api/auth/registro` $\rightarrow$ `200 OK` + `AuthResponse` + Header `Set-Cookie: MZ_AUTH_TOKEN=<jwt>; Path=/; HttpOnly; SameSite=Lax[; Secure]`.
  * `POST /api/auth/login` $\rightarrow$ `200 OK` + `AuthResponse` + Header `Set-Cookie: MZ_AUTH_TOKEN=<jwt>; Path=/; HttpOnly; SameSite=Lax[; Secure]`.
  * `POST /api/auth/logout` $\rightarrow$ `204 No Content` + Header `Set-Cookie: MZ_AUTH_TOKEN=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax[; Secure]`.
* **`JwtAuthFilter` (`com.analista.mzsublimaciones.Security.JwtAuthFilter`):**
  * Constante pública `public static final String AUTH_COOKIE_NAME = "MZ_AUTH_TOKEN";`.
  * `resolverToken(HttpServletRequest)`: primero inspecciona `Authorization: Bearer ...`; si no existe, busca cookie `MZ_AUTH_TOKEN`.

---

## 3. Matriz de Trazabilidad ATDD $\leftrightarrow$ JUnit 5 (AAA)

| Escenario Gherkin | Criterio / Regla | Clase de Test | Método JUnit 5 (`should..._when...`) |
| :--- | :---: | :--- | :--- |
| Anónimo recibe 401 | CA-02 | `SecurityAccessTest` | `shouldReturnUnauthorized_whenUnauthenticatedUserRequestsProtectedEndpoint(String)` |
| Matriz `EMPLEADO` | CA-02, RN-06 | `SecurityAccessTest` | `shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested(String, int)` |
| Matriz `CLIENTE` | CA-02 | `SecurityAccessTest` | `shouldEnforceClienteAccessMatrix_whenEndpointIsRequested(String, int)` |
| Matriz `ADMIN` | CA-02 | `SecurityAccessTest` | `shouldAllowAccess_whenAdminRequestsAdminEndpoint(String)` |
| Login emite Cookie + autentica | CA-03, CA-04 | `AuthControllerTest` | `shouldSetHttpOnlyCookieAndReturnAuthResponse_whenLoginSucceeds()` |
| Autenticación solo con Cookie | CA-04, RN-05 | `SecurityAccessTest` | `shouldAuthenticateRequest_whenValidJwtCookieIsProvidedWithoutHeader()` |
| Logout expira Cookie | CA-03 | `AuthControllerTest` | `shouldClearAuthCookie_whenLogoutIsRequested()` |
| Token inválido header/cookie | CA-04 | `SecurityAccessTest` | `shouldReturnUnauthorized_whenInvalidJwtIsProvidedInHeaderOrCookie(String)` |
| Registro crea Usuario + Cliente | CA-05 | `AuthServiceTest` | `shouldCreateUsuarioAndLinkedCliente_whenRegistrationIsValid()` |
| Reconciliación cliente walk-in | CA-05, RN-02 | `AuthServiceTest` | `shouldLinkExistingWalkInCliente_whenEmailMatchesWithoutUsuario()` |
| Email duplicado 409 | CA-05, RN-01 | `AuthServiceTest` | `shouldRejectRegistrationWithConflict_whenEmailAlreadyExists()` |
| Campos inválidos 400 | CA-05 | `AuthServiceTest` | `shouldRejectRegistrationWithBadRequest_whenInputIsInvalid(String, String, String, String)` |
| Registro emite Cookie en Controller | CA-03 | `AuthControllerTest` | `shouldSetHttpOnlyCookieAndReturnAuthResponse_whenRegistroSucceeds()` |
| Subida/streaming público local | CA-06 | `LocalObjectStorageServiceTest` | `shouldUploadPublicObjectAndExposePublicUrl_whenVisibilityIsPublic()` |
| Subida/streaming/borrado privado local | CA-06, CA-07, RN-04 | `LocalObjectStorageServiceTest` | `shouldUploadPrivateObjectHidePublicUrlAndDeleteIdempotently_whenVisibilityIsPrivate()` |
| Path Traversal en Storage | CA-07, RN-03 | `LocalObjectStorageServiceTest` | `shouldThrowIllegalArgumentException_whenStorageKeyIsUnsafe(String)` |
| Delegación S3 (`put`/`get`/`delete`) | CA-06, CA-07 | `S3ObjectStorageServiceTest` | `shouldUploadOpenStreamAndDeleteOnS3Client_whenProviderIsS3()` |
| URL pública vs privada en S3 | CA-07, RN-03 | `S3ObjectStorageServiceTest` | `shouldResolvePublicUrlOnlyForPublicPrefix_whenUsingS3Storage()` |
