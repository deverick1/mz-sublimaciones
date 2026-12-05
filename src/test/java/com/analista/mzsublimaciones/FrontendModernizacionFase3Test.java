package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD (AAA) para la Fase 3 del Plan de Modernización UI & Frontend:
 * - Toasts en Top Layer con popover="manual", región accesible, botón cerrar y ariaNotify
 * - Anillos :focus-visible de alto contraste (sin outline 24%/26% degradado en :focus)
 * - Ergonomía táctil >= 44px bajo @media (pointer: coarse)
 * - Skip link visible al recibir foco en todas las páginas públicas y en /admin
 * - Sin <label for="..."> duplicados en /admin, aria-controls en #navToggle y aria-label dinámico en #cartBtn
 * - Íconos de cierre unificados con Lucide x (sin caracteres literales ✕ en plantillas)
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase3Test {

    private static final Path TIENDA_CSS_PATH = Path.of("src/main/resources/static/css/tienda.css").toAbsolutePath();
    private static final Path CARRITO_CSS_PATH = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
    private static final Path PERFIL_CSS_PATH = Path.of("src/main/resources/static/css/perfil.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();
    private static final Path UTILIDADES_JS_PATH = Path.of("src/main/resources/static/js/core/utilidades.js").toAbsolutePath();
    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
    private static final Path CARRITO_ESTADO_JS_PATH = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("F3-TOAST-01: Toasts de Tienda y Admin usan popover=\"manual\" en región accesible con botón cerrar y live regions en formularios Admin")
    void shouldUseTopLayerManualPopoverToastsAndAdminLiveRegions_whenStoreAndAdminAreRendered() throws Exception {
        // ARRANGE
        String utilidadesJs = Files.readString(UTILIDADES_JS_PATH, StandardCharsets.UTF_8);
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH, StandardCharsets.UTF_8);
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);

        // ACT
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Tienda toast en Top Layer con popover="manual" y botón cerrar
        assertTrue(homeHtml.contains("role=\"region\" aria-label=\"Notificaciones\""),
                "notificacion-toast.html debe envolver el toast en role=\"region\" aria-label=\"Notificaciones\"");
        assertTrue(homeHtml.contains("id=\"toast\" popover=\"manual\""),
                "#toast debe declarar popover=\"manual\"");
        assertTrue(homeHtml.contains("popovertarget=\"toast\" popovertargetaction=\"hide\""),
                "#toast debe incluir botón explícito de cierre con popovertargetaction=\"hide\"");

        // ASSERT — Admin toast global en Top Layer y toasts inline con role="status" aria-live="polite"
        assertTrue(adminHtml.contains("id=\"adminGlobalToast\" popover=\"manual\""),
                "#adminGlobalToast debe declarar popover=\"manual\"");
        assertTrue(adminHtml.contains("popovertarget=\"adminGlobalToast\" popovertargetaction=\"hide\""),
                "#adminGlobalToast debe incluir botón de cierre con popovertargetaction=\"hide\"");
        assertTrue(adminHtml.contains("id=\"insumoToast\" role=\"status\" aria-live=\"polite\""),
                "#insumoToast debe declarar role=\"status\" aria-live=\"polite\"");
        assertTrue(adminHtml.contains("id=\"clienteToast\" role=\"status\" aria-live=\"polite\""),
                "#clienteToast debe declarar role=\"status\" aria-live=\"polite\"");
        assertTrue(adminHtml.contains("id=\"pedidoToast\" role=\"status\" aria-live=\"polite\""),
                "#pedidoToast debe declarar role=\"status\" aria-live=\"polite\"");
        assertTrue(adminHtml.contains("id=\"pagoToast\" role=\"status\" aria-live=\"polite\""),
                "#pagoToast debe declarar role=\"status\" aria-live=\"polite\"");

        // ASSERT — Feature detection de popover y ariaNotify + pausa por foco/hover + animación Top Layer
        assertTrue(utilidadesJs.contains("Object.hasOwn(HTMLElement.prototype, 'popover')"),
                "utilidades.js debe hacer feature detection de Popover API");
        assertTrue(utilidadesJs.contains("ariaNotify"),
                "utilidades.js debe invocar document.ariaNotify cuando esté disponible");
        assertTrue(dashboardJs.contains("Object.hasOwn(HTMLElement.prototype, 'popover')"),
                "dashboard.js debe hacer feature detection de Popover API para #adminGlobalToast");
        assertTrue(tiendaCss.contains(".toast:is(:popover-open") && tiendaCss.contains("transition-behavior: allow-discrete;"),
                "tienda.css debe estilizar .toast:is(:popover-open, ...) con transition-behavior: allow-discrete separado");
        assertTrue(adminCss.contains("admin-global-toast") && adminCss.contains(":popover-open"),
                "admin.css debe soportar :popover-open para #adminGlobalToast");
    }

    @Test
    @DisplayName("F3-FOCUS-01: Inputs usan :focus-visible de alto contraste en lugar de :focus con outline al 24%/26%")
    void shouldUseHighContrastFocusVisibleOutlinesWithoutFadedFocusRings_whenCssFilesAreChecked() throws Exception {
        // ARRANGE
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String carritoCss = Files.readString(CARRITO_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);
        Pattern lowContrastFocusOutline = Pattern.compile("outline:\\s*2px\\s+solid\\s+color-mix\\([^)]*(?:24%|26%)");

        // ACT & ASSERT
        assertFalse(lowContrastFocusOutline.matcher(tiendaCss).find(),
                "tienda.css no debe degradar el anillo de foco con color-mix 24%");
        assertFalse(lowContrastFocusOutline.matcher(carritoCss).find(),
                "carrito.css no debe degradar el anillo de foco con color-mix 24%");
        assertFalse(lowContrastFocusOutline.matcher(adminCss).find(),
                "admin.css no debe degradar el anillo de foco con color-mix 24%/26%");

        assertTrue(tiendaCss.contains("#registerForm input:focus-visible"),
                "tienda.css debe aplicar :focus-visible de alto contraste en inputs");
        assertTrue(carritoCss.contains(".chk-group input:focus-visible"),
                "carrito.css debe aplicar :focus-visible de alto contraste en checkout");
        assertTrue(adminCss.contains(".field input:focus-visible"),
                "admin.css debe aplicar :focus-visible de alto contraste en formularios admin");
    }

    @Test
    @DisplayName("F3-TOUCH-01: Tienda, Carrito, Perfil y Admin garantizan objetivos táctiles >= 44px bajo @media (pointer: coarse)")
    void shouldEnforce44pxTouchTargetsUnderCoarsePointer_whenCssFilesAreChecked() throws Exception {
        // ARRANGE
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String carritoCss = Files.readString(CARRITO_CSS_PATH, StandardCharsets.UTF_8);
        String perfilCss = Files.readString(PERFIL_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);

        // ACT & ASSERT
        assertTrue(tiendaCss.contains("@media (pointer: coarse)") && tiendaCss.contains("min-height: 44px"),
                "tienda.css debe declarar @media (pointer: coarse) con objetivos táctiles de 44px");
        assertTrue(carritoCss.contains("@media (pointer: coarse)") && carritoCss.contains(".qty-btn") && carritoCss.contains("min-height: 44px"),
                "carrito.css debe agrandar .qty-btn y controles táctiles a 44px en pointer: coarse");
        assertTrue(perfilCss.contains("@media (pointer: coarse)") && perfilCss.contains(".perfil-dialog__close") && perfilCss.contains("min-height: 44px"),
                "perfil.css debe agrandar controles táctiles a 44px en pointer: coarse");
        assertTrue(adminCss.contains("@media (pointer: coarse)") && adminCss.contains(".drawer-close") && adminCss.contains(".foto-remove") && adminCss.contains("min-height: 44px"),
                "admin.css debe agrandar controles táctiles pequeños a 44px en pointer: coarse");
    }

    @ParameterizedTest(name = "F3-SKIP-01: Ruta pública {0} incluye skip link hacia #top con destino focuseable")
    @ValueSource(strings = {"/", "/catalogo-personalizado", "/carrito", "/perfil"})
    @DisplayName("F3-SKIP-01: Páginas públicas incluyen skip link visible al enfocar hacia <main id=\"top\" tabindex=\"-1\">")
    void shouldIncludeSkipLinkAndFocusableMainTarget_whenPublicPagesAreRendered(String route) throws Exception {
        // ARRANGE
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);

        // ACT & ASSERT
        mockMvc.perform(get(route))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<a href=\"#top\" class=\"visually-hidden skip-link\">Saltar al contenido principal</a>"),
                        containsString("id=\"top\""),
                        containsString("tabindex=\"-1\"")
                )));

        assertTrue(tiendaCss.contains(".visually-hidden:where(:not(:focus-within, :active))") && tiendaCss.contains(".skip-link:focus-visible"),
                "tienda.css debe mostrar .skip-link al recibir foco");
        assertTrue(adminCss.contains(".visually-hidden:where(:not(:focus-within, :active))") && adminCss.contains(".skip-link:focus-visible"),
                "admin.css debe mostrar .skip-link al recibir foco");
    }

    @Test
    @DisplayName("F3-A11Y-01: Sin <label for> duplicados en /admin, #navToggle con aria-controls y #cartBtn con nombre accesible dinámico")
    void shouldHaveUniqueLabelTargetsInAdminAndCompleteHeaderAria_whenPagesAreRendered() throws Exception {
        // ARRANGE
        String carritoEstadoJs = Files.readString(CARRITO_ESTADO_JS_PATH, StandardCharsets.UTF_8);
        Pattern labelForPattern = Pattern.compile("<label\\b[^>]*\\bfor=\"([^\"]+)\"");

        // ACT
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Ningún id repetido en múltiples <label for="..."> dentro de /admin
        Map<String, Integer> forCounts = new HashMap<>();
        Matcher matcher = labelForPattern.matcher(adminHtml);
        while (matcher.find()) {
            String targetId = matcher.group(1);
            forCounts.merge(targetId, 1, Integer::sum);
        }
        Map<String, Integer> duplicates = new HashMap<>();
        forCounts.forEach((id, count) -> {
            if (count > 1) duplicates.put(id, count);
        });
        assertEquals(Map.of(), duplicates,
                "No debe haber <label for=\"...\"> duplicados apuntando al mismo control en /admin: " + duplicates);
        assertFalse(adminHtml.contains("<label>Catálogo de publicación</label>"),
                "Catálogo de publicación debe usar <span class=\"field-group-label\"> y no un <label> sin control asociado");

        // ASSERT — Cabecera: #navToggle con aria-controls="mainNav" y #cartBtn con aria-label dinámico
        assertTrue(homeHtml.contains("id=\"navToggle\"") && homeHtml.contains("aria-controls=\"mainNav\""),
                "#navToggle debe declarar aria-controls=\"mainNav\"");
        assertTrue(homeHtml.contains("id=\"cartBtn\" aria-label=\"Carrito, 0 artículos\""),
                "#cartBtn debe inicializar un nombre accesible descriptivo");
        assertTrue(homeHtml.contains("id=\"cartCount\" aria-hidden=\"true\""),
                "#cartCount debe llevar aria-hidden=\"true\" para evitar lectura duplicada en lectores de pantalla");
        assertTrue(carritoEstadoJs.contains("formatCartAriaLabel") && carritoEstadoJs.contains("cartBtn.setAttribute('aria-label'"),
                "carrito-estado.js debe actualizar dinámicamente el aria-label de #cartBtn");
    }

    @Test
    @DisplayName("F3-ICONS-01: Botones de cierre unifican ícono Lucide x sin caracteres literales ✕ en plantillas")
    void shouldUseLucideXIconsInsteadOfLiteralCrossCharacters_whenRenderedTemplatesAreChecked() throws Exception {
        // ARRANGE & ACT
        String carritoHtml = mockMvc.perform(get("/carrito"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        assertFalse(carritoHtml.contains(">✕<"), "modal-checkout.html no debe usar el carácter literal ✕");
        assertFalse(adminHtml.contains(">✕<"), "Las plantillas de /admin no deben usar el carácter literal ✕ en botones de cierre");
        assertTrue(carritoHtml.contains("id=\"orderClose\" aria-label=\"Cerrar ventana de pago\"><i data-lucide=\"x\" aria-hidden=\"true\"></i>"),
                "#orderClose debe usar ícono Lucide x");
    }
}
