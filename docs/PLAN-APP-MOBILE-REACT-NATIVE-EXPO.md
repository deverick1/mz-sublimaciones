# Plan de Arquitectura e Implementación — App Móvil MZ Sublimaciones (React Native + Expo)

> **Estado:** MVP Cliente Completado (Fases 0 a 5 en verde)  
> **Fecha:** 2026-12-03  
> **Base del Backend analizada:** Spring Boot `3.5.14` (MVP v3.2, Flyway `V1`–`V11`, JWT + RBAC 3 roles)  
> **Entorno de Prueba Principal:** iPhone físico con **Expo Go** (conectado por Wi-Fi LAN al backend local)  
> **Alcance Aprobado:** 100% **App Cliente** en `/mobile` (el panel `ADMIN`/`EMPLEADO` permanece exclusivo de la versión web de escritorio).

---

## 1. Diagnóstico Real: "¿Es solo crear la UI y conectar APIs?"

**Respuesta corta: En un ~85% sí**, porque el backend ya está muy bien encaminado como API REST stateless (`SessionCreationPolicy.STATELESS`, `JwtAuthFilter` leyendo `Authorization: Bearer <token>`, DTOs JSON en `/api/**` y `BigDecimal` en servidor).

**Sin embargo, el ~15% restante tiene 6 puntos técnicos específicos de mobile** que hay que resolver por diseño antes de empezar a codear para evitar bloqueos a mitad de camino:

| # | Punto Técnico | Situación actual en el Backend / Web | Impacto en React Native + Expo | Solución Planificada |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **Retorno de Mercado Pago Checkout Pro** | `HttpMercadoPagoCheckoutProClient.java` fija `back_urls` a rutas web (`${APP_BASE_URL}/perfil?pago=aprobado...` y `/carrito?pago=rechazado...`). | Al pagar desde iPhone se abre un navegador interno (`ASWebAuthenticationSession` vía `expo-web-browser`). En **Expo Go** la URL de retorno es `exp://<IP-LAN>:8081/--/pago-retorno` y en producción es `mzsublimaciones://pago-retorno` (`Linking.createURL`). | Agregar campo opcional `mobileReturnUrl` y puente seguro `GET /app/pago-retorno` en backend con validación estricta de esquemas permitidos (`mzsublimaciones://` siempre; `exp://` solo en perfil `dev`) + `WebBrowser.openAuthSessionAsync`. |
| 2 | **Editor Online de Estampas (Gelato v3.2)** | La web usa **Fabric.js** sobre HTML5 `<canvas>` (`editor-diseno.js`) + matemática pura en `editor-escalas.js`. | React Native **no tiene DOM ni Fabric.js**. Un `WebView` degradaría UX, gestos táctiles y subida desde galería. | **Hallazgo clave:** La escala está bloqueada por `TarifaEstampado` (`CONTROLES_SOLO_ROTACION`); solo hay arrastre acotado y rotación. Portamos `editor-escalas.js` a TypeScript puro y construimos el editor **100% nativo** con `react-native-gesture-handler` + `react-native-reanimated`. |
| 3 | **Sesión JWT y Expiración (24 h)** | `AuthController` devuelve `{ token, nombre, rol }` con expiración fija de 24 h (`jwt.expiration=86400000`). No existen `/api/auth/me` ni `/api/auth/refresh`. | En mobile no se usa `localStorage` ni cookies `HttpOnly`. Además, pedir login cada 24 h deteriora la experiencia móvil. | Guardar el JWT en `expo-secure-store` (Keychain/Keystore), interceptor `401` global y agregar `GET /api/auth/me` (+ refresh token o TTL móvil en Fase 0.5). |
| 4 | **Descarga de Packs Digitales Protegidos** | `GET /cliente/packs/descargar/{detalleId}` hace streaming binario (PDF/ZIP/RAR hasta 250 MB) y exige autenticación JWT. | No se puede abrir la URL en el navegador externo porque no envía el header `Authorization: Bearer`. | Descargar con `expo-file-system` enviando el header `Authorization` (con progreso) y abrir/compartir mediante `expo-sharing`. |
| 5 | **Imágenes relativas, Red LAN y Mapa del Taller** | Portadas vienen como `/storage/public/...`. Datos del mapa del taller solo se pasan por Thymeleaf en `HomeController` (no hay JSON). | En React Native `<Image>` requiere URL absoluta y `localhost` apunta al propio teléfono (no a tu PC). | Resolver URLs contra `API_BASE_URL` (`10.0.2.2:8080` en emulador Android, IP LAN en celular físico, HTTPS en prod) y exponer `GET /api/publico/taller`. |
| 6 | **Restricción de rol en `/api/cliente/**`** | `SecurityConfig` permite `CLIENTE` y `ADMIN`, pero `ClientePerfilController` devuelve `403` si `usuario.getRol() != Rol.CLIENTE`. | Si un usuario `ADMIN` o `EMPLEADO` inicia sesión en la app móvil, las pantallas de perfil cliente darán `403`. | Separar flujos por rol desde el login: `CLIENTE` entra a Tienda + Mi Perfil; `ADMIN`/`EMPLEADO` verán aviso claro en MVP (o el modo Staff/Taller en Fase 6). |

---

## 2. Auditoría del Entorno de Desarrollo (Verificado en esta PC)

Se verificaron las herramientas actualmente instaladas en tu máquina Windows:

| Herramienta | Estado | Detalle Detectado | Acción Requerida |
| :--- | :---: | :--- | :--- |
| **Node.js** | OK | `v24.21.0` | Ninguna |
| **npm** | Parcial | `12.1.0` funciona con `npm.cmd`, pero PowerShell bloquea `npm.ps1` / `npx.ps1` por `ExecutionPolicy`. | Ejecutar una vez: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` (o usar `cmd` / Git Bash). |
| **EAS CLI** | OK | `eas-cli@27.11.0` instalado globalmente | Ninguna (iniciar sesión con `eas login` cuando se armen builds). |
| **Android Studio & SDK** | Parcial | Instalados en `C:\Program Files\Android\Android Studio` y `%LOCALAPPDATA%\Android\Sdk` (ADB `37.0.1`), pero `ANDROID_HOME` y `platform-tools` no están en `PATH`. | Definir `ANDROID_HOME=C:\Users\Alexis\AppData\Local\Android\Sdk` y sumar `%ANDROID_HOME%\platform-tools` y `%ANDROID_HOME%\emulator` al `PATH`. |
| **Emulador Android (AVD)** | OK | `Medium_Phone_API_37.0` ya creado | Listo para pruebas locales. |
| **Git** | OK | `2.50.1` | Ninguna |
| **Java (JDK)** | Atención | `Java 25.0.1` en PATH | Para **Expo Go** o **EAS Build** no afecta. Si compilás Android nativo local (`expo run:android`), Gradle suele requerir **JDK 17 o 21** (podés apuntar `JAVA_HOME` al JBR de Android Studio o JDK 17). |

---

## 3. Arquitectura General y Flujo de Integración

```mermaid
flowchart TD
    subgraph Mobile["App Móvil — React Native + Expo (TypeScript)"]
        UI["UI & Design System (tokens.css -> Light/Dark + Lucide)"]
        Router["Expo Router (Tabs + Stacks + Deep Links)"]
        Editor["Editor Nativo de Estampas (Gesture Handler + Reanimated + editorEscalas.ts)"]
        State["Estado: TanStack Query (Server) + Zustand (Carrito/Draft) + SecureStore (JWT)"]
        ApiClient["API Client (Bearer JWT + BaseURL + Multipart + Error Handler)"]
        Native["Expo APIs: WebBrowser, FileSystem, Sharing, ImagePicker, Clipboard, Linking"]
    end

    subgraph Backend["Backend Existente — Spring Boot 3.5 (MVP v3.2)"]
        Sec["SecurityConfig + JwtAuthFilter (Stateless Bearer)"]
        PubAPI["APIs Públicas (/api/publico/*, /storage/public/*)"]
        CliAPI["APIs Cliente (/api/cliente/*, /api/publico/checkout/*, /cliente/packs/*)"]
        StaffAPI["APIs Taller/Admin (/api/pedidos/*, /api/pagos/*, /api/insumos-base/*)"]
        MP["Mercado Pago Checkout Pro + Webhook HMAC"]
        Storage["ObjectStorageService (Local / S3)"]
    end

    UI --> Router
    Router --> Editor
    Router --> State
    State --> ApiClient
    Router --> Native
    ApiClient -->|"HTTPS / JSON / Multipart (Bearer JWT)"| Sec
    Sec --> PubAPI
    Sec --> CliAPI
    Sec -.->|"Fase 6 (Opcional Staff)"| StaffAPI
    CliAPI --> MP
    MP -->|"Redirect Deep Link"| Native
    PubAPI --> Storage
    CliAPI --> Storage
```

### Flujo de Pago Mercado Pago Checkout Pro en Mobile

```mermaid
sequenceDiagram
    participant App as App Expo (Checkout)
    participant API as Spring Boot API
    participant MP as Mercado Pago Checkout Pro
    participant Browser as WebBrowser (In-App)

    App->>API: POST /api/publico/checkout/mercadopago (Bearer JWT + items + geometría)
    API->>MP: POST /checkout/preferences (back_urls hacia retorno móvil)
    MP-->>API: preferenceId + initPoint
    API-->>App: 201 Created { pedidoId, codigo, initPoint }
    App->>Browser: WebBrowser.openAuthSessionAsync(initPoint, "mzsublimaciones://pago-retorno")
    Browser->>MP: Usuario abona Seña 50% o Total 100%
    MP-->>API: Webhook asíncrono POST /api/publico/mercadopago/webhook (acredita pago)
    MP-->>Browser: Redirección a back_url
    Browser-->>App: Retorno automático por Deep Link (?pago=aprobado&pedidoId=...)
    App->>API: GET /api/cliente/pedidos & GET /api/cliente/descargas (refetch)
    App-->>App: Vacía carrito y muestra confirmación / seguimiento del pedido
```

---

## 4. Inventario de APIs Existentes y Brechas Detectadas

### 4.1 APIs Listas para Consumir (Tienda Cliente — MVP)

| Módulo | Método y Ruta | Auth | Uso en la App Móvil | Notas de Integración |
| :--- | :--- | :---: | :--- | :--- |
| **Salud** | `GET /api/publico/health` | Pública | Verificación de conectividad / debug | Útil en pantalla de diagnóstico o retry offline. |
| **Auth** | `POST /api/auth/login` | Pública | Inicio de sesión | Devuelve `{ token, nombre, rol }`. Guardar `token` en `expo-secure-store`. |
| **Auth** | `POST /api/auth/registro` | Pública | Registro de cliente | Envía `{ nombre, apellido, email, telefono, password }`. |
| **Auth** | `POST /api/auth/logout` | Pública | Cerrar sesión | Limpiar `SecureStore` + caché de TanStack Query. |
| **Catálogo** | `GET /api/publico/productos?categoria=&tipo=` | Pública | 4 catálogos: *Personalizar*, *Básicos*, *Tazas*, *Diseños Listos* | Resolver `foto` e `imagenPortadaUrl` relativas con `API_BASE_URL`. |
| **Insumos** | `GET /api/publico/insumos-disponibles?categoria=` | Pública | Variantes de colores/talles disponibles | Filtrado de variantes reales en detalle/personalizador. |
| **Tarifas** | `GET /api/publico/tarifas?tecnica=` | Pública | Selector de tamaño/técnica en Editor | Alimenta escala bloqueada (`medidaCm`) y detección doble cara. |
| **Diseños** | `POST /api/publico/disenos/upload` | Pública | Subida de diseño individual (`UNICA`/`FRENTE`/`ESPALDA`) | `multipart/form-data` (`file` + `cara`). Validar PNG/JPEG <= 5 MB antes de subir. |
| **Diseños** | `POST /api/publico/disenos/upload-doble-cara` | Pública | Subida simultánea frente + espalda | `multipart/form-data` (`frente`, `espalda`). |
| **Carrito** | `POST /api/publico/carrito/cotizar` | Pública | Motor de precios `BigDecimal`, tramos $Q_{\text{sub}}$ y seña 50% | Devuelve `tramoSublimacionAplicado`, `mensajeProgresoSublimacion`, `ahorroTotalSublimacion`, `montoSena50`. |
| **Config Pago** | `GET /api/publico/configuracion-pago` | Pública | Datos de transferencia (Alias, CBU, Titular, WhatsApp) | Botón copiar alias/CBU con `expo-clipboard` + enlace `wa.me`. |
| **Checkout MP** | `POST /api/publico/checkout/mercadopago` | `CLIENTE` / `ADMIN` | Checkout Pro v3.1 (Seña 50% / Total 100% + geometría) | Requiere login previo. Devuelve `initPoint`. |
| **Checkout Transf.** | `POST /api/publico/pedidos` | Pública | Registro de pedido por Transferencia Bancaria | **Atención:** ver sección 4.2 sobre unificación de geometría/v3.1 en transferencias. |
| **Perfil** | `GET /api/cliente/datos` | `CLIENTE` | Ver datos personales | Devuelve entidad `Cliente`. |
| **Perfil** | `PUT /api/cliente/datos` | `CLIENTE` | Editar nombre, apellido, teléfono, dirección | Sincroniza `Cliente` y `Usuario.nombre`. |
| **Perfil** | `PUT /api/cliente/password` | `CLIENTE` | Cambio de contraseña | Valida longitud >= 6 y clave actual. |
| **Perfil** | `DELETE /api/cliente/cuenta` | `CLIENTE` | Baja de cuenta (requerida por App Store / Google Play) | ¡Ya existe en backend! Cumple política obligatoria de tiendas móviles. |
| **Pedidos** | `GET /api/cliente/pedidos` | `CLIENTE` | Historial y seguimiento de estados | Excluye `pendiente_pago`. Muestra saldo pendiente y estado operativo. |
| **Saldo** | `POST /api/cliente/pedidos/{id}/saldo-preferencia` | `CLIENTE` / `ADMIN` | Pagar 50% restante con Mercado Pago | Devuelve `initPoint` para saldar pedido y desbloquear entrega/descarga. |
| **Descargas** | `GET /api/cliente/descargas` | `CLIENTE` / `ADMIN` | Listar packs digitales comprados | Indica `descargaHabilitada` (true solo con 100% pago) y `descargaUrl`. |
| **Descargas** | `GET /cliente/packs/descargar/{detalleId}` | `CLIENTE` / `ADMIN` | Descarga segura anti-IDOR en streaming | Descargar con `expo-file-system` + header `Bearer`. |
| **Assets** | `GET /storage/public/**` | Pública | Portadas de productos y packs | Cacheable (`max-age=86400`), usar `expo-image` con disk cache. |

### 4.2 Pequeños Ajustes Recomendados en Backend (Fase 0.5 — Retrocompatibles)

Ninguno rompe la web actual y todos son acotados (TDD en Spring Boot):

1. **Retorno móvil para Mercado Pago (`CheckoutProRequest` / `HttpMercadoPagoCheckoutProClient`):**
   - Agregar campo opcional `plataforma` (`WEB` por defecto | `MOBILE`) o ruta puente `GET /app/pago-retorno` que redirija a `mzsublimaciones://pago-retorno?pago=...&pedidoId=...` (mantiene 100% compatibilidad web y evita exponer open-redirects arbitrarios).
2. **Endpoint de sesión actual (`GET /api/auth/me`):**
   - Devuelve `{ id, nombre, email, rol, activo }` del usuario autenticado por JWT para rehidratar la sesión al abrir la app sin asumir datos desactualizados.
3. **Endpoint público de información del taller (`GET /api/publico/taller`):**
   - Expone en JSON `address`, `lat`, `lng`, `zoom` (los mismos valores `@Value("${app.maps.*}")` que hoy solo consume `HomeController` en Thymeleaf).
4. **Revisión de Checkout por Transferencia en v3.1 (opcional pero aconsejable):**
   - Hoy la web usa `/api/publico/checkout/mercadopago` (v3.1 con `CheckoutProService`, `BigDecimal` y geometría de estampa) para MP, y `/api/publico/pedidos` (legado `CheckoutService`) para transferencia. Podemos usar exactamente el mismo patrón en mobile para paridad 1:1 en MVP, y evaluar unificar transferencia bajo `CheckoutProService` en una iteración posterior.
5. **CORS opcional (solo si se prueba con Expo Web):**
   - Agregar `CorsConfigurationSource` en `SecurityConfig` controlado por propiedad `app.cors.allowed-origins` (vacío en prod si no hace falta, `http://localhost:8081` en `dev`).
6. **Canal `MOBILE` en `CanalPedido` (opcional):**
   - Si querés diferenciar en reportes qué ventas vinieron de la app móvil vs la web (`WEB`, `MOBILE`, `PRESENCIAL`).

### 4.3 APIs ya Existentes para una Futura Fase 6 (Modo Staff: `ADMIN` / `EMPLEADO`)

El backend **ya cuenta** con toda la API REST para gestión interna, por lo que más adelante se puede sumar un modo operador en la misma app (o una app compañera) sin rehacer backend:
- Cola de taller y cambio de estados: `/api/pedidos/taller/**`, `/api/pedidos/disenos/privado`
- Pedidos presenciales y caja de saldos: `POST /api/pedidos/presencial`, `/api/pagos/caja/**`
- Alertas y movimientos de stock: `/api/insumos-base/alertas`, `/api/insumos-base/consumibles`, `POST /api/insumos-base/{id}/consumo`
- Dashboard financiero y reportes (`ADMIN`): `/api/reportes/dashboard`, `/api/reportes/ganancias`, `/api/reportes/alertas`

---

## 5. Stack Técnico y Estructura del Proyecto Móvil

### 5.1 Decisiones de Stack

| Capa | Elección Recomendada | Motivo |
| :--- | :--- | :--- |
| **Base** | **Expo (Managed Workflow, 100% compatible con Expo Go) + TypeScript Strict** | Permite probar al instante en tu **iPhone con Expo Go** escaneando el QR sin necesitar Mac ni Xcode en desarrollo, y compilar en nube luego con `eas-cli`. |
| **Navegación** | **Expo Router** | Rutas tipadas por archivo, soporte nativo de Deep Linking (`mzsublimaciones://...`) indispensable para volver desde Mercado Pago. |
| **Datos / Caché** | **TanStack Query v5** | Manejo declarativo de carga, errores, pull-to-refresh, invalidación al volver de pago y reintentos ante mala señal móvil. |
| **Estado Local** | **Zustand + AsyncStorage** (Carrito y Draft Editor) + **`expo-secure-store`** (JWT) | Ligero, testeable sin React context boilerplate, persistencia del carrito entre cierres de la app. |
| **UI & Tema** | **Design Tokens portados de `tokens.css`** + `lucide-react-native` + `@expo-google-fonts/space-grotesk` y `inter` | Paridad estética exacta con la web (*Studio Editorial Light* y *Obsidian Print Studio Dark*) respetando modo del sistema y toggle manual. |
| **Imágenes** | **`expo-image`** | Caché en disco/memoria, placeholders blurhash, soporte WebP/PNG/JPEG superior al `<Image>` estándar. |
| **Editor Estampas** | **`react-native-gesture-handler` + `react-native-reanimated`** + `expo-image-picker` | Arrastre y rotación a 60 fps con clamping matemático idéntico a `editor-escalas.js` y cálculo de DPI en tiempo real. |
| **Pagos & Links** | **`expo-web-browser` + `expo-clipboard` + `Linking`** | Checkout Pro in-app con retorno automático, copia de alias/CBU en 1 toque y envío de comprobante por WhatsApp. |
| **Descargas** | **`expo-file-system` + `expo-sharing`** | Descarga autenticada con `Bearer` para packs PDF/ZIP/RAR y apertura con visor nativo del celular. |
| **Mapa Taller** | **Tarjeta interactiva + apertura nativa en Google/Apple Maps** (o mapa OSM embebido) | Mantiene la filosofía "cero API key paga" de la web (evita configurar billing de Google Maps SDK en el MVP). |
| **Testing (ATDD/TDD)** | **Jest + `jest-expo` + `@testing-library/react-native`** | Cumple `AGENTS.md`: Test-First, patrón estricto `// ARRANGE`, `// ACT`, `// ASSERT` y cobertura de matemática/flujos críticos. |

### 5.2 Estructura de Carpetas Propuesta (Monorepo en `/mobile`)

Mantener la app dentro de `MZ Sublimaciones/mobile/` permite versionar juntos contratos de backend, documentación en `/docs` y la app móvil sin duplicar repositorios:

```text
MZ Sublimaciones/
├── docs/
│   ├── PLAN-APP-MOBILE-REACT-NATIVE-EXPO.md   <-- Este plan
│   └── requirements/
├── src/                                       <-- Backend Spring Boot + Web Thymeleaf (sin cambios destructivos)
└── mobile/                                    <-- Nueva App React Native + Expo
    ├── app.config.ts                          <-- Scheme deep link, env API_BASE_URL, permisos cámara/galería
    ├── package.json
    ├── tsconfig.json
    ├── jest.config.ts
    ├── assets/
    │   └── mockups/                           <-- Copia optimizada de remera.jpg, remera_espalda.jpg, mug_isolated_on_background.jpg, logo-mz.jpg
    ├── app/                                   <-- Expo Router (solo rutas y wiring de pantallas)
    │   ├── _layout.tsx                        <-- Providers (QueryClient, Theme, Auth, GestureHandler)
    │   ├── (tabs)/
    │   │   ├── _layout.tsx                    <-- Bottom Tabs: Inicio, Catálogo, Carrito (con badge), Perfil
    │   │   ├── index.tsx                      <-- Inicio + Accesos a 4 catálogos + Ubicación Taller
    │   │   ├── catalogo.tsx                   <-- Catálogo filtrable (Personalizar, Básicos, Tazas, Diseños Listos)
    │   │   ├── carrito.tsx                    <-- Carrito + Barra Q_sub + Resumen Seña 50% / Total 100%
    │   │   └── perfil.tsx                     <-- Mi Perfil (Mis Pedidos, Mis Descargas, Mis Datos, Seguridad)
    │   ├── producto/[id].tsx                  <-- Detalle de producto + talles/colores + CTA Personalizar/Agregar
    │   ├── editor.tsx                         <-- Editor Nativo de Estampas (FRENTE/ESPALDA, tarifa, DPI, rotación)
    │   ├── checkout.tsx                       <-- Flujo Checkout (Entrega, MP Seña/Total, Transferencia + WhatsApp)
    │   ├── pago-retorno.tsx                   <-- Pantalla receptora del Deep Link de Mercado Pago
    │   └── (auth)/
    │       ├── login.tsx
    │       └── registro.tsx
    └── src/
        ├── config/                            <-- env.ts (API_BASE_URL por entorno), constants.ts
        ├── theme/                             <-- tokens.ts (paridad 1:1 con tokens.css), ThemeProvider.tsx
        ├── api/                               <-- client.ts (Bearer + 401 handler), types.ts (contratos DTO), endpoints/
        ├── components/                        <-- UI Kit reutilizable (Button, Card, Badge, Input, Stepper, EmptyState, Toast)
        ├── stores/                            <-- authStore.ts (SecureStore), cartStore.ts (AsyncStorage), editorDraftStore.ts
        └── features/
            ├── catalogo/                      <-- ProductCard, CategoryChips, VariantSelector
            ├── editor/                        <-- math/editorEscalas.ts (port 1:1), MockupCanvas.tsx, DpiBadge.tsx, RotationControls.tsx
            ├── carrito/                       <-- SublimacionProgressBar.tsx, CartItemCard.tsx, quoteMapper.ts
            ├── checkout/                      <-- PaymentMethodSelector.tsx, TransferInstructionsCard.tsx, checkoutPayload.ts
            └── perfil/                        <-- OrderCard.tsx, DownloadPackCard.tsx, ProfileDataForm.tsx, SecurityTab.tsx
```

---

## 6. Sistema de Diseño Compartido (Paridad con `tokens.css`)

Se reutilizará exactamente la identidad visual definida en [`src/main/resources/static/css/tokens.css`](../src/main/resources/static/css/tokens.css):

| Token | Tema Claro (*Studio Editorial Light*) | Tema Oscuro (*Obsidian Print Studio*) | Uso Mobile |
| :--- | :--- | :--- | :--- |
| `bg` | `#FAFAFC` | `#09090B` | Fondo de pantallas y SafeArea |
| `surface` / `surface2` | `#FFFFFF` / `#F3F4F8` | `#111318` / `#181B23` | Cards, bottom sheets, tab bar |
| `border` | `#E2E6EF` | `#262B38` | Separadores e inputs |
| `text` / `textMuted` | `#0F172A` / `#475569` | `#F8FAFC` / `#94A3B8` | Jerarquía tipográfica (`Space Grotesk` + `Inter`) |
| `primary` | `#4F46E5` | `#818CF8` | CTAs principales, tab activo, enlaces |
| `accent` | `#D9480F` | `#FB923C` | Badges destacados, acciones de personalización |
| `success` / `warning` / `danger` | `#0D6E4E` / `#9A5508` / `#B4232C` | `#4ADE9E` / `#FBBF49` / `#FF7D85` | Estados de pedido, calidad DPI (excelente/buena/baja), errores |

---

## 7. Plan de Implementación por Fases (TDD: Red-Green-Refactor)

Todas las fases respetarán la disciplina de `AGENTS.md`: **pruebas automatizadas primero (Red)** con estructura estricta `// ARRANGE`, `// ACT`, `// ASSERT` y nomenclatura `should[ExpectedBehavior]_[WhenSpecificCondition]()`, luego implementación mínima (Green) y refactorización limpia.

### Fase 0: Preparación del Entorno y Scaffolding Base
- [x] Proyecto Expo SDK 58 + TypeScript Strict creado en `/mobile` con Expo Router (`src/app/`), TanStack Query, Zustand, `expo-secure-store`, `expo-image`, `expo-file-system`, `expo-sharing`, `expo-image-picker`, `expo-clipboard`, `lucide-react-native`, `jest-expo` y `@testing-library/react-native`.
- [x] Configurado `mobile/app.json` (scheme `mzsublimaciones`, permisos de fotos iOS), `mobile/.env.example`, `mobile/.env.local` (`http://192.168.1.20:8080`) y mockups copiados en `mobile/assets/mz/`.
- [x] Cliente HTTP base (`mobile/src/api/client.ts`), Design Tokens (`mobile/src/theme/tokens.ts`), pantalla de diagnóstico/conectividad (`mobile/src/app/index.tsx`) y tests AAA en verde (`npm test` + `npm run typecheck`).
- [ ] **Prueba física pendiente del usuario:** levantar Spring Boot y escanear el QR desde **Expo Go en iPhone** verificando estado **"Backend conectado"**.

### Fase 0.5: Micro-ajustes de Soporte Mobile en Backend Spring Boot
- [x] `GET /api/auth/me`: tests unitarios + integración seguridad (`401` anónimo, `200` con `Bearer` JWT sin password, `403` deshabilitado).
- [x] `GET /api/publico/taller`: tests + endpoint JSON con dirección, coordenadas, zoom acotado y enlaces OSM/Google Maps.
- [x] Retorno móvil seguro de Mercado Pago: `MobileReturnUrlValidator`, puente `GET /app/pago-retorno` (`302` con `mzsublimaciones://` siempre y `exp://` solo en `dev`/`test`, `400` ante open-redirect), soporte `mobileReturnUrl` en `CheckoutProRequest`, `CheckoutProService`, `CheckoutWebController` y `HttpMercadoPagoCheckoutProClient`.
- [x] **Verificación:** Suites `MobileSupportUnitTest`, `AuthControllerTest`, `AuthServiceTest`, `CheckoutProServiceTest`, `SecurityAccessTest` y `ProductionHardeningTest` 100% en verde.

### Fase 1: Fundación Mobile — API Client, Auth y Design System
- [x] **TDD:** Tests unitarios de `apiClient` (`src/__tests__/apiClient.test.ts`: inyección de `Bearer`, resolución de URLs relativas `/storage/public/...`, manejo de `401` limpiando sesión, parseo de `{ error }`).
- [x] **TDD:** Tests de `authStore` (`src/__tests__/authStore.test.ts`: login, registro, persistencia en `SecureStore`, logout, hidratación vía `GET /api/auth/me`).
- [x] Design System (`AppThemeProvider` Light/Dark/System + componentes base en `src/components/ui.tsx`: `AppButton`, `AppCard`, `AppBadge`, `AppInput`, `EmptyState`, `LoadingState`, `ErrorBanner`).
- [x] Pantallas `(auth)/login.tsx` y `(auth)/registro.tsx` conectadas al backend real.

### Fase 2: Inicio, Catálogo (4 Modos) y Detalle de Producto
- [x] **TDD:** Tests de filtrado/mapeo de catálogo (`src/__tests__/catalogLogic.test.ts`) para los 4 modos (`PERSONALIZAR`, `BASICOS`, `TAZAS`, `DISENOS_LISTOS`), chips dinámicos por etiqueta, talles opcionales deduplicados, colores por insumo/técnica y base de `cartStore` (`src/__tests__/cartStore.test.ts`).
- [x] Tab **Inicio** (`(tabs)/index.tsx`): accesos directos a los 4 catálogos con fotos de marca, carrusel de destacados en vivo y tarjeta del Taller con botones **"Cómo llegar"** + **"WhatsApp"**.
- [x] Tab **Catálogo** (`(tabs)/catalogo.tsx`): selector de los 4 modos, búsqueda en tiempo real, chips dinámicos por etiqueta, grilla responsive 2 columnas y pull-to-refresh.
- [x] **Detalle de Producto** (`producto/[id].tsx`): portada dinámica por color, precios minorista/mayorista y tramos según `GET /api/publico/tarifas`, selector de técnica (`SUBLIMACION`/`DTF`), color y talles opcionales, badge *"Disponible bajo producción"*, stepper de cantidad y alta directa al carrito con badge en vivo.

### Fase 3: Editor Nativo de Estampas (Gelato v3.2)
- [x] **TDD:** Portado 100% de la lógica pura de [`editor-escalas.js`](../src/main/resources/static/js/modulos/editor-escalas.js) y geometría normalizada de `editor-flujo.js` a `mobile/src/features/editor/math/editorEscalas.ts`, cubierto con `src/__tests__/editorEscalas.test.ts` (invariancia de DPI entre desktop 500px y móvil, clamping con rotación, doble cara y geometría exacta).
- [x] **TDD:** Servicio de subida multipart (`mobile/src/features/editor/uploadService.ts`) con validación local (PNG/JPEG, <= 10 MB) y tests en `src/__tests__/editorUpload.test.ts` contra `/api/publico/disenos/upload` y `/upload-doble-cara`.
- [x] Implementado `mobile/src/features/editor/MockupCanvas.tsx` y `mobile/src/app/editor.tsx`:
  - Selector de `TarifaEstampado` (`GET /api/publico/tarifas`) con escala bloqueada y selector de cara (`FRENTE` / `ESPALDA` + validación obligatoria en doble cara).
  - Mockups reales (`REMERA_FRENTE`, `REMERA_ESPALDA`, `TAZA`) con zona imprimible delimitada y carga desde galería iPhone con conversión automática compatible de HEIC a JPEG.
  - Gestos nativos de arrastre acotado (`Pan`) y rotación libre (`Rotation`) + controles rápidos (`Centrar`, `-15°`, `+15°`, `0°`, `Quitar`).
  - Badge de calidad DPI en vivo (**Baja <120**, **Buena 120–249**, **Excelente >=250**), dimensiones físicas en cm y guardado directo en `useCartStore` con `storageKey` + geometría exacta (`posXPct`, `posYPct`, `anguloGrados`, `anchoCm`, `altoCm`, `dpiCalculado`) más soporte de re-edición desde el Carrito.

### Fase 4: Carrito, Motor de Precios ($Q_{\text{sub}}$) y Checkout Dual
- [x] **TDD:** Tests de `cartStore` (`src/__tests__/cartStore.test.ts`) y `checkoutPayload.ts` (`src/__tests__/checkoutPayload.test.ts`: `buildCotizacionRequest`, `buildCheckoutProPayload` con geometría + `mobileReturnUrl`, `buildTransferenciaPayload`, `parsePagoRetornoUrl` Expo Go y custom scheme, `isSoloDigitalCart`, progreso $Q_{\text{sub}}$ y WhatsApp).
- [x] Tab **Carrito** (`(tabs)/carrito.tsx` + `SublimacionProgressBar.tsx`):
  - Recotización automática contra `POST /api/publico/carrito/cotizar`.
  - Barra de progreso de escala mayorista Sublimación (`TRAMO_1_MINORISTA` -> `TRAMO_2_SEMI_MAYORISTA` -> `TRAMO_3_MAYORISTA`).
  - Desglose de ahorro aplicado por línea/total, **Seña 50%** y **Saldo restante 50%**.
- [x] **Checkout** (`checkout.tsx`) y **Retorno de Pago** (`pago-retorno.tsx`):
  - Forma de entrega (`RETIRO`, `ENVIO` con dirección obligatoria, `DIGITAL` automático si todos los ítems son `DIGITAL_PACK`).
  - **Mercado Pago Checkout Pro**: validación de sesión iniciada, elección `SENA_50` / `TOTAL_100`, `WebBrowser.openAuthSessionAsync` con `Linking.createURL('pago-retorno')` y manejo de retorno `aprobado` / `pendiente` / `rechazado`.
  - **Transferencia Bancaria**: datos dinámicos de `GET /api/publico/configuracion-pago`, botones copiar Alias/CBU con `expo-clipboard`, registro en `POST /api/publico/pedidos` y enlace directo para enviar comprobante por WhatsApp.

### Fase 5: Mi Perfil, Seguimiento, Pago de Saldo y Descargas Seguras
- [x] **TDD:** Tests de helpers de perfil (`src/__tests__/perfilLogic.test.ts`: `calcularResumenPerfil`, `filtrarPedidosPerfil`, `puedePagarSaldoRestante`, `resolverEstadoPedidoUi`, `buildProtectedDownloadRequest`, sanitización de nombres y formateo de tamaños).
- [x] Tab **Perfil** (`(tabs)/perfil.tsx`) con KPIs resumen, pull-to-refresh y sus 4 secciones completas:
  1. **Mis Pedidos** (`PedidosSection.tsx`): filtros (`Todos` / `Activos` / `Entregados`), badges de estado operativo y desglose financiero (`Total` / `Abonado` / `Saldo`), botón **"Pagar saldo restante"** (`POST /api/cliente/pedidos/{id}/saldo-preferencia?mobileReturnUrl=...`) con retorno por *deep link*.
  2. **Mis Descargas** (`DescargasSection.tsx` + `packDownloadService.ts`): listado desde `GET /api/cliente/descargas`, estado bloqueado (con acceso directo a saldar) vs disponible, descarga en streaming autenticada con `Bearer` usando `File.downloadFileAsync` (`expo-file-system` SDK 58) con barra de porcentaje + apertura/guardado vía `expo-sharing`.
  3. **Mis Datos** (`DatosSection`): formulario editable (`GET/PUT /api/cliente/datos`) sincronizado con la sesión.
  4. **Seguridad** (`SeguridadSection`): selector de apariencia (`Sistema` / `Claro` / `Oscuro`), cambio de contraseña (`PUT /api/cliente/password`), cierre de sesión y baja de cuenta con confirmación doble (`DELETE /api/cliente/cuenta`).

### Fase 6 (Opcional — Post-MVP): Modo Staff (`ADMIN` / `EMPLEADO`) y Distribución
- [ ] **Modo Taller Móvil:** Si el JWT tiene rol `ADMIN` o `EMPLEADO`, mostrar acceso a la cola de pedidos (`/api/pedidos/taller`), avance de estados (`CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO`), visualización de geometría/diseños y alertas de reposición de stock (`/api/insumos-base/alertas`).
- [ ] **Notificaciones Push (futuro):** Expo Push Notifications cuando cambia el estado de un pedido a `TERMINADO` o se acredita un pago (requeriría guardar `expo_push_token` por usuario en backend).
- [ ] **Compilación y Distribución con EAS:** Perfiles `development`, `preview` (APK instalable directa para pruebas en celulares Android) y `production` (AAB para Google Play / IPA para TestFlight-App Store).

---

## 8. Matriz de Riesgos y Mitigaciones

| Riesgo | Probabilidad | Impacto | Mitigación |
| :--- | :---: | :---: | :--- |
| Conectividad desde celular físico/emulador al backend local (`localhost` falla, HTTP bloqueado en Android 9+) | Alta | Medio | Usar `10.0.2.2:8080` en emulador Android, IP LAN en Wi-Fi, habilitar `usesCleartextTraffic` **solo** en perfil `development` y usar HTTPS (ej. túnel/ngrok o servidor staging) para probar webhooks reales de Mercado Pago. |
| Diferencias de precisión entre el Editor Web (Fabric.js) y el Editor Móvil | Media | Alto | Reutilizar las mismas constantes de `MOCKUPS_CONFIG` y fórmulas de `editor-escalas.js` con tests cruzados que validen mismos `posXPct`, `posYPct`, `anchoCm`, `altoCm` y `dpiCalculado`. |
| Subida de imágenes muy pesadas desde cámara moderna (>10 MB HEIC/JPEG) | Alta | Medio | Pre-comprimir/convertir a JPEG/PNG con `expo-image-manipulator` solo cuando supere el límite o formato (conservando resolución suficiente para >=250 DPI) y mostrar alerta clara si supera 5 MB. |
| Rechazo en Google Play / App Store por pagos digitales o borrado de cuenta | Media | Alto | La app ya tiene `DELETE /api/cliente/cuenta` (cumple requisito de eliminación). **Ojo con Packs Digitales en iOS/Android:** Apple/Google tienen políticas estrictas sobre vender contenido 100% digital con pasarelas externas (Mercado Pago) dentro de apps de tienda; para distribución inicial en Android por APK/web o al publicar en tiendas, revisar esta regla antes de subir a producción. |
| `ClientePerfilController` rechaza rol `ADMIN` con `403` | Alta | Bajo | Detectar `rol` al iniciar sesión y evitar llamar a `/api/cliente/datos` si el usuario es `ADMIN`/`EMPLEADO`. |

---

## 9. Criterios de Aceptación Globales del MVP Móvil

1. Un cliente nuevo puede registrarse, navegar los 4 catálogos, personalizar una prenda o taza en el **Editor Nativo** (verificando bloqueo de escala por tarifa, rotación y badge DPI), agregarla al carrito y ver el cálculo real del servidor con barra $Q_{\text{sub}}$.
2. El cliente puede completar el checkout por **Mercado Pago (Seña 50% o Total 100%)** regresando automáticamente a la app, o por **Transferencia Bancaria** copiando el alias y abriendo WhatsApp con el mensaje prearmado.
3. Desde **Mi Perfil**, el cliente puede seguir sus pedidos, pagar un saldo pendiente y descargar un **Pack Digital** habilitado con autenticación segura.
4. La app soporta tema **Claro y Oscuro** alineados a `tokens.css` y pasa toda la suite de tests unitarios/integración (patrón AAA) sin romper ningún test del backend Spring Boot.

---

## 10. Decisiones Confirmadas (STOP GATE Aprobado)

1. **Ubicación del proyecto móvil:** Monorepo dentro de este repositorio en la carpeta `/mobile`.
2. **Micro-ajustes en Backend (Fase 0.5):** Aprobados (`GET /api/auth/me`, `GET /api/publico/taller` y puente seguro `GET /app/pago-retorno` + `mobileReturnUrl` para retorno de Mercado Pago hacia Expo Go `exp://` en `dev` y `mzsublimaciones://` en `prod`).
3. **Alcance MVP:** 100% enfocado en la **App Cliente** (Fases 0 a 5). La gestión administrativa (`ADMIN` / `EMPLEADO`) permanece en la web de escritorio.
4. **Dispositivo de prueba principal:** **iPhone físico con Expo Go** (sesión ya iniciada). Todas las librerías seleccionadas se mantienen 100% compatibles con Expo Go (sin módulos nativos custom que rompan Expo Go), conectando al backend local por IP LAN (ej. `http://192.168.1.20:8080`, verificando permiso de puerto `8080` en Firewall de Windows para red privada).
