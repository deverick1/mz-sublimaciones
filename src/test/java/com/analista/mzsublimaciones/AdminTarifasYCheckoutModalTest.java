package com.analista.mzsublimaciones;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite TDD AAA para Gestión ADMIN de Tarifas (dimensiones) y Modal de Checkout Simplificado.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminTarifasYCheckoutModalTest {

    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
    private static final Path TARIFAS_JS_PATH = Path.of("src/main/resources/static/js/tarifas.js").toAbsolutePath();
    private static final Path CARRITO_ESTADO_JS_PATH = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath();
    private static final Path CARRITO_CSS_PATH = Path.of("src/main/resources/static/css/carrito.css").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Panel /admin renderiza sección TarifaEstampado y diálogo nativo de edición")
    void shouldRenderTarifasSectionAndNativeDialogInAdminPanel_whenAdminPageRequested() throws Exception {
        // ARRANGE
        var request = get("/admin");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-view=\"tarifas\""),
                        containsString("id=\"view-tarifas\""),
                        containsString("id=\"tarifasTableBody\""),
                        containsString("id=\"openAddTarifaBtn\""),
                        containsString("id=\"tarifaDialog\""),
                        containsString("id=\"tarifaForm\""),
                        containsString("id=\"tarifaPrecio1\""),
                        containsString("id=\"tarifaPrecio2\""),
                        containsString("id=\"tarifaPrecio3\""),
                        containsString("js/tarifas.js")
                )));
    }

    @Test
    @Transactional
    @DisplayName("ADMIN actualiza precios de una dimensión vía PUT /api/admin/tarifas/{id} y se refleja en /api/publico/tarifas; EMPLEADO recibe 403")
    void shouldAllowAdminToUpdatePrintSizePricesAndReflectInPublicTarifas_whenPutAdminTarifasCalled() throws Exception {
        // ARRANGE
        MvcResult listRes = mockMvc.perform(get("/api/admin/tarifas").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tarifas = objectMapper.readTree(listRes.getResponse().getContentAsString());
        JsonNode subTarifa = null;
        for (JsonNode t : tarifas) {
            if ("SUBLIMACION".equals(t.get("tecnica").asText())) {
                subTarifa = t;
                break;
            }
        }
        assertTrue(subTarifa != null, "Debe existir al menos una tarifa SUBLIMACION en el seed");

        long tarifaId = subTarifa.get("id").asLong();
        String nombre = subTarifa.get("nombreEstampa").asText();
        String medida = subTarifa.get("medidaCm").asText();
        String costo = subTarifa.get("costoInsumoTotal").asText();

        String updateBody = """
                {
                  "tecnica": "SUBLIMACION",
                  "nombreEstampa": "%s",
                  "medidaCm": "%s",
                  "entranPorMetro": null,
                  "costoInsumoTotal": %s,
                  "precioTramo1": 15900.00,
                  "precioTramo2": 13900.00,
                  "precioTramo3": 11900.00,
                  "activo": true
                }
                """.formatted(nombre.replace("\"", "\\\""), medida.replace("\"", "\\\""), costo);

        // ACT
        ResultActions empleadoRes = mockMvc.perform(put("/api/admin/tarifas/" + tarifaId)
                .with(user("empleado@mz.test").roles("EMPLEADO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateBody));

        ResultActions adminRes = mockMvc.perform(put("/api/admin/tarifas/" + tarifaId)
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateBody));

        // ASSERT
        empleadoRes.andExpect(status().isForbidden());
        adminRes.andExpect(status().isOk())
                .andExpect(content().string(containsString("15900")));

        mockMvc.perform(get("/api/publico/tarifas").param("tecnica", "SUBLIMACION"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("15900"),
                        containsString("13900"),
                        containsString("11900")
                )));
    }

    @Test
    @DisplayName("TarifasAdmin JS valida precios y reglas de tramos para Sublimación y DTF")
    void shouldValidateTarifaPayloadForSublimacionAndDtf_whenAdminJsHelperEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(TARIFAS_JS_PATH), "Debe existir static/js/tarifas.js");
        String script = """
                const assert = require('assert');
                const TarifasAdmin = require(process.argv[2]);
                assert.strictEqual(typeof TarifasAdmin.validarTarifaPayload, 'function');

                const okSub = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'SUBLIMACION',
                    nombreEstampa: 'Logo bolsillo',
                    medidaCm: '8 x 8',
                    costoInsumoTotal: 3500,
                    precioTramo1: 11000,
                    precioTramo2: 9500,
                    precioTramo3: 8000
                });
                assert.strictEqual(okSub.valido, true);

                const badSubOrder = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'SUBLIMACION',
                    nombreEstampa: 'Logo bolsillo',
                    medidaCm: '8 x 8',
                    costoInsumoTotal: 3500,
                    precioTramo1: 8000,
                    precioTramo2: 9500,
                    precioTramo3: 7000
                });
                assert.strictEqual(badSubOrder.valido, false);

                const okDtf = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    nombreEstampa: 'A3',
                    medidaCm: '28 x 35',
                    entranPorMetro: 5,
                    costoInsumoTotal: 6000,
                    precioTramo1: 18500
                });
                assert.strictEqual(okDtf.valido, true);

                const badDtfMetro = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    nombreEstampa: 'A3',
                    medidaCm: '28 x 35',
                    entranPorMetro: 0,
                    costoInsumoTotal: 6000,
                    precioTramo1: 18500
                });
                assert.strictEqual(badDtfMetro.valido, false);

                const badCosto = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    nombreEstampa: 'A3',
                    medidaCm: '28 x 35',
                    entranPorMetro: 4,
                    costoInsumoTotal: 0,
                    precioTramo1: 18500
                });
                assert.strictEqual(badCosto.valido, false);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, TARIFAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al validar tarifas.js: " + run.output());
    }

    @Test
    @DisplayName("/carrito renderiza <dialog id=\"orderOverlay\"> nativo y simplificado sin email ni notas")
    void shouldRenderSimplifiedNativeCheckoutDialogInCarrito_whenCarritoPageRequested() throws Exception {
        // ARRANGE
        var request = get("/carrito");

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<dialog"),
                        containsString("id=\"orderOverlay\""),
                        containsString("class=\"checkout-dialog\""),
                        containsString("id=\"orderNombre\""),
                        containsString("id=\"orderTelefono\""),
                        containsString("id=\"orderEntrega\""),
                        containsString("id=\"orderDireccion\""),
                        containsString("name=\"orderMetodoPago\""),
                        containsString("name=\"orderTipoCobro\""),
                        containsString("id=\"btnCopiarAlias\""),
                        containsString("id=\"mpLoginNotice\""),
                        not(containsString("id=\"orderEmail\"")),
                        not(containsString("id=\"orderNotas\""))
                )));
    }

    @Test
    @DisplayName("Contratos de modal nativo <dialog>, scroll-containment, permisos ADMIN y tabla responsive")
    void shouldWireNativeDialogAndResponsiveTableContracts_whenStaticFilesChecked() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(DASHBOARD_JS_PATH));
        assertTrue(Files.exists(TARIFAS_JS_PATH));
        assertTrue(Files.exists(CARRITO_ESTADO_JS_PATH));
        assertTrue(Files.exists(CARRITO_CSS_PATH));
        assertTrue(Files.exists(ADMIN_CSS_PATH));

        // ACT
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH);
        String tarifasJs = Files.readString(TARIFAS_JS_PATH);
        String carritoEstadoJs = Files.readString(CARRITO_ESTADO_JS_PATH);
        String carritoCss = Files.readString(CARRITO_CSS_PATH);
        String adminCss = Files.readString(ADMIN_CSS_PATH);

        // ASSERT
        assertTrue(dashboardJs.contains("'tarifas'"), "dashboard.js debe incluir vista 'tarifas' para ADMIN");
        assertTrue(dashboardJs.contains("/api/admin/tarifas"), "dashboard.js debe consultar /api/admin/tarifas");
        assertTrue(tarifasJs.contains("/api/admin/tarifas"), "tarifas.js debe consumir /api/admin/tarifas");
        assertTrue(tarifasJs.contains("showModal"), "tarifas.js debe abrir modal nativo con showModal()");

        assertTrue(carritoEstadoJs.contains("showModal"), "carrito-estado.js debe abrir checkout con showModal()");
        assertTrue(carritoEstadoJs.contains("HTMLDialogElement"), "carrito-estado.js debe incluir guard de closedBy");

        assertTrue(carritoCss.contains("checkout-dialog:modal"), "carrito.css debe estilizar checkout-dialog:modal");
        assertTrue(carritoCss.contains("overscroll-behavior: contain"), "carrito.css debe contener el scroll bajo el modal");
        assertTrue(carritoCss.contains(".payment-method-selector"), "carrito.css debe estilizar métodos de pago");
        assertTrue(carritoCss.contains(".bank-details-card"), "carrito.css debe estilizar datos bancarios");

        assertTrue(adminCss.contains("admin-native-dialog:modal"), "admin.css debe estilizar admin-native-dialog:modal");
        assertTrue(adminCss.contains("@container (width < 680px)"), "admin.css debe adaptar tabla de tarifas en contenedor estrecho");
        assertFalse(dashboardJs.contains("EMPLEADO: ['pedidos', 'clientes', 'pagos', 'tarifas']"),
                "EMPLEADO no debe tener acceso a edición de tarifas");
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String moduleArg) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-tarifas-node-", ".cjs");
        try {
            Files.writeString(tempScript, scriptContent);
            ProcessBuilder pb = new ProcessBuilder(List.of("node", tempScript.toString(), moduleArg));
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
