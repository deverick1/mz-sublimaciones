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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
        String adminHtml = result.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-view=\"tarifas\""),
                        containsString("id=\"view-tarifas\""),
                        containsString("id=\"tarifasTableBody\""),
                        containsString("id=\"bajadaPlanchaForm\""),
                        containsString("id=\"tarifaBajadaPlancha\""),
                        containsString("id=\"saveBajadaPlanchaBtn\""),
                        containsString("Sublimación y DTF"),
                        containsString("id=\"openAddTarifaBtn\""),
                        containsString("id=\"tarifaDialog\""),
                        containsString("id=\"tarifaForm\""),
                        containsString("id=\"tarifaTecnica\""),
                        containsString("id=\"tarifaCategoriaProducto\""),
                        containsString("id=\"tarifaMedida\""),
                        containsString("id=\"tarifaNombre\""),
                        containsString("id=\"tarifaPrecio1\""),
                        not(containsString("id=\"tarifaCosto\"")),
                        not(containsString("id=\"tarifaPrecio2\"")),
                        not(containsString("id=\"tarifaPrecio3\"")),
                        not(containsString("id=\"tarifaEntranPorMetro\"")),
                        not(containsString("id=\"tarifaSublimacionFields\"")),
                        not(containsString("id=\"tarifaDtfFields\"")),
                        containsString("js/tarifas.js")
                )))
                .andReturn()
                .getResponse()
                .getContentAsString();

        int viewStart = adminHtml.indexOf("id=\"view-tarifas\"");
        int viewEnd = adminHtml.indexOf("</section>", Math.max(viewStart, 0));
        assertTrue(viewStart >= 0 && viewEnd > viewStart, "Debe existir la sección #view-tarifas");
        String tarifasSection = adminHtml.substring(viewStart, viewEnd);
        assertTrue(tarifasSection.contains("id=\"bajadaPlanchaForm\""),
                "El campo de bajada de plancha debe estar dentro de #view-tarifas");
        assertTrue(tarifasSection.contains("id=\"openAddTarifaBtn\""),
                "El campo de bajada de plancha debe convivir junto al botón Nueva dimensión");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Nombre</th>"),
                "La tabla de tarifas debe mostrar la columna Nombre");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Técnica</th>"),
                "La tabla de tarifas debe mostrar la columna Técnica");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Categoría</th>"),
                "La tabla de tarifas debe mostrar la columna Categoría");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Medida</th>"),
                "La tabla de tarifas debe mostrar la columna Medida");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Precio ($)</th>"),
                "La tabla de tarifas debe mostrar la columna Precio ($)");
        assertTrue(tarifasSection.contains("<th scope=\"col\">Acciones</th>"),
                "La tabla de tarifas debe mostrar la columna Acciones");
        assertFalse(tarifasSection.contains("1-4 u."),
                "La tabla de tarifas no debe mostrar la columna obsoleta 1-4 u.");
        assertFalse(tarifasSection.contains("5-9 u."),
                "La tabla de tarifas no debe mostrar la columna obsoleta 5-9 u.");
        assertFalse(tarifasSection.contains("10+ u."),
                "La tabla de tarifas no debe mostrar la columna obsoleta 10+ u.");
        assertFalse(tarifasSection.contains("Costo ($)"),
                "La tabla de tarifas no debe mostrar la columna obsoleta Costo ($)");

        int modalFormStart = adminHtml.indexOf("id=\"tarifaForm\"");
        int modalFormEnd = adminHtml.indexOf("</form>", Math.max(modalFormStart, 0));
        assertTrue(modalFormStart >= 0 && modalFormEnd > modalFormStart, "Debe existir #tarifaForm");
        String modalFormHtml = adminHtml.substring(modalFormStart, modalFormEnd);
        assertFalse(modalFormHtml.contains("id=\"tarifaBajadaPlancha\""),
                "El campo de bajada de plancha debe estar por fuera del formulario modal #tarifaForm");
    }

    @Test
    @Transactional
    @DisplayName("ADMIN consulta y edita el precio global de bajada de plancha (Sublimación y DTF) e impacta en calculadora DTF")
    void shouldAllowAdminToUpdateGlobalBajadaPlanchaPriceAndReflectInPublicAndCalculadora_whenPutEndpointCalled() throws Exception {
        // ARRANGE
        String updateBody = """
                { "precioBajadaPlancha": 3200.00 }
                """;
        String badBody = """
                { "precioBajadaPlancha": -100.00 }
                """;

        MvcResult tarifasRes = mockMvc.perform(get("/api/admin/tarifas").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tarifas = objectMapper.readTree(tarifasRes.getResponse().getContentAsString());
        long dtfId = -1;
        for (JsonNode t : tarifas) {
            if ("DTF".equals(t.get("tecnica").asText())) {
                dtfId = t.get("id").asLong();
                break;
            }
        }
        assertTrue(dtfId > 0, "Debe existir al menos una tarifa DTF en el seed");

        // ACT
        ResultActions anonGet = mockMvc.perform(get("/api/admin/tarifas/bajada-plancha"));
        ResultActions empPut = mockMvc.perform(put("/api/admin/tarifas/bajada-plancha")
                .with(user("empleado@mz.test").roles("EMPLEADO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateBody));
        ResultActions initialGet = mockMvc.perform(get("/api/admin/tarifas/bajada-plancha")
                .with(user("admin@mz.test").roles("ADMIN")));
        ResultActions badPut = mockMvc.perform(put("/api/admin/tarifas/bajada-plancha")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(badBody));
        ResultActions okPut = mockMvc.perform(put("/api/admin/tarifas/bajada-plancha")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateBody));
        ResultActions publicGet = mockMvc.perform(get("/api/publico/tarifas/bajada-plancha"));
        ResultActions calcDtfRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "costoMetroDtf": 23000.00,
                          "cantidadPrendas": 2,
                          "cantidadBajadas": 2,
                          "incluirCompraMinima": false,
                          "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }]
                        }
                        """.formatted(dtfId)));

        // ASSERT
        anonGet.andExpect(status().isUnauthorized());
        empPut.andExpect(status().isForbidden());
        initialGet.andExpect(status().isOk())
                .andExpect(jsonPath("$.precioBajadaPlancha").value(2500.0));
        badPut.andExpect(status().isBadRequest());
        okPut.andExpect(status().isOk())
                .andExpect(jsonPath("$.precioBajadaPlancha").value(3200.0));
        publicGet.andExpect(status().isOk())
                .andExpect(jsonPath("$.precioBajadaPlancha").value(3200.0));
        calcDtfRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.costoBajadaUnitario").value(3200.0))
                .andExpect(jsonPath("$.subtotalBajadasPorPrenda").value(6400.0))
                .andExpect(jsonPath("$.subtotalBajadasTotal").value(12800.0));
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

        String updateBody = """
                {
                  "tecnica": "SUBLIMACION",
                  "nombreEstampa": "%s",
                  "medidaCm": "%s",
                  "precioTramo1": 15900.00,
                  "activo": true
                }
                """.formatted(nombre.replace("\"", "\\\""), medida.replace("\"", "\\\""));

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
                .andExpect(content().string(containsString("15900")));
    }

    @Test
    @Transactional
    @DisplayName("ADMIN elimina una tarifa vía DELETE /api/admin/tarifas/{id} y puede volver a crearla; anónimo recibe 401, EMPLEADO 403 y faltante 404")
    void shouldAllowAdminToDeleteTarifaAndRecreateSameName_whenDeleteAdminTarifasCalled() throws Exception {
        // ARRANGE
        String createBody = """
                {
                  "tecnica": "SUBLIMACION",
                  "categoriaProducto": "TEXTIL",
                  "nombreEstampa": "Tarifa Temporal Delete",
                  "medidaCm": "15 x 15",
                  "precioTramo1": 9900.00,
                  "activo": true
                }
                """;
        MvcResult createRes = mockMvc.perform(post("/api/admin/tarifas")
                        .with(user("admin@mz.test").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        long tarifaId = created.get("id").asLong();

        String recreateBody = """
                {
                  "tecnica": "SUBLIMACION",
                  "categoriaProducto": "TEXTIL",
                  "nombreEstampa": "Tarifa Temporal Delete",
                  "medidaCm": "15 x 15",
                  "precioTramo1": 10500.00,
                  "activo": true
                }
                """;

        // ACT
        ResultActions anonDelete = mockMvc.perform(delete("/api/admin/tarifas/" + tarifaId));
        ResultActions empDelete = mockMvc.perform(delete("/api/admin/tarifas/" + tarifaId)
                .with(user("empleado@mz.test").roles("EMPLEADO")));
        ResultActions notFoundDelete = mockMvc.perform(delete("/api/admin/tarifas/999999")
                .with(user("admin@mz.test").roles("ADMIN")));
        ResultActions adminDelete = mockMvc.perform(delete("/api/admin/tarifas/" + tarifaId)
                .with(user("admin@mz.test").roles("ADMIN")));
        ResultActions adminListAfter = mockMvc.perform(get("/api/admin/tarifas")
                .with(user("admin@mz.test").roles("ADMIN")));
        ResultActions publicListAfter = mockMvc.perform(get("/api/publico/tarifas")
                .param("tecnica", "SUBLIMACION"));
        ResultActions recreateRes = mockMvc.perform(post("/api/admin/tarifas")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(recreateBody));

        // ASSERT
        anonDelete.andExpect(status().isUnauthorized());
        empDelete.andExpect(status().isForbidden());
        notFoundDelete.andExpect(status().isNotFound());
        adminDelete.andExpect(status().isNoContent());
        adminListAfter.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Tarifa Temporal Delete"))));
        publicListAfter.andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Tarifa Temporal Delete"))));
        recreateRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreEstampa").value("Tarifa Temporal Delete"))
                .andExpect(jsonPath("$.precioTramo1").value(10500.0))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    @DisplayName("TarifasAdmin JS valida y construye payload simplificado con Técnica, Medida, Nombre y Precio")
    void shouldValidateTarifaPayloadForSublimacionAndDtf_whenAdminJsHelperEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(TARIFAS_JS_PATH), "Debe existir static/js/tarifas.js");
        String script = """
                const assert = require('assert');
                const TarifasAdmin = require(process.argv[2]);
                assert.strictEqual(typeof TarifasAdmin.validarTarifaPayload, 'function');
                assert.strictEqual(typeof TarifasAdmin.construirPayloadTarifa, 'function');

                const payloadSub = TarifasAdmin.construirPayloadTarifa({
                    tecnica: 'SUBLIMACION',
                    medidaCm: ' 8 x 8 ',
                    nombreEstampa: ' Logo bolsillo ',
                    precioTramo1: '11000'
                });
                assert.deepStrictEqual(payloadSub, {
                    tecnica: 'SUBLIMACION',
                    categoriaProducto: 'TEXTIL',
                    nombreEstampa: 'Logo bolsillo',
                    medidaCm: '8 x 8',
                    precioTramo1: 11000,
                    activo: true
                });
                assert.strictEqual(TarifasAdmin.validarTarifaPayload(payloadSub).valido, true);

                const payloadTaza = TarifasAdmin.construirPayloadTarifa({
                    tecnica: 'SUBLIMACION',
                    categoriaProducto: 'TAZA',
                    medidaCm: '20 x 9.5',
                    nombreEstampa: 'Envolvente',
                    precioTramo1: 11000
                });
                assert.strictEqual(payloadTaza.categoriaProducto, 'TAZA');
                assert.strictEqual(TarifasAdmin.validarTarifaPayload(payloadTaza).valido, true);

                const badTazaDtf = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    categoriaProducto: 'TAZA',
                    medidaCm: '20 x 9.5',
                    nombreEstampa: 'Envolvente DTF',
                    precioTramo1: 11000
                });
                assert.strictEqual(badTazaDtf.valido, false);

                const badCategoria = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'SUBLIMACION',
                    categoriaProducto: 'DIGITAL',
                    medidaCm: '21 x 29.7',
                    nombreEstampa: 'Pack',
                    precioTramo1: 5000
                });
                assert.strictEqual(badCategoria.valido, false);

                const payloadDtf = TarifasAdmin.construirPayloadTarifa({
                    tecnica: 'DTF',
                    medidaCm: '28 x 35',
                    nombreEstampa: 'A3',
                    precioTramo1: 18500
                });
                assert.strictEqual(TarifasAdmin.validarTarifaPayload(payloadDtf).valido, true);

                const badTecnica = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'NONE',
                    medidaCm: '10 x 10',
                    nombreEstampa: 'Logo',
                    precioTramo1: 5000
                });
                assert.strictEqual(badTecnica.valido, false);

                const badMedida = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'SUBLIMACION',
                    medidaCm: '   ',
                    nombreEstampa: 'Logo',
                    precioTramo1: 5000
                });
                assert.strictEqual(badMedida.valido, false);

                const badNombre = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    medidaCm: '21 x 29.7',
                    nombreEstampa: '',
                    precioTramo1: 12000
                });
                assert.strictEqual(badNombre.valido, false);

                const badPrecio = TarifasAdmin.validarTarifaPayload({
                    tecnica: 'DTF',
                    medidaCm: '28 x 35',
                    nombreEstampa: 'A3',
                    precioTramo1: 0
                });
                assert.strictEqual(badPrecio.valido, false);

                assert.strictEqual(typeof TarifasAdmin.validarPrecioBajadaPlancha, 'function');
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha(0).valido, true);
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha('2500').valido, true);
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha('3250.5').valido, true);
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha('').valido, false);
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha(-50).valido, false);
                assert.strictEqual(TarifasAdmin.validarPrecioBajadaPlancha(99999999).valido, false);
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, TARIFAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al validar tarifas.js: " + run.output());
    }

    @Test
    @DisplayName("TarifasAdmin JS construye confirmación de borrado y etiquetas accesibles por fila")
    void shouldBuildDeleteConfirmationAndAccessibleLabels_whenTarifasAdminHelpersEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(TARIFAS_JS_PATH), "Debe existir static/js/tarifas.js");
        String script = """
                const assert = require('assert');
                const TarifasAdmin = require(process.argv[2]);
                assert.strictEqual(typeof TarifasAdmin.construirConfirmacionEliminarTarifa, 'function');
                assert.strictEqual(typeof TarifasAdmin.construirEtiquetaAccionTarifa, 'function');

                const confSub = TarifasAdmin.construirConfirmacionEliminarTarifa({
                    id: 10,
                    nombreEstampa: 'Hoja A4',
                    tecnica: 'SUBLIMACION',
                    categoriaProducto: 'TEXTIL',
                    medidaCm: '21 x 29.7'
                });
                assert.strictEqual(confSub.titulo, 'Eliminar tarifa');
                assert.strictEqual(confSub.textoCancelar, 'Cancelar');
                assert.strictEqual(confSub.textoConfirmar, 'Eliminar tarifa');
                assert.strictEqual(confSub.peligro, true);
                assert.ok(confSub.mensaje.includes('Hoja A4'));
                assert.ok(confSub.mensaje.includes('Sublimación'));
                assert.ok(confSub.mensaje.includes('Textil'));
                assert.ok(confSub.mensaje.includes('21 x 29.7 cm'));

                const confTaza = TarifasAdmin.construirConfirmacionEliminarTarifa({
                    id: 11,
                    nombreEstampa: 'Envolvente',
                    tecnica: 'SUBLIMACION',
                    categoriaProducto: 'TAZA',
                    medidaCm: '20 x 9.5 cm'
                });
                assert.ok(confTaza.mensaje.includes('Taza'));
                assert.ok(confTaza.mensaje.includes('20 x 9.5 cm'));
                assert.ok(!confTaza.mensaje.includes('20 x 9.5 cm cm'));

                const confDtf = TarifasAdmin.construirConfirmacionEliminarTarifa({
                    id: 12,
                    nombreEstampa: 'Espalda XL',
                    tecnica: 'DTF',
                    categoriaProducto: 'TEXTIL',
                    medidaCm: '45 x 55'
                });
                assert.ok(confDtf.mensaje.includes('DTF'));

                assert.strictEqual(
                    TarifasAdmin.construirEtiquetaAccionTarifa('Editar', {
                        nombreEstampa: 'Hoja A4',
                        tecnica: 'SUBLIMACION',
                        categoriaProducto: 'TEXTIL'
                    }),
                    'Editar Hoja A4 (Sublimación, Textil)'
                );
                assert.strictEqual(
                    TarifasAdmin.construirEtiquetaAccionTarifa('Eliminar', {
                        nombreEstampa: 'Envolvente',
                        tecnica: 'SUBLIMACION',
                        categoriaProducto: 'TAZA'
                    }),
                    'Eliminar Envolvente (Sublimación, Taza)'
                );
                """;

        // ACT
        NodeRunResult run = ejecutarScriptNode(script, TARIFAS_JS_PATH.toString());

        // ASSERT
        assertEquals(0, run.exitCode(), "Fallo al validar helpers de eliminación en tarifas.js: " + run.output());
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
                        containsString("id=\"orderEntregaGroup\""),
                        containsString("id=\"orderEntrega\""),
                        containsString("id=\"orderDigitalNotice\""),
                        containsString("Mi Perfil → Mis Descargas"),
                        containsString("id=\"bankDetailsTitle\""),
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
        assertTrue(dashboardJs.contains("window.apiDelete = apiDelete"), "dashboard.js debe exponer window.apiDelete");
        assertTrue(tarifasJs.contains("/api/admin/tarifas"), "tarifas.js debe consumir /api/admin/tarifas");
        assertTrue(tarifasJs.contains("showModal"), "tarifas.js debe abrir modal nativo con showModal()");
        assertTrue(tarifasJs.contains("tarifa-delete-btn"), "tarifas.js debe renderizar botón de eliminar tarifa");
        assertTrue(tarifasJs.contains("confirmarAccionAdmin"), "tarifas.js debe confirmar borrado con diálogo nativo");
        assertTrue(tarifasJs.contains("window.apiDelete"), "tarifas.js debe invocar window.apiDelete");
        assertTrue(tarifasJs.contains("aria-label"), "tarifas.js debe asignar aria-label accesible por fila");
        assertFalse(tarifasJs.contains("window.confirm("), "tarifas.js no debe usar window.confirm()");

        assertTrue(carritoEstadoJs.contains("showModal"), "carrito-estado.js debe abrir checkout con showModal()");
        assertTrue(carritoEstadoJs.contains("HTMLDialogElement"), "carrito-estado.js debe incluir guard de closedBy");
        assertTrue(carritoEstadoJs.contains("isSoloDigitalCart"), "carrito-estado.js debe detectar carritos 100% digitales");
        assertTrue(carritoEstadoJs.contains("orderEntregaGroup"), "carrito-estado.js debe ocultar la forma de entrega en packs digitales");
        assertTrue(carritoEstadoJs.contains("orderDigitalNotice"), "carrito-estado.js debe mostrar el aviso de descarga digital");

        assertTrue(carritoCss.contains("checkout-dialog:modal"), "carrito.css debe estilizar checkout-dialog:modal");
        assertTrue(carritoCss.contains(".checkout-digital-notice"), "carrito.css debe estilizar el aviso de descarga digital");
        assertTrue(carritoCss.contains("overscroll-behavior: contain"), "carrito.css debe contener el scroll bajo el modal");
        assertTrue(carritoCss.contains(".payment-method-selector"), "carrito.css debe estilizar métodos de pago");
        assertTrue(carritoCss.contains(".bank-details-card"), "carrito.css debe estilizar datos bancarios");

        assertTrue(adminCss.contains("admin-native-dialog:modal"), "admin.css debe estilizar admin-native-dialog:modal");
        assertTrue(adminCss.contains("@container (width < 680px)"), "admin.css debe adaptar tabla de tarifas en contenedor estrecho");
        assertTrue(adminCss.contains(".tarifa-actions-group"), "admin.css debe agrupar botones Editar y Eliminar");
        assertTrue(adminCss.contains(".tarifa-delete-btn"), "admin.css debe incluir target táctil accesible para eliminar tarifa");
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
