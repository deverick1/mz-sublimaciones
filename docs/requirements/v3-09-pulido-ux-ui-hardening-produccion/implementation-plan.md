# Plan de Implementación Técnica — [M09] Pulido UX/UI Integral, Responsive & Hardening Producción

**Módulo:** `M09` (`v3-09-pulido-ux-ui-hardening-produccion`)  
**Estado Actual:** 🔄 En ejecución modular controlada (ATDD $\rightarrow$ TDD RED $\rightarrow$ GREEN $\rightarrow$ REFACTOR)  
**Artefactos Vinculados:** [`requirement.md`](requirement.md) · [`atdd.md`](atdd.md) · [`guia-despliegue-produccion.md`](guia-despliegue-produccion.md) · [`ADR-001`](../../adr/ADR-001-arquitectura-mvp-v3.md) · [`ROADMAP-MODULOS-MVP-V3.md`](../../ROADMAP-MODULOS-MVP-V3.md)

---

## 1. Análisis de Brecha (Gap Analysis: Código Actual vs. M09)

| Área Auditada | Estado Actual | Brecha a Resolver en `M09` |
| :--- | :--- | :--- |
| **Hardening HTTP & Logout** | `SecurityConfig` usa headers por defecto sin `Permissions-Policy`, `Referrer-Policy`, `frame-ancestors 'none'` ni `COOP`; `AuthController.logout()` expira cookie sin `Clear-Site-Data`. | Configurar `.headers(...)` defensivos en `SecurityConfig`, añadir `Clear-Site-Data` en `AuthController.logout()` y exponer `GET /api/publico/health`. |
| **Perfil `prod`** | Faltan `server.forward-headers-strategy=framework` (detrás de Nginx/TLS) e `include-stacktrace=never` / `include-exception=false`. | Endurecer `application-prod.properties` manteniendo `ddl-auto=validate`, `cookie-secure=true`, `S3` y `mail.enabled=true`. |
| **Accesibilidad & Mobile `/admin`** | En `barra-lateral.html`, los ítems usan `<div role="button">` sin botón hamburguesa móvil visible en `panel-gestion.html` ni skip link; `pedidos.html`/`clientes.html` carecen de `role="region"` + `tabindex="0"` y `th[scope="col"]`. | Reemplazar por `<button type="button" class="nav-item">`, incorporar skip link, `#adminSidebarToggle` móvil con backdrop y `Escape`, `.table-wrapper` accesible con `thead` sticky y `:focus-visible`. |
| **UI Dashboard `M08` (`reportes.html`/`js`)** | `reportes.html` y `reportes.js` solo consumen el endpoint legado `FIN-02` (`/api/reportes/financiero`), sin mostrar ganancia neta `M08`, costos, margen, alertas ni bandeja de emails. | Ampliar `reportes.html`, `reportes.js` (construcción DOM sin XSS) y `admin.css` integrando `/api/reportes/dashboard` y `/api/admin/notificaciones-email` sin romper ningún ID legado. |
| **Cobertura `ViewRenderingTest`** | Solo verifica 7 de los 16 archivos JS del proyecto; no verifica `<meta name="viewport">` ni headers/perfil `prod`. | Ampliar `ViewRenderingTest` dinámicamente a los 16 `.js` + atributos HTML y crear `ProductionHardeningTest`. |

---

## 2. Diagrama de Arquitectura en Producción (`flowchart TD`)

```mermaid
flowchart TD
    USR["Cliente Web / Movil / Operador"] -->|"HTTPS TLS 1.3 + HSTS"| PROXY["Reverse Proxy Nginx (X-Forwarded-Proto)"]
    PROXY -->|"HTTP + Forwarded Headers"| APP["Spring Boot 3.5.14 (perfil prod, JWT + Cookie Secure)"]
    APP -->|"Spring Security Headers"| SEC["nosniff + frame-ancestors none + COOP + Referrer + Permissions"]
    APP -->|"Flyway V1-V5 + ddl-auto=validate"| DB["MySQL 8 (BigDecimal DECIMAL 12,2 + PESSIMISTIC_WRITE)"]
    APP -->|"ObjectStorageService (s3)"| S3["AWS S3 / R2 / MinIO (public/ y private/ streaming)"]
    APP -->|"Checkout Pro + Webhook HMAC"| MP["Mercado Pago API"]
    APP -->|"@Async AFTER_COMMIT"| SMTP["SMTP JavaMailSender (NotificacionEmail)"]
```

---

## 3. Plan Detallado por Fases TDD

1. **Fase 2 — TDD RED:** Crear `ProductionHardeningTest.java` y ampliar `ViewRenderingTest.java` (16 scripts JS + `lang="es"`/`viewport`), ejecutando `./mvnw.cmd test "-Dtest=ProductionHardeningTest,ViewRenderingTest"` y verificando fallo esperado.
2. **Fase 3 — TDD GREEN:** Implementar `PublicHealthController`, cabeceras en `SecurityConfig`, `Clear-Site-Data` en `AuthController`, endurecimiento `application-prod.properties` y pulido HTML/CSS/JS en `/admin`.
3. **Fase 4 — TDD REFACTOR & Cierre MVP v3.1:** Re-validar `node --check` sobre los 16 `.js`, correr la suite completa `./mvnw.cmd test`, redactar `walkthrough.md` y actualizar `ROADMAP-MODULOS-MVP-V3.md` al 100% (`9/9` módulos).

---

## 4. Riesgos Técnicos y Mitigaciones

| Riesgo | Impacto | Mitigación Planificada |
| :--- | :--- | :--- |
| **`COOP: same-origin` bloqueando ventanas de Mercado Pago** | Fallo de retorno en Checkout Pro Web. | Configurar `same-origin-allow-popups` en `Cross-Origin-Opener-Policy`. |
| **Encabezado `Clear-Site-Data` rompiendo `AuthControllerTest` o `SecurityAccessTest`** | Falsos negativos en pruebas unitarias de logout. | Verificar `AuthControllerTest` esperando solo `204` + expiración cookie (sigue siendo compatible) y sumar aserción explícita en `ProductionHardeningTest`. |
| **Inyección XSS al renderizar datos de alertas/emails en `reportes.js`** | Vulnerabilidad DOM XSS en vista `ADMIN`. | Prohibir HTML concatenado para datos externos; construir tarjetas/botones mediante `document.createElement` + `textContent`. |
| **Cambio de etiqueta `<div class="nav-item">` a `<button class="nav-item">` alterando estilos** | Desalineación visual en barra lateral del panel. | Resetear explícitamente `button.nav-item` (`border: 0; background: transparent; width: 100%; text-align: left;`) en `admin.css`. |
