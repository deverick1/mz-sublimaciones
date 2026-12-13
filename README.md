# MZ Sublimaciones

Plataforma web e-commerce y panel interno de gestión para taller de sublimación textil, estampado DTF y packs digitales (**MVP v3.2**).

---

## Stack Tecnológico

- **Backend:** Java 17, Spring Boot `3.5.14`, Spring Web, Spring Data JPA, Spring Security (JWT + Cookie `HttpOnly`, RBAC de 3 roles: `ADMIN`, `EMPLEADO`, `CLIENTE`), Spring Mail (`@Async`).
- **Base de datos y migraciones:** MySQL 8+ (`mz_2026` en perfil `dev`) y Flyway (`V1`–`V11`).
- **Frontend:** Thymeleaf, CSS con design tokens claro/oscuro (`tokens.css`, `tema.js`, `iconos.js`), JavaScript modular sin bundler, **Fabric.js** (editor online de estampas) y **Leaflet 1.9.4 + OpenStreetMap** (mapa del taller).
- **Pagos e infraestructura:** Mercado Pago SDK `3.7.0` (Checkout Pro + Webhooks HMAC-SHA256) y almacenamiento abstraído (`ObjectStorageService` local o S3 compatible mediante AWS SDK v2).

---

## Funcionalidades Principales

### Tienda Pública y Cliente
- **Inicio y Mapa del Taller:** Presentación de servicios/categorías y mapa interactivo basado en **OpenStreetMap + Leaflet 1.9.4** (sin requerir API key de pago) ubicado en `Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina`.
- **Catálogo Filtrable (`/catalogo`):** Vistas para *Personalizar*, *Básicos*, *Tazas* y *Diseño Listo*, con badges/etiquetas dinámicas, modal de detalle y selector de talles opcionales configurables por producto.
- **Editor Online de Estampas (`/editor`, estilo Gelato `M10`–`M13`):** Canvas interactivo con selección de tamaño según `TarifaEstampado`, escalas bloqueadas proporcionalmente, rotación libre/rápida, cálculo de DPI físico en tiempo real, caras `FRENTE`/`ESPALDA`, accesibilidad por teclado/táctil y persistencia de geometría (`pos_x_pct`, `pos_y_pct`, `angulo_grados`, `ancho_cm`, `alto_cm`, `dpi_calculado`) hacia taller (`Flyway V6`).
- **Carrito y Motor de Precios (`BigDecimal`):** Cálculo automático de tramos mayoristas de sublimación ($Q_{\text{sub}}$), tarifas DTF (incluyendo mínimo de compra de 1 m) y elección entre **Seña 50%** o **Total 100%** vía Mercado Pago o transferencia bancaria.
- **Mi Perfil (`/perfil`):** Seguimiento de *Mis Pedidos*, pago de saldo restante y sección *Mis Descargas* con control anti-IDOR y desbloqueo automático al completar el 100% del pago.

### Panel de Gestión (`/admin`)
- **Pedidos y Cola de Taller:** Gestión de estados operativos (`CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO`), visualización de archivos y guía geométrica de estampa, alertas de stock *A Producir*, bloqueo de entrega con saldo pendiente, pedidos presenciales en mostrador y caja de saldos.
- **Productos (`stock.html`):** CRUD de insumos/productos con asignación explícita a catálogos (*Personalizar*, *Básicos*, *Tazas*), etiqueta visible configurable (`V9`), talles opcionales (`V11`) y portadas JPEG/PNG/WebP en `ObjectStorageService`.
- **Packs PDFs (`packs-pdf.html`):** Módulo exclusivo para crear y administrar packs digitales (`DIGITAL_PACK`) publicados en *Diseño Listo*, con carga streaming validada por magic bytes (`.pdf`, `.zip`, `.rar`, `.7z`, `.gz`, `.tgz`, `.tar.gz`), imagen de muestra y precio libre.
- **Costos y Tarifas:** Administración de **Tarifas de estampa** (`tarifas.html`) y **Calculadora de costos** (`calculadora.html`, `V8`) para Sublimación y DTF (metros, prendas, bajadas de plancha, compra mínima y tabla frente/espalda).
- **Pagos y Transferencias:** Configuración editable de alias/CBU/CVU/titular para transferencia bancaria (`V7`) y registro de pagos/saldos.

---

## Migraciones de Base de Datos (Flyway)

Ubicadas en [`src/main/resources/db/migration/`](src/main/resources/db/migration/):

| Versión | Archivo | Propósito |
| :---: | :--- | :--- |
| `V1` | `V1__m01_fundacion_seguridad_cliente_usuario.sql` | Esquema base, usuarios, roles RBAC y vínculo cliente-usuario |
| `V2` | `V2__m02_insumos_tarifas_catalogo.sql` | Insumos base, movimientos de stock, tarifas y catálogo |
| `V3` | `V3__m04_packs_digitales_descarga.sql` | Packs digitales y descarga segura |
| `V4` | `V4__m05_checkout_mercadopago_webhooks.sql` | Checkout Pro, pagos idempotentes y webhooks |
| `V5` | `V5__m08_notificaciones_email.sql` | Registro de notificaciones email asíncronas |
| `V6` | `V6__m12_editor_geometria_estampa.sql` | Persistencia de geometría y DPI de estampa para taller |
| `V7` | `V7__configuracion_pago_transferencia.sql` | Datos configurables de transferencia bancaria |
| `V8` | `V8__calculadora_costos_admin.sql` | Parámetros y dimensiones de la calculadora de costos admin |
| `V9` | `V9__etiqueta_productos_catalogo.sql` | Etiqueta dinámica visible en catálogo por producto |
| `V10` | `V10__limpiar_tabla_legada_producto_fotos_variantes.sql` | Limpieza de tabla legada `producto_fotos_variantes` |
| `V11` | `V11__talles_opcionales_productos.sql` | Soporte de talles opcionales editables por producto |
| `V12` | `V12__precio_bajada_plancha_global.sql` | Configuración global de tarifa de bajada de plancha |
| `V12.1` | `V12.1__pedido_item_disenos_base.sql` | Crea los diseños de ítems antes de que V13 agregue la previsualización |
| `V13` | `V13__preview_mockup_disenos.sql` | Claves de previsualización de archivos y diseños |
| `V14` | `V14__variantes_y_relaciones_jpa.sql` | Variantes de producto y relaciones entre pedidos, ítems y pagos |
| `V15` | `V15__tarifas_taza_y_categoria_productos.sql` | Categorías de productos en tarifas y normalización de tazas |
| `V16` | `V16__blanqueo_clave_cliente_y_auditoria.sql` | Blanqueo de claves y auditoría de seguridad |

---

## Almacenamiento de Archivos y Retención

- **`ObjectStorageService`:** Abstrae almacenamiento local (`STORAGE_PROVIDER=local` en `./data/storage` bajo prefijos `public/` y `private/`) y almacenamiento S3 compatible (`STORAGE_PROVIDER=s3` para perfil `prod`).
- **Diseños personalizados de pedidos (`DisenoStorage`):** El checkout admite adjuntar imágenes PNG/JPEG de hasta 5 MB por archivo (máximo 20 archivos y 20 MB en total por pedido). Los diseños temporales se conservan 7 días desde que el pedido entra en producción; una tarea programada revisa vencimientos cada 5 minutos y elimina archivos vencidos o de pedidos cancelados pendientes. Por defecto se guardan en `./data/designs` (`DESIGN_STORAGE_DIR` / `DESIGN_STORAGE_PROVIDER=local`), y tanto `./data/designs` como `./data/storage` deben residir en volumen persistente con respaldo en producción.

---

## Configuración y Variables de Entorno

Definidas en `src/main/resources/application.properties`, `application-dev.properties` y `application-prod.properties`:

| Categoría | Variables |
| :--- | :--- |
| **Base de datos y servidor** | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `SERVER_PORT` |
| **Seguridad JWT** | `JWT_SECRET`, `JWT_EXPIRATION_MS`, `AUTH_COOKIE_SECURE` |
| **Object Storage y Multipart** | `STORAGE_PROVIDER`, `STORAGE_LOCAL_DIR`, `STORAGE_PUBLIC_BASE_URL`, `STORAGE_S3_ENDPOINT`, `STORAGE_S3_REGION`, `STORAGE_S3_BUCKET`, `STORAGE_S3_ACCESS_KEY`, `STORAGE_S3_SECRET_KEY`, `STORAGE_S3_PATH_STYLE`, `MAX_UPLOAD_FILE_SIZE`, `MAX_UPLOAD_REQUEST_SIZE` |
| **Diseños temporales** | `DESIGN_STORAGE_DIR`, `DESIGN_STORAGE_PROVIDER` |
| **Mercado Pago** | `MERCADOPAGO_ACCESS_TOKEN`, `MERCADOPAGO_WEBHOOK_SECRET` |
| **Email SMTP (`@Async`)** | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`, `MAIL_FROM`, `MAIL_ENABLED` |
| **Mapa del taller (OSM)** | `BUSINESS_ADDRESS`, `BUSINESS_LAT`, `BUSINESS_LNG`, `BUSINESS_MAP_ZOOM` *(opcional fallback: `GOOGLE_MAPS_API_KEY`)* |

---

## Ejecución Local y Pruebas

### Requisitos
- **JDK 17+**
- **MySQL 8+** con la base `mz_2026` disponible para el perfil `dev` por defecto (`spring.profiles.default=dev`).

### Arrancar la aplicación
```powershell
# Windows (PowerShell)
.\mvnw.cmd spring-boot:run
```
```bash
# Linux / macOS
./mvnw spring-boot:run
```

### Ejecutar pruebas automatizadas
```powershell
# Suite completa (PowerShell)
.\mvnw.cmd test

# Filtrar clases específicas en PowerShell (usar comillas en -Dtest)
.\mvnw.cmd test "-Dtest=ViewRenderingTest,FrontendDesignSystemYPerfilTest"
```

---

## Documentación Relacionada

- [Directrices para Agentes (`AGENTS.md`)](AGENTS.md)
- [Roadmap de Módulos MVP v3 (`docs/ROADMAP-MODULOS-MVP-V3.md`)](docs/ROADMAP-MODULOS-MVP-V3.md)
- [Decisión de Arquitectura ADR-001](docs/adr/ADR-001-arquitectura-mvp-v3.md)
- [Guía Editor Gelato v3.2](docs/GUIA-IMPLEMENTACION-EDITOR-GELATO-V3.2.md)
- [Guía de Despliegue a Producción](docs/requirements/v3-09-pulido-ux-ui-hardening-produccion/guia-despliegue-produccion.md)
