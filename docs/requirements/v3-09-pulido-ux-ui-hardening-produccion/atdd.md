# Especificación ATDD y Contratos de Prueba — [M09] Pulido UX/UI Integral, Responsive & Hardening Producción

**Módulo:** `M09` (`v3-09-pulido-ux-ui-hardening-produccion`)  
**Metodología:** Acceptance Test-Driven Development (ATDD) & AAA Pattern (`atdd-tdd-aaa-specialist`)  
**Estándar de Nomenclatura:** `should[ExpectedBehavior]_[WhenSpecificCondition]()`

---

## 1. Especificación Ejecutable Gherkin (`.feature`)

```gherkin
# language: es
Característica: [M09] Hardening HTTP, Perfil Producción y Pulido Responsive / Accesibilidad
  Como DevOps y Operador de MZ Sublimaciones
  Quiero contar con cabeceras de seguridad, health check público, cierre de sesión limpio, panel administrativo responsive accesible y cobertura integral sobre vistas/JS
  Para operar el MVP v3.1 de forma segura y estable en escritorio y dispositivos móviles

  # ============================================================================
  # BLOQUE A: HEALTH CHECK Y HARDENING HTTP / LOGOUT (RNF01)
  # ============================================================================

  @happy-path @hardening @health
  Escenario: Endpoint /api/publico/health responde UP con metadatos de versión v3.1
    Dado el servidor Spring Boot activo
    Cuando un cliente anónimo solicita GET "/api/publico/health"
    Entonces responde 200 OK con status "UP", service "mz-sublimaciones", version "3.1" y timestamp ISO-8601

  @seguridad @headers @rnf01
  Escenario: Respuestas HTTP incluyen encabezados defensivos contra XSS, clickjacking y MIME sniffing
    Cuando se solicita GET "/" o GET "/api/publico/health"
    Entonces las cabeceras incluyen X-Content-Type-Options "nosniff"
    Y X-Frame-Options "DENY"
    Y Content-Security-Policy conteniendo "frame-ancestors 'none'"
    Y Referrer-Policy "strict-origin-when-cross-origin"
    Y Permissions-Policy restringiendo camera, geolocation y microphone
    Y Cross-Origin-Opener-Policy "same-origin-allow-popups"

  @seguridad @logout @clear-site-data
  Escenario: POST /api/auth/logout expira cookie HttpOnly e incluye Clear-Site-Data
    Cuando se invoca POST "/api/auth/logout"
    Entonces responde 204 No Content
    Y Set-Cookie expira "MZ_AUTH_TOKEN=" con Max-Age=0 y HttpOnly
    Y Clear-Site-Data incluye "cookies", "storage" y "cache"

  # ============================================================================
  # BLOQUE B: INTEGRIDAD DE PERFIL PRODUCCIÓN Y CERO SECRETOS
  # ============================================================================

  @prod @config @cero-secretos
  Escenario: Perfil prod exige ddl-auto=validate, cookies seguras, S3, mail habilitado y oculta stacktraces
    Cuando se inspeccionan "application.properties" y "application-prod.properties"
    Entonces spring.jpa.hibernate.ddl-auto es "validate"
    Y app.security.cookie-secure referencia "${AUTH_COOKIE_SECURE:true}"
    Y server.error.include-stacktrace es "never" y server.error.include-exception es "false"
    Y server.forward-headers-strategy es "framework"
    Y no existen secretos literales ni credenciales de Mercado Pago o DB embebidas

  # ============================================================================
  # BLOQUE C: RESPONSIVE, ACCESIBILIDAD PANEL ADMIN Y REGRESIÓN JS/HTML (RNF02)
  # ============================================================================

  @ui @a11y @responsive @m08-ui
  Escenario: Vista /admin incluye navegación accesible responsive, tablas scrollables por teclado y hooks de dashboard v3.1
    Cuando se renderiza GET "/admin"
    Entonces responde 200 OK
    Y contiene skip link hacia "#adminMainContent", botón móvil "#adminSidebarToggle" con aria-controls="adminSidebar" y botones nativos "<button type=\"button\" class=\"nav-item\""
    Y contiene regiones de tabla con role="region" y tabindex="0"
    Y contiene hooks v3.1 "#repGananciaNeta", "#repCostoInsumos", "#repMargen", "#repAlertasStock" y "#repNotificacionesList"

  @regresion @js @viewport
  Escenario: Todos los archivos JS del proyecto superan node --check y todas las vistas declaran lang=es y viewport
    Dado los 16 archivos estáticos ".js" bajo "src/main/resources/static/js/" y las 7 rutas Thymeleaf
    Cuando se ejecuta ViewRenderingTest
    Entonces cada archivo JavaScript pasa "node --check" con código 0
    Y cada vista HTML renderizada declara lang="es" y meta name="viewport"
```

---

## 2. Matriz de Trazabilidad ATDD $\rightarrow$ TDD (AAA)

| Suite de Prueba | Escenario ATDD Cubierto | Casos / Nombres Semánticos Planificados |
| :--- | :--- | :--- |
| **`ProductionHardeningTest`** *(nuevo M09)* | Bloques A, B y C (`CA-01`–`CA-04`) | `shouldExposeHealthEndpointWithUpStatus_whenRequestedAnonymously`, `shouldIncludeHardenedSecurityHeaders_whenServingPublicPagesAndApis`, `shouldSendClearSiteDataAndExpireCookie_whenLogoutEndpointCalled`, `shouldEnforceProductionProfileHardeningAndNoHardcodedSecrets_whenInspectingProperties`, `shouldRenderAccessibleResponsiveAdminPanelWithM08Hooks_whenAdminRouteRequested` |
| **`ViewRenderingTest`** *(ampliado M09)* | Bloque C (`CA-05`, `RNF02`) | `shouldRenderViewWithOkStatus_whenRouteIsRequested` (7 rutas), `shouldIncludeLangEsAndResponsiveViewport_whenRenderingPages` (7 rutas), `shouldPassJavaScriptSyntaxCheck_whenStaticModuleIsValidated` (descubrimiento dinámico de los 16 `.js` con `@MethodSource`) |

---

## 3. Contratos Técnicos y de Interfaz

### 3.1. `PublicHealthController` (`/api/publico/health`)
```java
@GetMapping("/health")
public Map<String, Object> health()
// Retorna HTTP 200: { "status": "UP", "service": "mz-sublimaciones", "version": "3.1", "timestamp": "..." }
```

### 3.2. `AuthController.logout()`
- Añade cabecera `Clear-Site-Data: "cookies", "storage", "cache"` junto a `Set-Cookie` expirada (`Max-Age=0`, `HttpOnly`, `Path=/`).

### 3.3. Cabeceras de Seguridad en `SecurityConfig`
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Referrer-Policy: strict-origin-when-cross-origin`
- `Permissions-Policy: camera=(), geolocation=(), microphone=(), focus-without-user-activation=()`
- `Content-Security-Policy: frame-ancestors 'none'`
- `Cross-Origin-Opener-Policy: same-origin-allow-popups`
