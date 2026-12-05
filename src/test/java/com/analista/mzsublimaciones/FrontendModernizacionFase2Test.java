package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD (AAA) para la Fase 2 del Plan de Modernización UI & Frontend:
 * - Filtros y tablas/tarjetas operables por teclado en /admin
 * - Unificación de modales y lightbox en <dialog closedby="any"> sin role/aria-modal redundantes
 * - Bloqueo de scroll en ::backdrop (overflow: hidden + overscroll-behavior: contain)
 * - Drawers accesibles con role="dialog", aria-modal, inert y cierre con Escape
 * - Menú móvil con cierre por Escape y clic fuera
 * - Eliminación total de alert() y window.confirm() bloqueantes (diálogos nativos de confirmación)
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendModernizacionFase2Test {

    private static final Path TIENDA_CSS_PATH = Path.of("src/main/resources/static/css/tienda.css").toAbsolutePath();
    private static final Path CARRITO_CSS_PATH = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();
    private static final Path PEDIDOS_JS_PATH = Path.of("src/main/resources/static/js/pedidos.js").toAbsolutePath();
    private static final Path CLIENTES_JS_PATH = Path.of("src/main/resources/static/js/clientes.js").toAbsolutePath();
    private static final Path STOCK_JS_PATH = Path.of("src/main/resources/static/js/stock.js").toAbsolutePath();
    private static final Path PACKS_JS_PATH = Path.of("src/main/resources/static/js/packs-pdf.js").toAbsolutePath();
    private static final Path TARIFAS_JS_PATH = Path.of("src/main/resources/static/js/tarifas.js").toAbsolutePath();
    private static final Path NAVEGACION_JS_PATH = Path.of("src/main/resources/static/js/core/navegacion.js").toAbsolutePath();
    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("F2-A11Y-01: Filtros de Pedidos y Tarifas en /admin usan <button type=\"button\"> con aria-pressed y tablas/cards usan botones nativos")
    void shouldUseSemanticButtonsWithAriaPressedForAdminFiltersAndInteractiveRows_whenAdminIsRendered() throws Exception {
        // ARRANGE
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH, StandardCharsets.UTF_8);
        String clientesJs = Files.readString(CLIENTES_JS_PATH, StandardCharsets.UTF_8);
        String stockJs = Files.readString(STOCK_JS_PATH, StandardCharsets.UTF_8);
        String packsJs = Files.readString(PACKS_JS_PATH, StandardCharsets.UTF_8);
        String tarifasJs = Files.readString(TARIFAS_JS_PATH, StandardCharsets.UTF_8);

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Pedidos filter pills son <button> con aria-pressed
        assertFalse(adminHtml.contains("<div class=\"pill"), "pedidos.html no debe usar <div class=\"pill\"> para filtros");
        assertTrue(adminHtml.contains("<button type=\"button\" class=\"pill active\" data-estado=\"todos\" aria-pressed=\"true\""),
                "El filtro 'Todos' de pedidos debe ser <button> con aria-pressed=\"true\"");
        assertTrue(adminHtml.contains("<button type=\"button\" class=\"pill\" data-estado=\"produccion\" aria-pressed=\"false\""),
                "Los filtros de pedidos deben ser <button> con aria-pressed=\"false\"");
        assertTrue(pedidosJs.contains("aria-pressed"), "pedidos.js debe sincronizar aria-pressed al cambiar filtro");

        // ASSERT — Tarifas filter pills declaran y sincronizan aria-pressed
        assertTrue(adminHtml.contains("data-tecnica=\"TODAS\" aria-pressed=\"true\""),
                "tarifas.html debe declarar aria-pressed=\"true\" en el filtro activo");
        assertTrue(adminHtml.contains("data-tecnica=\"DTF\" aria-pressed=\"false\""),
                "tarifas.html debe declarar aria-pressed=\"false\" en filtros inactivos");
        assertTrue(tarifasJs.contains("aria-pressed"), "tarifas.js debe sincronizar aria-pressed");

        // ASSERT — Filas de tabla y tarjetas de stock/packs tienen botones nativos focuseables por teclado
        assertTrue(pedidosJs.contains("table-row-trigger"), "pedidos.js debe renderizar botón nativo .table-row-trigger en filas de pedidos");
        assertTrue(clientesJs.contains("table-row-trigger"), "clientes.js debe renderizar botón nativo .table-row-trigger en filas de clientes");
        assertTrue(clientesJs.contains("createElement('button')"), "clientes.js debe renderizar historial de pedidos como <button>");
        assertTrue(stockJs.contains("document.createElement('button')"), "stock.js debe renderizar tarjetas de stock como <button>");
        assertTrue(packsJs.contains("document.createElement('button')"), "packs-pdf.js debe renderizar tarjetas de packs como <button>");
    }

    @Test
    @DisplayName("F2-DLG-01: Modales de Tienda (Auth y Detalle Producto) usan <dialog closedby=\"any\"> y toggle contraseña en fila del label")
    void shouldUseNativeDialogForStorefrontModalsAndLabelRowPasswordToggle_whenStorePagesAreRendered() throws Exception {
        // ARRANGE
        var catalogoReq = get("/catalogo-personalizado");

        // ACT
        var res = mockMvc.perform(catalogoReq);

        // ASSERT
        res.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<dialog class=\"store-dialog\" id=\"registerOverlay\" closedby=\"any\" aria-labelledby=\"registerTitle\">"),
                        containsString("<dialog class=\"store-dialog store-dialog--product\" id=\"productOverlay\" closedby=\"any\" aria-labelledby=\"productTitle\">"),
                        containsString("class=\"password-label-row\""),
                        not(containsString("class=\"modal-overlay\" id=\"registerOverlay\"")),
                        not(containsString("class=\"modal-overlay\" id=\"productOverlay\""))
                )));
    }

    @Test
    @DisplayName("F2-DLG-02: Todos los modales, confirmación y lightbox de /admin usan <dialog>, sin src=\"\" vacío y drawers con role=\"dialog\"")
    void shouldUseNativeDialogsAndAccessibleDrawersInAdmin_whenAdminIsRendered() throws Exception {
        // ARRANGE
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH, StandardCharsets.UTF_8);

        // ACT
        String adminHtml = mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT — Modales nativos y confirmación reutilizable
        assertTrue(adminHtml.contains("<dialog class=\"admin-native-dialog\" id=\"addInsumoOverlay\" closedby=\"any\""),
                "#addInsumoOverlay debe ser <dialog closedby=\"any\">");
        assertTrue(adminHtml.contains("<dialog class=\"admin-native-dialog\" id=\"addClienteOverlay\" closedby=\"any\""),
                "#addClienteOverlay debe ser <dialog closedby=\"any\">");
        assertTrue(adminHtml.contains("<dialog class=\"admin-native-dialog\" id=\"addPedidoOverlay\" closedby=\"any\""),
                "#addPedidoOverlay debe ser <dialog closedby=\"any\">");
        assertTrue(adminHtml.contains("<dialog class=\"admin-native-dialog\" id=\"addPackPdfOverlay\" closedby=\"any\""),
                "#addPackPdfOverlay debe ser <dialog closedby=\"any\">");
        assertTrue(adminHtml.contains("<dialog id=\"adminConfirmDialog\""),
                "Admin debe incluir diálogo nativo #adminConfirmDialog");
        assertTrue(adminHtml.contains("id=\"adminConfirmCancelBtn\" autofocus"),
                "La acción segura Cancelar en #adminConfirmDialog debe llevar autofocus");
        assertTrue(adminHtml.contains("<dialog class=\"admin-lightbox-dialog\" id=\"lightboxOverlay\" closedby=\"any\""),
                "#lightboxOverlay debe ser <dialog closedby=\"any\">");
        assertFalse(adminHtml.contains("id=\"lightboxImg\" src=\"\""),
                "#lightboxImg no debe declarar src=\"\" vacío en HTML inicial");

        // ASSERT — Drawers con semántica dialog + inert + Escape en dashboard.js
        assertTrue(adminHtml.contains("id=\"clientDrawer\" role=\"dialog\" aria-modal=\"true\""),
                "#clientDrawer debe declarar role=\"dialog\" aria-modal=\"true\"");
        assertTrue(adminHtml.contains("id=\"pedidoDrawer\" role=\"dialog\" aria-modal=\"true\""),
                "#pedidoDrawer debe declarar role=\"dialog\" aria-modal=\"true\"");
        assertTrue(adminHtml.contains("id=\"insumoDrawer\" role=\"dialog\" aria-modal=\"true\""),
                "#insumoDrawer debe declarar role=\"dialog\" aria-modal=\"true\"");
        assertTrue(adminHtml.contains("id=\"packPdfDrawer\" role=\"dialog\" aria-modal=\"true\""),
                "#packPdfDrawer debe declarar role=\"dialog\" aria-modal=\"true\"");
        assertTrue(dashboardJs.contains("confirmarAccionAdmin"), "dashboard.js debe exponer confirmarAccionAdmin");
        assertTrue(dashboardJs.contains("mostrarAvisoAdmin"), "dashboard.js debe exponer mostrarAvisoAdmin");
        assertTrue(dashboardJs.contains("openAdminDrawer"), "dashboard.js debe gestionar drawers con inert y Escape");
    }

    @Test
    @DisplayName("F2-DLG-03: Editor usa <dialog> nativo al confirmar salida con cambios sin guardar y CSS bloquea scroll en ::backdrop")
    void shouldUseNativeExitDialogInEditorAndContainBackdropScrollInCss_whenEditorAndCssAreChecked() throws Exception {
        // ARRANGE
        String tiendaCss = Files.readString(TIENDA_CSS_PATH, StandardCharsets.UTF_8);
        String carritoCss = Files.readString(CARRITO_CSS_PATH, StandardCharsets.UTF_8);
        String adminCss = Files.readString(ADMIN_CSS_PATH, StandardCharsets.UTF_8);
        String navJs = Files.readString(NAVEGACION_JS_PATH, StandardCharsets.UTF_8);

        // ACT
        String editorHtml = mockMvc.perform(get("/editor"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // ASSERT
        assertTrue(editorHtml.contains("<dialog id=\"editorExitDialog\""),
                "editor-diseno.html debe incluir <dialog id=\"editorExitDialog\"> para confirmar salida sin guardar");
        assertTrue(tiendaCss.contains("dialog.store-dialog::backdrop") && tiendaCss.contains("overflow: hidden;"),
                "tienda.css debe bloquear scroll chaining en dialog.store-dialog::backdrop");
        assertTrue(carritoCss.contains("dialog.checkout-dialog::backdrop")
                && carritoCss.indexOf("overscroll-behavior: contain;", carritoCss.indexOf("dialog.checkout-dialog::backdrop")) > 0,
                "carrito.css debe aplicar overflow: hidden y overscroll-behavior: contain en dialog.checkout-dialog::backdrop");
        assertTrue(adminCss.contains("dialog.admin-native-dialog::backdrop")
                && adminCss.indexOf("overscroll-behavior: contain;", adminCss.indexOf("dialog.admin-native-dialog::backdrop")) > 0,
                "admin.css debe aplicar overflow: hidden y overscroll-behavior: contain en dialog.admin-native-dialog::backdrop");
        assertTrue(navJs.contains("closeMobileNav"),
                "navegacion.js debe cerrar el menú móvil con Escape y clic fuera");
    }

    @Test
    @DisplayName("F2-NO-BLOCKING-01: Ningún módulo JS de producción invoca alert() ni window.confirm() bloqueantes")
    void shouldNotCallBlockingBrowserAlertOrConfirm_whenAllStaticJsFilesAreScanned() throws IOException {
        // ARRANGE
        Pattern blockingCall = Pattern.compile("(?<![\\w.$])(?:window\\.)?(?:alert|confirm)\\s*\\(");
        List<Path> jsFiles;
        try (Stream<Path> stream = Files.walk(Path.of("src/main/resources/static/js"))) {
            jsFiles = stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".js"))
                    .toList();
        }

        // ACT & ASSERT
        for (Path jsFile : jsFiles) {
            String content = Files.readString(jsFile, StandardCharsets.UTF_8);
            assertFalse(blockingCall.matcher(content).find(),
                    "El archivo " + jsFile.getFileName() + " no debe invocar alert() ni confirm() bloqueantes");
        }
    }
}
