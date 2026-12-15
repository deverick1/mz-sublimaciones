package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.controller.HomeController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD/AAA para el rediseño Frontend integral:
 * Tokens + Tema Claro/Oscuro, Menú "Hola, usuario" accesible (Popover + Anchor) y Mi Perfil moderno.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendDesignSystemYPerfilTest {

    private static final Path TOKENS_CSS_PATH = Path.of("src/main/resources/static/css/tokens.css").toAbsolutePath();
    private static final Path TIENDA_CSS_PATH = Path.of("src/main/resources/static/css/tienda.css").toAbsolutePath();
    private static final Path PERFIL_CSS_PATH = Path.of("src/main/resources/static/css/perfil.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();

    private static final Path TEMA_JS_PATH = Path.of("src/main/resources/static/js/core/tema.js").toAbsolutePath();
    private static final Path NAVEGACION_JS_PATH = Path.of("src/main/resources/static/js/core/navegacion.js").toAbsolutePath();
    private static final Path PERFIL_JS_PATH = Path.of("src/main/resources/static/js/perfil.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "UI-THEME-01: Ruta {0} declara color-scheme, tokens.css, tema.js y botón de tema")
    @ValueSource(strings = {
            "/",
            "/catalogo-personalizado",
            "/catalogo-basicos",
            "/catalogo-tazas",
            "/catalogo-disenos-listos",
            "/carrito",
            "/editor",
            "/perfil",
            "/admin"
    })
    @DisplayName("UI-THEME-01: Todas las rutas cargan meta color-scheme, tokens.css, tema.js y toggle accesible")
    void shouldIncludeThemeTokensMetaAndToggleAcrossAllPages_whenRoutesAreRendered(String route) throws Exception {
        // ARRANGE
        var req = get(route);

        // ACT
        ResultActions res = mockMvc.perform(req);

        // ASSERT
        String expectedToggleId = "/admin".equals(route)
                ? "id=\"adminThemeToggle\""
                : ("/editor".equals(route) ? "data-theme-toggle" : "id=\"themeToggleBtn\"");

        res.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<meta name=\"color-scheme\" content=\"light dark\">"),
                        containsString("css/tokens.css"),
                        containsString("js/core/tema.js"),
                        containsString("data-theme-toggle"),
                        containsString(expectedToggleId)
                )));
    }

    @Test
    @DisplayName("UI-MENU-01: Cabecera pública incluye popover accesible de usuario con invoker, roles y sin selector duplicado de apariencia")
    void shouldRenderAccessibleUserPopoverDropdownInHeader_whenStorePagesAreRendered() throws Exception {
        // ARRANGE
        var homeReq = get("/");
        var perfilReq = get("/perfil");

        // ACT
        ResultActions homeRes = mockMvc.perform(homeReq);
        ResultActions perfilRes = mockMvc.perform(perfilReq);

        // ASSERT
        var matcher = allOf(
                containsString("id=\"userChipBtn\""),
                containsString("commandfor=\"userMenu\""),
                containsString("command=\"toggle-popover\""),
                containsString("id=\"userMenu\""),
                containsString("popover=\"auto\""),
                containsString("focusgroup=\"menu nomemory\""),
                containsString("id=\"menuItemAdmin\""),
                containsString("id=\"menuItemPerfil\""),
                not(containsString("id=\"menuItemPedidos\"")),
                containsString("id=\"menuItemDescargas\""),
                not(containsString("user-menu-theme-section")),
                not(containsString("data-theme-choice=")),
                containsString("id=\"logoutBtn\"")
        );
        homeRes.andExpect(status().isOk()).andExpect(content().string(matcher));
        perfilRes.andExpect(status().isOk()).andExpect(content().string(matcher));
    }

    @Test
    @DisplayName("UI-PERFIL-01: /perfil comparte cabecera pública, carrito y usa <dialog> nativo para eliminar cuenta")
    void shouldRenderRedesignedProfileWithSharedHeaderAndNativeDeleteDialog_whenPerfilRouteIsRequested() throws Exception {
        // ARRANGE
        var req = get("/perfil");

        // ACT
        ResultActions res = mockMvc.perform(req);

        // ASSERT
        res.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"cartBtn\""),
                        containsString("id=\"userChipBtn\""),
                        containsString("<dialog"),
                        containsString("id=\"deleteOverlay\""),
                        containsString("id=\"deleteConfirmInput\""),
                        containsString("id=\"cancelDeleteBtn\""),
                        containsString("id=\"confirmDeleteBtn\""),
                        containsString("css/perfil.css"),
                        containsString("js/perfil.js")
                )));
    }

    @Test
    @DisplayName("UI-CSS-01: Tokens light-dark(), animaciones top-layer limpias sin @view-transition y Dropdown/Dialog modernos en CSS")
    void shouldDefineModernLightDarkMotionAndDropdownContracts_whenCssFilesAreInspected() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(TOKENS_CSS_PATH), "Debe existir static/css/tokens.css");
        assertTrue(Files.exists(TIENDA_CSS_PATH), "Debe existir static/css/tienda.css");
        assertTrue(Files.exists(PERFIL_CSS_PATH), "Debe existir static/css/perfil.css");
        assertTrue(Files.exists(ADMIN_CSS_PATH), "Debe existir static/css/admin.css");
        Path carritoCssPath = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
        assertTrue(Files.exists(carritoCssPath), "Debe existir static/css/carrito.css");

        // ACT
        String tokensCss = Files.readString(TOKENS_CSS_PATH);
        String tiendaCss = Files.readString(TIENDA_CSS_PATH);
        String perfilCss = Files.readString(PERFIL_CSS_PATH);
        String adminCss = Files.readString(ADMIN_CSS_PATH);
        String carritoCss = Files.readString(carritoCssPath);

        // ASSERT
        assertTrue(tokensCss.contains("color-scheme: light dark"), "tokens.css debe declarar color-scheme: light dark");
        assertTrue(tokensCss.contains("light-dark("), "tokens.css debe usar light-dark()");
        assertFalse(tokensCss.contains("@view-transition"), "tokens.css no debe activar @view-transition global para evitar flashes entre páginas");
        assertTrue(tokensCss.contains("prefers-reduced-motion: no-preference"), "tokens.css debe respetar prefers-reduced-motion: no-preference");
        assertTrue(tokensCss.contains("scrollbar-color"), "tokens.css debe tematizar scrollbar-color");

        assertTrue(tiendaCss.contains("@starting-style"), "tienda.css debe animar popovers/modales con @starting-style");
        assertTrue(tiendaCss.contains("transition-behavior: allow-discrete"), "tienda.css debe usar transition-behavior: allow-discrete");
        assertTrue(tiendaCss.contains("anchor-name: --nav-tienda-anchor"), "tienda.css debe anclar explícitamente #navTiendaBtn");
        assertTrue(tiendaCss.contains("position-anchor: --nav-tienda-anchor"), "tienda.css debe asociar #navTiendaMenu a --nav-tienda-anchor");
        assertTrue(tiendaCss.contains("position-area"), "tienda.css debe posicionar el menú usuario con position-area");
        assertFalse(tiendaCss.contains("0.001ms !important"), "tienda.css no debe anular globalmente duraciones con 0.001ms !important");

        assertTrue(perfilCss.contains("aria-selected=\"true\""), "perfil.css debe estilizar tab activa por aria-selected");
        assertTrue(perfilCss.contains("@starting-style"), "perfil.css debe usar @starting-style en diálogo nativo");

        assertTrue(adminCss.contains("var(--color-bg)") && adminCss.contains("var(--color-surface)"),
                "admin.css debe conectarse a tokens.css claro/oscuro");
        assertTrue(adminCss.contains("transition-behavior: allow-discrete"), "admin.css debe declarar transition-behavior: allow-discrete");
        assertFalse(adminCss.contains("display 0.16s allow-discrete"), "admin.css no debe incluir allow-discrete dentro del shorthand transition");
        assertTrue(carritoCss.contains("transition-behavior: allow-discrete"), "carrito.css debe declarar transition-behavior: allow-discrete");
        assertFalse(carritoCss.contains("display 0.16s allow-discrete"), "carrito.css no debe incluir allow-discrete dentro del shorthand transition");
    }

    @Test
    @DisplayName("UI-JS-01: Helpers de tema, roles del menú (EMPLEADO sin /perfil) y KPIs/filtros de Mi Perfil en Node")
    void shouldValidateThemeMenuRolesAndProfileHelpers_whenNodeModulesEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(TEMA_JS_PATH), "Debe existir static/js/core/tema.js");
        assertTrue(Files.exists(NAVEGACION_JS_PATH), "Debe existir static/js/core/navegacion.js");
        assertTrue(Files.exists(PERFIL_JS_PATH), "Debe existir static/js/perfil.js");

        String script = """
                const assert = require('assert');
                const Tema = require(process.argv[2]);
                const Nav = require(process.argv[3]);
                const Perfil = require(process.argv[4]);

                assert.strictEqual(typeof Tema.computeNextToggleValue, 'function');
                assert.strictEqual(typeof Tema.resolveEffectiveScheme, 'function');
                assert.strictEqual(Tema.computeNextToggleValue(null, false), 'dark');
                assert.strictEqual(Tema.computeNextToggleValue('dark', false), null);
                assert.strictEqual(Tema.computeNextToggleValue('dark', true), 'light');
                assert.strictEqual(Tema.resolveEffectiveScheme('light', true), 'light');
                assert.strictEqual(Tema.resolveEffectiveScheme(null, true), 'dark');

                assert.strictEqual(typeof Nav.resolverRolMenu, 'function');
                const cli = Nav.resolverRolMenu('CLIENTE');
                assert.strictEqual(cli.mostrarAdmin, false);
                assert.strictEqual(cli.mostrarPerfil, true);

                const emp = Nav.resolverRolMenu('EMPLEADO');
                assert.strictEqual(emp.mostrarAdmin, true);
                assert.strictEqual(emp.mostrarPerfil, false);
                assert.strictEqual(emp.labelAdmin, 'Panel de taller');

                const adm = Nav.resolverRolMenu('ADMIN');
                assert.strictEqual(adm.mostrarAdmin, true);
                assert.strictEqual(adm.mostrarPerfil, false);

                assert.strictEqual(typeof Perfil.calcularResumenPerfil, 'function');
                assert.strictEqual(typeof Perfil.normalizarTabInicial, 'function');
                assert.strictEqual(typeof Perfil.filtrarPedidosPerfil, 'function');

                assert.strictEqual(Perfil.normalizarTabInicial('#descargas'), 'descargas');
                assert.strictEqual(Perfil.normalizarTabInicial('#seguridad'), 'seguridad');
                assert.strictEqual(Perfil.normalizarTabInicial('#cualquiera'), 'pedidos');

                const pedidos = [
                  { id: 1, estado: 'entregado', pagado: true, saldoRestante: 0 },
                  { id: 2, estado: 'produccion', pagado: false, saldoRestante: 5500 },
                  { id: 3, estado: 'pendiente', pagado: false, saldoRestante: 3000 }
                ];
                const resumen = Perfil.calcularResumenPerfil(pedidos, [{ pedidoId: 1 }, { pedidoId: 2 }]);
                assert.strictEqual(resumen.totalPedidos, 3);
                assert.strictEqual(resumen.pedidosActivos, 2);
                assert.strictEqual(resumen.saldoPendienteTotal, 8500);
                assert.strictEqual(resumen.totalDescargas, 2);

                assert.deepStrictEqual(Perfil.filtrarPedidosPerfil(pedidos, 'activos').map(p => p.id), [2, 3]);
                assert.deepStrictEqual(Perfil.filtrarPedidosPerfil(pedidos, 'entregados').map(p => p.id), [1]);
                assert.deepStrictEqual(Perfil.filtrarPedidosPerfil(pedidos, 'todos').map(p => p.id), [1, 2, 3]);

                assert.strictEqual(typeof Perfil.resolverEstadoDescarga, 'function');
                const descPendiente = Perfil.resolverEstadoDescarga({
                  estadoFinanciero: 'PENDIENTE',
                  totalPedido: 12500,
                  saldoPendiente: 12500,
                  descargaHabilitada: false,
                  descargaUrl: null
                });
                assert.strictEqual(descPendiente.estado, 'pendiente_pago');
                assert.strictEqual(descPendiente.badgeText, 'Pendiente de pago');
                assert.strictEqual(descPendiente.puedePagarSaldo, false);

                const descSeniado = Perfil.resolverEstadoDescarga({
                  estadoFinanciero: 'SENIADO',
                  totalPedido: 20000,
                  saldoPendiente: 10000,
                  descargaHabilitada: false,
                  descargaUrl: null
                });
                assert.strictEqual(descSeniado.estado, 'seniado');
                assert.strictEqual(descSeniado.puedePagarSaldo, true);

                const descDisponible = Perfil.resolverEstadoDescarga({
                  estadoFinanciero: 'PAGADO',
                  totalPedido: 12500,
                  saldoPendiente: 0,
                  descargaHabilitada: true,
                  descargaUrl: '/cliente/packs/descargar/5'
                });
                assert.strictEqual(descDisponible.estado, 'disponible');
                assert.strictEqual(descDisponible.habilitada, true);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(
                script,
                TEMA_JS_PATH.toString(),
                NAVEGACION_JS_PATH.toString(),
                PERFIL_JS_PATH.toString()
        );

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo validando helpers JS de tema/menú/perfil:\n" + run.output());
    }

    @Test
    @DisplayName("UI-ADM-01: Productos en /admin elimina tarjeta gigante + y categorías Papelería/Sublimación")
    void shouldRemoveGiantAddCardAndCategorySelectFromAdminProducts_whenAdminIsRendered() throws Exception {
        // ARRANGE
        Path stockJsPath = Path.of("src/main/resources/static/js/stock.js").toAbsolutePath();
        assertTrue(Files.exists(stockJsPath), "Debe existir static/js/stock.js");
        String stockJs = Files.readString(stockJsPath);

        // ACT
        ResultActions adminRes = mockMvc.perform(get("/admin"));
        String adminHtml = adminRes.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        // ASSERT
        assertTrue(adminHtml.contains("id=\"openAddInsumoBtn\""), "Debe mantenerse el botón #openAddInsumoBtn");
        assertFalse(adminHtml.contains("id=\"insCategoria\""), "No debe existir selector de categoría #insCategoria");
        assertFalse(stockJs.contains("stock-add-card"), "stock.js no debe renderizar tarjeta gigante .stock-add-card");
        assertFalse(stockJs.contains("insCategoria"), "stock.js no debe leer #insCategoria");
        assertFalse(stockJs.contains("'Papelería'"), "stock.js no debe agrupar por 'Papelería'");
        assertFalse(stockJs.contains("'Sublimación'"), "stock.js no debe agrupar por 'Sublimación'");
    }

    @Test
    @DisplayName("UI-NAV-01: Cabecera pública expone desplegable Tienda accesible con sus 3 subcategorías sin <details>")
    void shouldRenderAccessibleTiendaNavbarDropdownWithThreeCatalogs_whenPublicPagesAreRendered() throws Exception {
        // ARRANGE
        var homeReq = get("/");
        var perfilReq = get("/perfil");

        // ACT
        String homeHtml = mockMvc.perform(homeReq).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String perfilHtml = mockMvc.perform(perfilReq).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        String navJs = Files.readString(NAVEGACION_JS_PATH);
        assertFalse(navJs.contains("pointerenter"), "navegacion.js no debe abrir el menú Tienda por hover");
        assertFalse(navJs.contains("hoverPreviewing"), "navegacion.js debe controlar el menú Tienda únicamente por clic");

        // ASSERT
        for (String html : List.of(homeHtml, perfilHtml)) {
            assertTrue(html.contains("id=\"navTiendaBtn\""), "Debe existir trigger #navTiendaBtn");
            assertTrue(html.contains("aria-controls=\"navTiendaMenu\""), "Trigger Tienda debe declarar aria-controls=\"navTiendaMenu\"");
            assertTrue(html.contains("popovertarget=\"navTiendaMenu\""), "Trigger Tienda debe declarar popovertarget=\"navTiendaMenu\"");
            assertTrue(html.contains("<ul id=\"navTiendaMenu\" class=\"nav-dropdown-menu\" popover=\"auto\">"),
                    "#navTiendaMenu debe declarar popover=\"auto\" en el HTML inicial para evitar FOUC");
            assertTrue(html.contains("/catalogo-personalizado"), "Navbar debe enlazar a /catalogo-personalizado");
            assertTrue(html.contains("/catalogo-basicos"), "Desplegable Tienda debe enlazar a /catalogo-basicos");
            assertTrue(html.contains("/catalogo-tazas"), "Desplegable Tienda debe enlazar a /catalogo-tazas");
            assertTrue(html.contains("/catalogo-disenos-listos"), "Desplegable Tienda debe enlazar a /catalogo-disenos-listos");

            int navStart = html.indexOf("<nav");
            int navEnd = html.indexOf("</nav>", Math.max(navStart, 0));
            assertTrue(navStart >= 0 && navEnd > navStart, "Debe existir elemento semántico <nav>");
            String navMarkup = html.substring(navStart, navEnd);
            assertFalse(navMarkup.contains("<details"), "La navegación de sitio no debe usar <details>");
            assertFalse(navMarkup.contains("<summary"), "La navegación de sitio no debe usar <summary>");
            assertFalse(navMarkup.contains("role=\"menu\""), "La navegación de sitio no debe usar role=\"menu\"");
        }
    }

    @Test
    @DisplayName("UI-HOME-01: Homepage rediseñada usa Hero Studio, Bento Grid, Space Grotesk + Inter y Lucide")
    void shouldRenderRedesignedModernHomepageWithLucideAndFonts_whenHomeIsRequested() throws Exception {
        // ARRANGE
        String tokensCss = Files.readString(TOKENS_CSS_PATH);

        // ACT
        ResultActions homeRes = mockMvc.perform(get("/"));

        // ASSERT
        String homeHtml = homeRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("hero-studio"),
                        containsString("bento-colecciones"),
                        containsString("fetchpriority=\"high\""),
                        containsString("Space+Grotesk"),
                        containsString("Inter"),
                        containsString("lucide"),
                        containsString("data-lucide="),
                        containsString("contacto-minimal"),
                        containsString("contacto-social-btn"),
                        containsString("contacto-map"),
                        containsString("https://wa.me/5493624941616"),
                        containsString("https://instagram.com/sublimacionmz"),
                        not(containsString("id=\"newsletterForm\"")),
                        not(containsString("id=\"newsletterEmail\""))
                )))
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(homeHtml.contains("Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina"),
                "La home debe mostrar la dirección exacta del taller");
        assertTrue(homeHtml.contains("Pje.+V%C3%A9lez+Sarsfield+1352"),
                "El enlace de Google Maps debe codificar correctamente Vélez en UTF-8 sin doble encoding");
        assertTrue(tokensCss.contains("--font-display"), "tokens.css debe definir --font-display");
        assertTrue(tokensCss.contains("Space Grotesk"), "tokens.css debe referenciar Space Grotesk");
    }

    @Test
    @DisplayName("UI-HOME-02: Helper de Google Maps Embed genera URL place segura solo cuando hay API key configurada")
    void shouldBuildGoogleMapsEmbedPlaceUrlOnlyWhenApiKeyIsConfigured_whenHelperIsCalled() {
        // ARRANGE
        String address = "Av. 9 de Julio 1234, Resistencia, Chaco";

        // ACT
        String defaultNormalized = HomeController.normalizeAddress(null);
        String defaultEmbed = HomeController.buildGoogleMapsEmbedUrl("test-demo-key", null);
        String withoutKey = HomeController.buildGoogleMapsEmbedUrl("   ", address);
        String withKey = HomeController.buildGoogleMapsEmbedUrl("test-demo-key", address);
        String externalUrl = HomeController.buildGoogleMapsSearchUrl(address);

        // ASSERT
        assertEquals("Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina", defaultNormalized);
        assertTrue(defaultEmbed.contains("q=Pje.+V%C3%A9lez+Sarsfield+1352"));
        assertTrue(defaultEmbed.contains("solution_id=gmp_git_agentskills_v1"));
        assertNull(withoutKey, "Sin API key configurada no debe emitirse iframe con clave vacía");
        assertTrue(withKey.startsWith("https://www.google.com/maps/embed/v1/place?"), "Debe usar Maps Embed API modo place");
        assertTrue(withKey.contains("key=test-demo-key"));
        assertTrue(withKey.contains("q=Av.+9+de+Julio+1234"));
        assertTrue(withKey.contains("language=es"));
        assertTrue(withKey.contains("region=AR"));
        assertTrue(withKey.contains("solution_id=gmp_git_agentskills_v1"));
        assertTrue(externalUrl.startsWith("https://www.google.com/maps/search/?api=1&query="));
    }

    @Test
    @DisplayName("UI-ADM-02: Sidebar admin sin Reportes, grupo Costos y tarifas, cabecera Panel de Gestión y toggle tema en topbar")
    void shouldRenderUpdatedAdminSidebarWithoutReportesAndWithTopbarThemeToggle_whenAdminIsRequested() throws Exception {
        // ARRANGE
        Path dashboardJsPath = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
        String dashboardJs = Files.readString(dashboardJsPath);

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ASSERT
        assertTrue(adminHtml.contains("<h1>Panel de Gestión</h1>"), "El sidebar debe mostrar solamente 'Panel de Gestión'");
        assertFalse(adminHtml.contains("mz &amp; sublimacion"), "El sidebar no debe mostrar 'mz & sublimacion'");
        assertFalse(adminHtml.contains("<div class=\"mark\""), "El sidebar no debe incluir el ícono .mark");

        assertTrue(adminHtml.contains("data-nav-group=\"costos\">Costos y tarifas</div>"),
                "Debe existir grupo separado 'Costos y tarifas'");
        assertTrue(adminHtml.contains("data-view=\"tarifas\""), "Debe mantenerse Tarifas de estampa");
        assertTrue(adminHtml.contains("data-view=\"calculadora\""), "Debe mantenerse Calculadora de costos");
        assertTrue(adminHtml.contains("data-nav-group=\"caja\">Caja y finanzas</div>"),
                "Debe mantenerse grupo 'Caja y finanzas'");

        assertFalse(adminHtml.contains("data-view=\"reportes\""), "No debe mostrarse Reportes y estadísticas en el sidebar");
        assertFalse(adminHtml.contains("id=\"view-reportes\""), "No debe renderizarse la sección #view-reportes");
        assertFalse(adminHtml.contains("js/reportes.js"), "No debe cargarse js/reportes.js en /admin");
        assertFalse(dashboardJs.contains("'reportes'"), "dashboard.js no debe habilitar 'reportes' en PERMISOS_POR_ROL");

        int headerStart = adminHtml.indexOf("<header class=\"topbar\">");
        int headerEnd = adminHtml.indexOf("</header>", Math.max(headerStart, 0));
        assertTrue(headerStart >= 0 && headerEnd > headerStart, "Debe existir <header class=\"topbar\">");
        String topbarMarkup = adminHtml.substring(headerStart, headerEnd);
        assertTrue(topbarMarkup.contains("id=\"adminThemeToggle\""), "El botón de tema debe estar en el topbar");
        assertTrue(topbarMarkup.contains("class=\"theme-toggle-btn\""), "El botón de tema debe usar el estilo circular .theme-toggle-btn de la home");
        assertFalse(adminHtml.contains("sidebar-theme-btn"), "El botón de tema no debe permanecer en el pie del sidebar");
    }

    @Test
    @DisplayName("UI-ADM-03: Alta de productos en /admin usa catálogos explícitos sin Diseño Listo y etiqueta dinámica con filtros")
    void shouldRenderCatalogCheckboxesWithoutDisenoListoAndDynamicTagControls_whenAdminRequested() throws Exception {
        // ARRANGE
        Path stockJsPath = Path.of("src/main/resources/static/js/stock.js").toAbsolutePath();
        assertTrue(Files.exists(stockJsPath), "Debe existir static/js/stock.js");

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ASSERT — HTML
        assertTrue(adminHtml.contains("id=\"insPersonalizable\""), "Debe existir checkbox Personalizar");
        assertTrue(adminHtml.contains("id=\"insBasico\""), "Debe existir checkbox Básicos");
        assertTrue(adminHtml.contains("id=\"insTaza\""), "Debe existir checkbox Tazas");
        assertTrue(adminHtml.contains("id=\"insEtiqueta\""), "Debe existir input de etiqueta dinámica #insEtiqueta");
        assertTrue(adminHtml.contains("id=\"insEtiquetasSugeridas\""), "Debe existir datalist #insEtiquetasSugeridas");
        assertTrue(adminHtml.contains("id=\"stockCatalogFilters\""), "Debe existir filtro de catálogos en /admin");
        assertTrue(adminHtml.contains("id=\"stockEtiquetaFilter\""), "Debe existir filtro de etiquetas en /admin");
        assertTrue(adminHtml.contains("id=\"insumoFormError\""), "Debe existir contenedor inline de error #insumoFormError");

        assertFalse(adminHtml.contains("id=\"insDisenoListo\""), "No debe existir checkbox Diseño Listo en el alta");
        assertFalse(adminHtml.contains("id=\"insRemera\""), "No debe existir checkbox fijo Remera en el alta");

        // ACT & ASSERT — Node.js
        String script = """
                const assert = require('assert');
                const Stock = require(process.argv[2]);
                assert.strictEqual(typeof Stock.normalizarEtiqueta, 'function');
                assert.strictEqual(typeof Stock.obtenerCatalogosProducto, 'function');
                assert.strictEqual(typeof Stock.filtrarProductosAdmin, 'function');

                assert.strictEqual(Stock.normalizarEtiqueta('  campera  '), 'Campera');
                assert.strictEqual(Stock.normalizarEtiqueta('Tote Bag'), 'Tote Bag');

                const items = [
                  { id: 1, nombre: 'Campera Friza', etiqueta: 'Campera', personalizable: false, basico: true, taza: false },
                  { id: 2, nombre: 'Remera Blanca', etiqueta: 'Remera', personalizable: true, basico: true, taza: false },
                  { id: 3, nombre: 'Taza 11oz', etiqueta: 'Taza', personalizable: false, basico: false, taza: true }
                ];

                assert.deepStrictEqual(Stock.obtenerCatalogosProducto(items[0]), ['Básicos']);
                assert.deepStrictEqual(Stock.obtenerCatalogosProducto(items[1]), ['Personalizar', 'Básicos']);
                assert.deepStrictEqual(Stock.filtrarProductosAdmin(items, { catalogo: 'BASICOS' }).map(p => p.id), [1, 2]);
                assert.deepStrictEqual(Stock.filtrarProductosAdmin(items, { catalogo: 'PERSONALIZAR' }).map(p => p.id), [2]);
                assert.deepStrictEqual(Stock.filtrarProductosAdmin(items, { etiqueta: 'Campera' }).map(p => p.id), [1]);
                """;
        NodeRunResult run = ejecutarScriptNode(
                script,
                stockJsPath.toString(),
                stockJsPath.toString(),
                stockJsPath.toString()
        );
        assertEquals(0, run.exitCode(), "Fallo validando stock.js en Node:\n" + run.output());
    }

    @Test
    @DisplayName("UI-ADM-04: Formulario de alta incluye talles opcionales sin presets y modal público incluye #productTalleGroup")
    void shouldRenderOptionalTallesControlsInAdminAndStorefrontModal_whenViewsRequested() throws Exception {
        // ARRANGE
        Path stockJsPath = Path.of("src/main/resources/static/js/stock.js").toAbsolutePath();
        Path detalleJsPath = Path.of("src/main/resources/static/js/modulos/detalle-producto.js").toAbsolutePath();

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String catalogoHtml = mockMvc.perform(get("/catalogo-basicos"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ASSERT — HTML
        assertTrue(adminHtml.contains("id=\"tallesFormBox\""), "Admin debe renderizar #tallesFormBox");
        assertTrue(adminHtml.contains("id=\"nuevoTalleInput\""), "Admin debe renderizar #nuevoTalleInput");
        assertTrue(adminHtml.contains("id=\"btnAgregarTalle\""), "Admin debe renderizar #btnAgregarTalle");
        assertTrue(adminHtml.contains("id=\"tallesListContainer\""), "Admin debe renderizar #tallesListContainer");
        assertTrue(adminHtml.contains("id=\"tallesCountBadge\""), "Admin debe renderizar #tallesCountBadge");
        assertTrue(adminHtml.contains("class=\"sugerencia-chip talle-sugerencia-chip\""), "Admin debe renderizar chips sugeridos de talles");
        assertTrue(catalogoHtml.contains("id=\"productTalleGroup\""), "Modal de producto debe renderizar #productTalleGroup");

        // ACT & ASSERT — Node.js
        String script = """
                const assert = require('assert');
                const Stock = require(process.argv[2]);
                const Detalle = require(process.argv[3]);

                assert.strictEqual(typeof Stock.normalizarListaTalles, 'function');
                assert.strictEqual(typeof Detalle.resolverTallesProducto, 'function');

                assert.deepStrictEqual(Stock.normalizarListaTalles([]), []);
                assert.deepStrictEqual(Stock.normalizarListaTalles([' S ', 'M', 's', 'XL ']), ['S', 'M', 'XL']);
                assert.deepStrictEqual(Stock.normalizarListaTalles('Único, 2XL, único'), ['Único', '2XL']);
                assert.deepStrictEqual(Detalle.resolverTallesProducto({ talles: [] }), []);
                assert.deepStrictEqual(Detalle.resolverTallesProducto({ talles: ['M', 'L', 'm'] }), ['M', 'L']);
                """;
        NodeRunResult run = ejecutarScriptNode(
                script,
                stockJsPath.toString(),
                detalleJsPath.toString(),
                stockJsPath.toString()
        );
        assertEquals(0, run.exitCode(), "Fallo validando talles en stock.js / detalle-producto.js:\n" + run.output());
    }

    @Test
    @DisplayName("UI-PERFIL-02: /perfil aplica márgenes laterales y gap en formularios, y cabecera evita enlace duplicado Mis pedidos")
    void shouldApplyHorizontalBreathingRoomAndSingleProfileMenuLink_whenPerfilAndHeaderAreChecked() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PERFIL_CSS_PATH), "Debe existir static/css/perfil.css");
        assertTrue(Files.exists(NAVEGACION_JS_PATH), "Debe existir static/js/core/navegacion.js");

        // ACT
        String perfilCss = Files.readString(PERFIL_CSS_PATH);
        String navJs = Files.readString(NAVEGACION_JS_PATH);

        // ASSERT
        assertFalse(navJs.contains("menuItemPedidos"), "navegacion.js no debe referenciar el botón duplicado menuItemPedidos");
        assertTrue(perfilCss.contains("inline-size: min(100% - clamp(1.5rem, 3vw, 3.5rem), 1760px);"),
                "perfil.css debe definir ancho amplio fluido con aire lateral sutil en .perfil-main");
        assertTrue(perfilCss.contains("margin-inline: auto;"),
                "perfil.css debe centrar .perfil-main con margin-inline: auto");
        assertFalse(perfilCss.contains(".perfil-main {\n  flex: 1 0 auto;\n  padding-top: 32px;\n  padding-bottom: 68px;\n  width: 100%;"),
                ".perfil-main no debe pisar .wrap con width: 100%");
        assertTrue(perfilCss.contains(".perfil-form {\n  display: flex;\n  flex-direction: column;\n  gap: 16px;\n}")
                        || perfilCss.contains(".perfil-form {\r\n  display: flex;\r\n  flex-direction: column;\r\n  gap: 16px;\r\n}"),
                "perfil.css debe aplicar gap vertical en .perfil-form");
        assertFalse(perfilCss.contains("100vw"), "perfil.css no debe usar 100vw en dialog.perfil-dialog");
    }

    @Test
    @DisplayName("UI-ADM-05: /admin incluye módulo Packs PDFs exclusivo para Diseños listos con validación PDF/comprimidos")
    void shouldRenderPacksPdfModuleInAdminWithCompressedFileValidation_whenAdminRequested() throws Exception {
        // ARRANGE
        Path packsJsPath = Path.of("src/main/resources/static/js/packs-pdf.js").toAbsolutePath();
        Path dashboardJsPath = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
        assertTrue(Files.exists(packsJsPath), "Debe existir static/js/packs-pdf.js");
        String dashboardJs = Files.readString(dashboardJsPath);

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ASSERT — HTML & dashboard
        assertTrue(adminHtml.contains("data-view=\"packs\""), "Sidebar debe incluir pestaña Packs PDFs");
        assertTrue(adminHtml.contains("id=\"view-packs\""), "Debe existir sección #view-packs");
        assertTrue(adminHtml.contains("id=\"openAddPackPdfBtn\""), "Debe existir botón #openAddPackPdfBtn");
        assertTrue(adminHtml.contains("id=\"packsGrid\""), "Debe existir grilla #packsGrid");
        assertTrue(adminHtml.contains("id=\"addPackPdfOverlay\""), "Debe existir modal #addPackPdfOverlay");
        assertTrue(adminHtml.contains("id=\"addPackPdfForm\""), "Debe existir formulario #addPackPdfForm");
        assertTrue(adminHtml.contains("id=\"packNombre\""), "Debe existir campo #packNombre");
        assertTrue(adminHtml.contains("id=\"packDescripcion\""), "Debe existir campo #packDescripcion");
        assertTrue(adminHtml.contains("id=\"packPrecio\""), "Debe existir campo #packPrecio");
        assertTrue(adminHtml.contains("id=\"packFoto\""), "Debe existir campo #packFoto");
        assertTrue(adminHtml.contains("id=\"packArchivo\""), "Debe existir campo #packArchivo");
        assertTrue(adminHtml.contains("id=\"packPublicar\""), "Debe existir toggle #packPublicar");
        assertTrue(adminHtml.contains("id=\"packPdfDrawer\""), "Debe existir drawer #packPdfDrawer");
        assertTrue(adminHtml.contains("js/packs-pdf.js"), "/admin debe cargar js/packs-pdf.js");
        assertTrue(dashboardJs.contains("'packs'"), "dashboard.js debe habilitar vista 'packs' para ADMIN");

        // ACT & ASSERT — Node.js
        String script = """
                const assert = require('assert');
                const Packs = require(process.argv[2]);

                assert.strictEqual(Packs.esArchivoPackValido('moldes.pdf').valido, true);
                assert.strictEqual(Packs.esArchivoPackValido('moldes.pdf').etiquetaFormato, 'PDF');
                assert.strictEqual(Packs.esArchivoPackValido('pack.zip').valido, true);
                assert.strictEqual(Packs.esArchivoPackValido('pack.rar').valido, true);
                assert.strictEqual(Packs.esArchivoPackValido('pack.7z').valido, true);
                assert.strictEqual(Packs.esArchivoPackValido('pack.tar.gz').valido, true);
                assert.strictEqual(Packs.esArchivoPackValido('pack.tar.gz').etiquetaFormato, 'GZ');
                assert.strictEqual(Packs.esArchivoPackValido('foto.png').valido, false);
                assert.strictEqual(Packs.esArchivoPackValido('virus.exe').valido, false);

                assert.strictEqual(Packs.formatearTamanoArchivo(2048), '2.0 KB');
                assert.strictEqual(
                  Packs.validarFormularioPack({
                    nombre: 'Pack Escolar',
                    descripcion: '50 plantillas',
                    precioFijo: 8500,
                    esEdicion: false,
                    tieneFotoNueva: true,
                    nombreArchivoNuevo: 'escolar.rar'
                  }).valido,
                  true
                );
                assert.strictEqual(
                  Packs.validarFormularioPack({
                    nombre: 'Pack Escolar',
                    descripcion: '50 plantillas',
                    precioFijo: 8500,
                    esEdicion: false,
                    tieneFotoNueva: true,
                    nombreArchivoNuevo: 'foto.jpg'
                  }).campoId,
                  'packArchivo'
                );

                const items = [
                  { id: 1, nombre: 'Pack A', descripcion: 'Tazas', archivoDigitalNombre: 'a.pdf', publicado: true, activo: true },
                  { id: 2, nombre: 'Pack B', descripcion: 'Remeras', archivoDigitalNombre: 'b.rar', publicado: false, activo: true }
                ];
                assert.deepStrictEqual(Packs.filtrarPacksPdfAdmin(items, { estado: 'PUBLICADOS' }).map(p => p.id), [1]);
                assert.deepStrictEqual(Packs.filtrarPacksPdfAdmin(items, { estado: 'BORRADORES' }).map(p => p.id), [2]);
                assert.deepStrictEqual(Packs.filtrarPacksPdfAdmin(items, { query: 'b.rar' }).map(p => p.id), [2]);
                """;
        NodeRunResult run = ejecutarScriptNode(
                script,
                packsJsPath.toString(),
                packsJsPath.toString(),
                packsJsPath.toString()
        );
        assertEquals(0, run.exitCode(), "Fallo validando packs-pdf.js en Node:\n" + run.output());
    }

    @Test
    @DisplayName("UI-HOME-03: Home renderiza mapa gratuito de producción con OpenStreetMap + Leaflet y aislamiento de stacking")
    void shouldRenderOpenStreetMapLeafletWidgetAndValidateModule_whenHomeIsRendered() throws Exception {
        // ARRANGE
        Path mapaJsPath = Path.of("src/main/resources/static/js/modulos/mapa-taller.js").toAbsolutePath();
        assertTrue(Files.exists(mapaJsPath), "Debe existir static/js/modulos/mapa-taller.js");
        String mapaJs = Files.readString(mapaJsPath);
        String tiendaCss = Files.readString(TIENDA_CSS_PATH);

        // ACT
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String osmUrl = HomeController.buildOpenStreetMapUrl(-27.4472927, -58.9669976, 17);

        // ASSERT — HTML, CSS y cumplimiento OSM/Leaflet
        assertTrue(homeHtml.contains("leaflet@1.9.4/dist/leaflet.css"), "Home debe incluir Leaflet CSS");
        assertTrue(homeHtml.contains("leaflet@1.9.4/dist/leaflet.js"), "Home debe incluir Leaflet JS");
        assertTrue(homeHtml.contains("id=\"contactoMapContainer\""), "Home debe incluir #contactoMapContainer");
        assertTrue(homeHtml.contains("data-map-lat=\"-27.4472927\""), "Home debe exponer latitud exacta del taller");
        assertTrue(homeHtml.contains("data-map-lng=\"-58.9669976\""), "Home debe exponer longitud exacta del taller");
        assertTrue(homeHtml.contains("id=\"contactoMapCanvas\""), "Home debe incluir #contactoMapCanvas");
        assertTrue(homeHtml.contains("id=\"contactoMapFallback\""), "Home debe incluir #contactoMapFallback");
        assertTrue(homeHtml.contains("js/modulos/mapa-taller.js"), "Home debe cargar mapa-taller.js");

        assertTrue(mapaJs.contains("tile.openstreetmap.org"), "mapa-taller.js debe cargar tiles de OpenStreetMap");
        assertTrue(mapaJs.contains("openstreetmap.org/copyright"), "mapa-taller.js debe mostrar atribución ODbL obligatoria");
        assertFalse(mapaJs.contains("maps.googleapis.com"), "mapa-taller.js no debe depender de Google Maps API");
        assertTrue(tiendaCss.contains("isolation: isolate;"), ".contacto-map debe aislar stacking context de Leaflet");
        assertEquals("https://www.openstreetmap.org/?mlat=-27.4472927&mlon=-58.9669976#map=17/-27.4472927/-58.9669976", osmUrl);

        // ACT & ASSERT — Node.js
        String script = """
                const assert = require('assert');
                const Mapa = require(process.argv[2]);

                const invalid = Mapa.construirConfigMapaOsm({ mapLat: 'abc', mapLng: '-58.96' });
                assert.strictEqual(invalid.valido, false);

                const valid = Mapa.construirConfigMapaOsm({
                  mapLat: '-27.4472927',
                  mapLng: '-58.9669976',
                  mapZoom: '17',
                  mapAddress: 'Pje. Vélez Sarsfield 1352, Resistencia, Chaco, Argentina',
                  mapDirectionsUrl: 'https://www.google.com/maps/search/?api=1&query=Pje.'
                });
                assert.strictEqual(valid.valido, true);
                assert.strictEqual(valid.zoom, 17);
                assert.strictEqual(
                  valid.osmUrl,
                  'https://www.openstreetmap.org/?mlat=-27.4472927&mlon=-58.9669976#map=17/-27.4472927/-58.9669976'
                );
                assert.strictEqual(
                  Mapa.construirUrlOpenStreetMap(-27.4472927, -58.9669976, 99),
                  'https://www.openstreetmap.org/?mlat=-27.4472927&mlon=-58.9669976#map=19/-27.4472927/-58.9669976'
                );
                """;
        NodeRunResult run = ejecutarScriptNode(
                script,
                mapaJsPath.toString(),
                mapaJsPath.toString(),
                mapaJsPath.toString()
        );
        assertEquals(0, run.exitCode(), "Fallo validando mapa-taller.js (OSM) en Node:\n" + run.output());
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String arg1, String arg2, String arg3)
            throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-ui-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            ProcessBuilder pb = new ProcessBuilder(List.of("node", tempScript.toString(), arg1, arg2, arg3));
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            return new NodeRunResult(exitCode, output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    private record NodeRunResult(int exitCode, String output) {
    }
}
