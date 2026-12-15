package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.repository.TarifaEstampadoRepository;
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
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD/AAA para Calculadora Interna de Costos Solo-Diseño (DTF y Sublimación) exclusiva ADMIN.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CalculadoraCostosAdminTest {

    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js").toAbsolutePath();
    private static final Path CALCULADORA_JS_PATH = Path.of("src/main/resources/static/js/calculadora-admin.js").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TarifaEstampadoRepository tarifaRepository;

    @Test
    @DisplayName("CA-02: Bloquea usuarios sin sesión (401) y roles EMPLEADO / CLIENTE (403) en /api/admin/calculadora/**")
    void shouldBlockNonAdminRolesFromCalculadoraEndpoints_whenEmployeeOrClientOrAnonymousRequests() throws Exception {
        // ARRANGE
        String simPayload = """
                {
                  "costoMetroDtf": 25000.00,
                  "margenDtfPct": 50.00,
                  "mermaDtfPct": 0.00,
                  "redondeoDtf": 100,
                  "costoHojaA4Sublimacion": 450.00,
                  "costoBajadaPlancha": 500.00,
                  "margenSubTramo1Pct": 120.00,
                  "margenSubTramo2Pct": 90.00,
                  "margenSubTramo3Pct": 75.00,
                  "redondeoSublimacion": 100
                }
                """;
        String presPayload = """
                { "tecnica": "DTF", "items": [{ "dimensionId": 1, "cantidad": 1 }] }
                """;

        // ACT
        ResultActions anonGet = mockMvc.perform(get("/api/admin/calculadora/configuracion"));
        ResultActions empGet = mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("emp@mz.test").roles("EMPLEADO")));
        ResultActions empSim = mockMvc.perform(post("/api/admin/calculadora/simular").with(user("emp@mz.test").roles("EMPLEADO")).contentType(MediaType.APPLICATION_JSON).content(simPayload));
        ResultActions empApp = mockMvc.perform(post("/api/admin/calculadora/aplicar").with(user("emp@mz.test").roles("EMPLEADO")).contentType(MediaType.APPLICATION_JSON).content(simPayload));
        ResultActions empPre = mockMvc.perform(post("/api/admin/calculadora/presupuestar").with(user("emp@mz.test").roles("EMPLEADO")).contentType(MediaType.APPLICATION_JSON).content(presPayload));
        String dtfPayload = """
                {
                  "costoMetroDtf": 23000.00,
                  "cantidadPrendas": 10,
                  "cantidadBajadas": 2,
                  "incluirCompraMinima": false,
                  "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": 1 }]
                }
                """;
        ResultActions anonDtf = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf").contentType(MediaType.APPLICATION_JSON).content(dtfPayload));
        ResultActions empDtf = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf").with(user("emp@mz.test").roles("EMPLEADO")).contentType(MediaType.APPLICATION_JSON).content(dtfPayload));
        ResultActions cliDtf = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf").with(user("cli@mz.test").roles("CLIENTE")).contentType(MediaType.APPLICATION_JSON).content(dtfPayload));
        ResultActions cliGet = mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("cli@mz.test").roles("CLIENTE")));

        // ASSERT
        anonGet.andExpect(status().isUnauthorized());
        anonDtf.andExpect(status().isUnauthorized());
        empGet.andExpect(status().isForbidden());
        empSim.andExpect(status().isForbidden());
        empApp.andExpect(status().isForbidden());
        empPre.andExpect(status().isForbidden());
        empDtf.andExpect(status().isForbidden());
        cliGet.andExpect(status().isForbidden());
        cliDtf.andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-02: GET /api/admin/calculadora/configuracion entrega seed inicial V8, dimensiones activas y tarifas DTF activas")
    void shouldReturnSeededConfigAndTenPrintOnlyDimensions_whenAdminRequestsConfig() throws Exception {
        // ARRANGE
        int expectedDtfCount = tarifaRepository.findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado.DTF).size();
        int expectedDimCount = tarifaRepository.findByActivoTrueOrderByTecnicaAscIdAsc().size();
        var req = get("/api/admin/calculadora/configuracion").with(user("admin@mz.test").roles("ADMIN"));

        // ACT
        ResultActions res = mockMvc.perform(req);

        // ASSERT
        assertTrue(expectedDtfCount >= 1, "Debe existir al menos una tarifa DTF activa");
        res.andExpect(status().isOk())
                .andExpect(jsonPath("$.config.costoMetroDtf").value(23000.0))
                .andExpect(jsonPath("$.config.costoHojaA4Sublimacion").value(420.0))
                .andExpect(jsonPath("$.config.costoBajadaPlancha").value(500.0))
                .andExpect(jsonPath("$.dimensiones", hasSize(expectedDimCount)))
                .andExpect(jsonPath("$.tarifasDtf", hasSize(expectedDtfCount)));
    }

    @Test
    @Transactional
    @DisplayName("CA-01/CA-03: Simular muestra deltas exactos sin guardar ni alterar /api/publico/tarifas; Aplicar persiste cambios")
    void shouldSimulateWithoutPersistingAndApplyNewPrintOnlyPrices_whenAdminUpdatesMetroDtfAndSublimacion() throws Exception {
        // ARRANGE
        MvcResult publicBefore = mockMvc.perform(get("/api/publico/tarifas"))
                .andExpect(status().isOk())
                .andReturn();
        String publicBeforeBody = publicBefore.getResponse().getContentAsString();

        String updatePayload = """
                {
                  "costoMetroDtf": 30000.00,
                  "margenDtfPct": 50.00,
                  "mermaDtfPct": 0.00,
                  "redondeoDtf": 100,
                  "costoHojaA4Sublimacion": 500.00,
                  "costoBajadaPlancha": 600.00,
                  "margenSubTramo1Pct": 120.00,
                  "margenSubTramo2Pct": 90.00,
                  "margenSubTramo3Pct": 75.00,
                  "redondeoSublimacion": 100
                }
                """;
        String badTramosPayload = """
                {
                  "costoMetroDtf": 30000.00,
                  "margenDtfPct": 50.00,
                  "mermaDtfPct": 0.00,
                  "redondeoDtf": 100,
                  "costoHojaA4Sublimacion": 500.00,
                  "costoBajadaPlancha": 600.00,
                  "margenSubTramo1Pct": 80.00,
                  "margenSubTramo2Pct": 110.00,
                  "margenSubTramo3Pct": 70.00,
                  "redondeoSublimacion": 100
                }
                """;

        // ACT — 1. Simular válido + rechazar tramos invertidos
        ResultActions badRes = mockMvc.perform(post("/api/admin/calculadora/simular")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(badTramosPayload));

        MvcResult simRes = mockMvc.perform(post("/api/admin/calculadora/simular")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updatePayload))
                .andExpect(status().isOk())
                .andReturn();

        // ASSERT — Simulación
        badRes.andExpect(status().isBadRequest());
        JsonNode simJson = objectMapper.readTree(simRes.getResponse().getContentAsString());
        JsonNode dtf1m = null;
        JsonNode dtfPechoA4 = null;
        for (JsonNode item : simJson.get("items")) {
            String nombre = item.get("nombre").asText();
            if ("DTF".equals(item.get("tecnica").asText()) && nombre.contains("1m")) {
                dtf1m = item;
            }
            if ("DTF".equals(item.get("tecnica").asText()) && nombre.contains("Pecho")) {
                dtfPechoA4 = item;
            }
        }
        assertNotNull(dtf1m, "Debe incluir DTF 1m completo en simulación");
        assertNotNull(dtfPechoA4, "Debe incluir DTF Pecho / A4 en simulación");
        assertEquals(0, new BigDecimal("30000.00").compareTo(dtf1m.get("costoNuevo").decimalValue()));
        assertEquals(0, new BigDecimal("45000.00").compareTo(dtf1m.get("precioTramo1Nuevo").decimalValue()));
        assertEquals(0, new BigDecimal("15000.00").compareTo(dtf1m.get("gananciaTramo1Nueva").decimalValue()));
        assertEquals(0, new BigDecimal("5000.00").compareTo(dtfPechoA4.get("costoNuevo").decimalValue()));
        assertEquals(0, new BigDecimal("7500.00").compareTo(dtfPechoA4.get("precioTramo1Nuevo").decimalValue()));

        // Simular NO debe persistir en BD
        mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.config.costoMetroDtf").value(23000.0));

        // ACT — 2. Aplicar cambios
        mockMvc.perform(post("/api/admin/calculadora/aplicar")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.config.costoMetroDtf").value(30000.0));

        // ASSERT — Persistido solo en calculadora y sin tocar /api/publico/tarifas
        mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.config.costoMetroDtf").value(30000.0));

        String publicAfterBody = mockMvc.perform(get("/api/publico/tarifas"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertEquals(publicBeforeBody, publicAfterBody, "Tarifas públicas de remera no deben alterarse");
    }

    @Test
    @DisplayName("CA-04: Presupuestador calcula consumo (metros DTF o A4 + bajadas), tramos Sublimación, costo y ganancia neta")
    void shouldQuoteMultiDimensionPrintOnlyOrderForDtfAndSublimacion_whenAdminCallsPresupuestar() throws Exception {
        // ARRANGE
        MvcResult cfgRes = mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dims = objectMapper.readTree(cfgRes.getResponse().getContentAsString()).get("dimensiones");

        long idDtf10 = -1;
        long idDtfPecho = -1;
        long idSubA4 = -1;
        for (JsonNode d : dims) {
            String tec = d.get("tecnica").asText();
            String nombre = d.get("nombre").asText();
            if ("DTF".equals(tec) && nombre.contains("Logo chico")) idDtf10 = d.get("id").asLong();
            if ("DTF".equals(tec) && nombre.contains("Pecho")) idDtfPecho = d.get("id").asLong();
            if ("SUBLIMACION".equals(tec) && nombre.contains("Hoja A4 completa")) idSubA4 = d.get("id").asLong();
        }
        assertTrue(idDtf10 > 0 && idDtfPecho > 0 && idSubA4 > 0, "Deben existir las dimensiones semilla");

        String presDtfBody = """
                {
                  "tecnica": "DTF",
                  "items": [
                    { "dimensionId": %d, "cantidad": 6 },
                    { "dimensionId": %d, "cantidad": 3 }
                  ]
                }
                """.formatted(idDtf10, idDtfPecho);

        String presSubBody = """
                {
                  "tecnica": "SUBLIMACION",
                  "items": [
                    { "dimensionId": %d, "cantidad": 6 }
                  ]
                }
                """.formatted(idSubA4);

        // ACT
        MvcResult dtfRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(presDtfBody))
                .andExpect(status().isOk())
                .andReturn();

        MvcResult subRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(presSubBody))
                .andExpect(status().isOk())
                .andReturn();

        // ASSERT
        JsonNode dtfJson = objectMapper.readTree(dtfRes.getResponse().getContentAsString());
        assertEquals(0, new BigDecimal("1.00").compareTo(dtfJson.get("metrosDtfTotales").decimalValue()));
        assertEquals(9, dtfJson.get("cantidadTotalEstampas").asInt());
        BigDecimal dtfCosto = dtfJson.get("costoTotal").decimalValue();
        BigDecimal dtfPrecio = dtfJson.get("precioTotal").decimalValue();
        BigDecimal dtfGanancia = dtfJson.get("gananciaNeta").decimalValue();
        assertTrue(dtfPrecio.compareTo(dtfCosto) > 0);
        assertEquals(0, dtfPrecio.subtract(dtfCosto).compareTo(dtfGanancia));
        assertTrue(dtfJson.get("resumenWhatsapp").asText().contains("DTF"));

        JsonNode subJson = objectMapper.readTree(subRes.getResponse().getContentAsString());
        assertEquals("TRAMO_2_SEMI_MAYORISTA", subJson.get("tramoAplicado").asText());
        assertEquals(0, new BigDecimal("6.00").compareTo(subJson.get("hojasA4Totales").decimalValue()));
        assertEquals(6, subJson.get("bajadasPlanchaTotales").asInt());
        assertTrue(subJson.get("gananciaNeta").decimalValue().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @Transactional
    @DisplayName("DTF-01: Calcula Frente/Espalda desde tarifas del editor, bajadas ($2.500 c/u), compra mínima y refleja edición de tarifas")
    void shouldQuoteDtfWithTariffDimensionsBajadasAndCompraMinima_whenAdminCallsPresupuestarDtf() throws Exception {
        // ARRANGE
        MvcResult cfgRes = mockMvc.perform(get("/api/admin/calculadora/configuracion").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tarifasDtf = objectMapper.readTree(cfgRes.getResponse().getContentAsString()).get("tarifasDtf");
        assertNotNull(tarifasDtf);

        JsonNode tarifaFrente = null;
        JsonNode tarifaEspalda = null;
        for (JsonNode t : tarifasDtf) {
            String nombre = t.get("nombreEstampa").asText();
            if (nombre.contains("Logo chico")) tarifaFrente = t;
            if (nombre.contains("Espalda")) tarifaEspalda = t;
        }
        assertNotNull(tarifaFrente, "Debe existir tarifa DTF Logo chico");
        assertNotNull(tarifaEspalda, "Debe existir tarifa DTF Espalda");

        long frenteId = tarifaFrente.get("id").asLong();
        long espaldaId = tarifaEspalda.get("id").asLong();
        BigDecimal frentePrecio = tarifaFrente.get("precioTramo1").decimalValue();
        BigDecimal espaldaPrecio = tarifaEspalda.get("precioTramo1").decimalValue();

        String sinMinimoBody = """
                {
                  "costoMetroDtf": 23000.00,
                  "cantidadPrendas": 20,
                  "cantidadBajadas": 2,
                  "incluirCompraMinima": false,
                  "estampas": [
                    { "lado": "FRENTE", "tarifaEstampadoId": %d },
                    { "lado": "ESPALDA", "tarifaEstampadoId": %d }
                  ]
                }
                """.formatted(frenteId, espaldaId);

        String conMinimoBody = """
                {
                  "costoMetroDtf": 28000.00,
                  "cantidadPrendas": 20,
                  "cantidadBajadas": 2,
                  "incluirCompraMinima": true,
                  "estampas": [
                    { "lado": "FRENTE", "tarifaEstampadoId": %d },
                    { "lado": "ESPALDA", "tarifaEstampadoId": %d }
                  ]
                }
                """.formatted(frenteId, espaldaId);

        // ACT
        MvcResult sinMinRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(sinMinimoBody))
                .andExpect(status().isOk())
                .andReturn();

        MvcResult conMinRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(conMinimoBody))
                .andExpect(status().isOk())
                .andReturn();

        // ASSERT — Sin compra mínima
        JsonNode sinMinJson = objectMapper.readTree(sinMinRes.getResponse().getContentAsString());
        BigDecimal estampasPorPrenda = frentePrecio.add(espaldaPrecio);
        BigDecimal estampasTotal = estampasPorPrenda.multiply(new BigDecimal("20"));
        BigDecimal bajadasTotal = new BigDecimal("100000.00");
        BigDecimal expectedTotal = estampasTotal.add(bajadasTotal);

        assertEquals(20, sinMinJson.get("cantidadPrendas").asInt());
        assertEquals(2, sinMinJson.get("cantidadBajadas").asInt());
        assertEquals(0, new BigDecimal("5000.00").compareTo(sinMinJson.get("subtotalBajadasPorPrenda").decimalValue()));
        assertEquals(0, bajadasTotal.compareTo(sinMinJson.get("subtotalBajadasTotal").decimalValue()));
        assertEquals(0, BigDecimal.ZERO.compareTo(sinMinJson.get("montoCompraMinima").decimalValue()));
        assertEquals(0, expectedTotal.compareTo(sinMinJson.get("totalGeneral").decimalValue()));
        assertEquals(0, estampasPorPrenda.add(new BigDecimal("5000.00")).compareTo(sinMinJson.get("precioPorPrenda").decimalValue()));
        assertEquals(0, new BigDecimal("11.67").compareTo(sinMinJson.get("metrosDtfTotales").decimalValue()));
        assertEquals(0, new BigDecimal("268410.00").compareTo(sinMinJson.get("costoInsumoDtf").decimalValue()));
        assertEquals("FRENTE", sinMinJson.get("estampas").get(0).get("lado").asText());
        assertEquals("10", sinMinJson.get("estampas").get(0).get("anchoCm").asText());
        assertEquals("10", sinMinJson.get("estampas").get(0).get("largoCm").asText());
        assertEquals(20, sinMinJson.get("estampas").get(0).get("cantidad").asInt());
        assertEquals("ESPALDA", sinMinJson.get("estampas").get(1).get("lado").asText());
        assertEquals("40", sinMinJson.get("estampas").get(1).get("anchoCm").asText());
        assertEquals("50", sinMinJson.get("estampas").get(1).get("largoCm").asText());
        assertTrue(sinMinJson.get("resumenWhatsapp").asText().contains("Presupuesto DTF"));

        // ASSERT — Con compra mínima ($28.000 sumado al total)
        JsonNode conMinJson = objectMapper.readTree(conMinRes.getResponse().getContentAsString());
        BigDecimal expectedConMin = expectedTotal.add(new BigDecimal("28000.00"));
        assertEquals(0, new BigDecimal("28000.00").compareTo(conMinJson.get("montoCompraMinima").decimalValue()));
        assertEquals(0, expectedConMin.compareTo(conMinJson.get("totalGeneral").decimalValue()));
        assertEquals(0, expectedConMin.divide(new BigDecimal("20")).compareTo(conMinJson.get("precioPorPrenda").decimalValue()));

        // ACT & ASSERT — Editar tarifa DTF vía /api/admin/tarifas impacta inmediatamente en presupuestar-dtf
        String updateTarifaBody = """
                {
                  "tecnica": "DTF",
                  "nombreEstampa": "%s",
                  "medidaCm": "%s",
                  "entranPorMetro": %d,
                  "costoInsumoTotal": %s,
                  "precioTramo1": 19500.00,
                  "precioTramo2": null,
                  "precioTramo3": null,
                  "activo": true
                }
                """.formatted(
                tarifaFrente.get("nombreEstampa").asText(),
                tarifaFrente.get("medidaCm").asText(),
                tarifaFrente.get("entranPorMetro").asInt(),
                tarifaFrente.get("costoInsumoTotal").decimalValue().toPlainString()
        );
        mockMvc.perform(put("/api/admin/tarifas/" + frenteId)
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateTarifaBody))
                .andExpect(status().isOk());

        MvcResult updatedDtfRes = mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "costoMetroDtf": 23000.00,
                          "cantidadPrendas": 2,
                          "cantidadBajadas": 1,
                          "incluirCompraMinima": false,
                          "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }]
                        }
                        """.formatted(frenteId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode updatedJson = objectMapper.readTree(updatedDtfRes.getResponse().getContentAsString());
        assertEquals(0, new BigDecimal("19500.00").compareTo(updatedJson.get("estampas").get(0).get("precioUnitario").decimalValue()));
        assertEquals(0, new BigDecimal("44000.00").compareTo(updatedJson.get("totalGeneral").decimalValue()));
    }

    @Test
    @DisplayName("DTF-02: Rechaza con 400/404 payloads DTF inválidos (sin estampas, lado duplicado, tarifa Sublimación o inexistente)")
    void shouldRejectInvalidDtfBudgetPayloads_whenValidationFails() throws Exception {
        // ARRANGE
        MvcResult tarifasRes = mockMvc.perform(get("/api/admin/tarifas").with(user("admin@mz.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode allTarifas = objectMapper.readTree(tarifasRes.getResponse().getContentAsString());
        long dtfId = -1;
        long subId = -1;
        for (JsonNode t : allTarifas) {
            if ("DTF".equals(t.get("tecnica").asText()) && dtfId < 0) dtfId = t.get("id").asLong();
            if ("SUBLIMACION".equals(t.get("tecnica").asText()) && subId < 0) subId = t.get("id").asLong();
        }
        assertTrue(dtfId > 0 && subId > 0);

        String emptyEstampas = """
                { "costoMetroDtf": 23000, "cantidadPrendas": 5, "cantidadBajadas": 1, "incluirCompraMinima": false, "estampas": [] }
                """;
        String duplicateLado = """
                {
                  "costoMetroDtf": 23000,
                  "cantidadPrendas": 5,
                  "cantidadBajadas": 2,
                  "incluirCompraMinima": false,
                  "estampas": [
                    { "lado": "FRENTE", "tarifaEstampadoId": %d },
                    { "lado": "FRENTE", "tarifaEstampadoId": %d }
                  ]
                }
                """.formatted(dtfId, dtfId);
        String zeroMetro = """
                { "costoMetroDtf": 0, "cantidadPrendas": 5, "cantidadBajadas": 1, "incluirCompraMinima": false, "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }] }
                """.formatted(dtfId);
        String zeroPrendas = """
                { "costoMetroDtf": 23000, "cantidadPrendas": 0, "cantidadBajadas": 1, "incluirCompraMinima": false, "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }] }
                """.formatted(dtfId);
        String negBajadas = """
                { "costoMetroDtf": 23000, "cantidadPrendas": 5, "cantidadBajadas": -1, "incluirCompraMinima": false, "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }] }
                """.formatted(dtfId);
        String subTarifaInDtf = """
                { "costoMetroDtf": 23000, "cantidadPrendas": 5, "cantidadBajadas": 1, "incluirCompraMinima": false, "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": %d }] }
                """.formatted(subId);
        String missingTarifa = """
                { "costoMetroDtf": 23000, "cantidadPrendas": 5, "cantidadBajadas": 1, "incluirCompraMinima": false, "estampas": [{ "lado": "FRENTE", "tarifaEstampadoId": 999999 }] }
                """;

        // ACT & ASSERT
        for (String badBody : List.of(emptyEstampas, duplicateLado, zeroMetro, zeroPrendas, negBajadas, subTarifaInDtf)) {
            mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                    .with(user("admin@mz.test").roles("ADMIN"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(badBody))
                    .andExpect(status().isBadRequest());
        }

        mockMvc.perform(post("/api/admin/calculadora/presupuestar-dtf")
                .with(user("admin@mz.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(missingTarifa))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-05: /admin renderiza solo Presupuestador rápido de taller para ADMIN y valida helper JS en Node")
    void shouldRenderCalculadoraViewInAdminAndValidateJsHelper_whenAdminPageAndNodeEvaluated() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(DASHBOARD_JS_PATH));
        var adminReq = get("/admin");

        // ACT
        ResultActions adminRes = mockMvc.perform(adminReq);
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH);

        // ASSERT — HTML + Dashboard permissions
        adminRes.andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-view=\"calculadora\""),
                        containsString("id=\"view-calculadora\""),
                        containsString("Presupuestador rápido de taller"),
                        containsString("id=\"calcPresTecnica\""),
                        containsString("id=\"calcDtfPanel\""),
                        containsString("id=\"calcDtfForm\""),
                        containsString("id=\"calcDtfMetro\""),
                        containsString("id=\"calcDtfPrendas\""),
                        containsString("id=\"calcDtfBajadas\""),
                        containsString("id=\"calcDtfCompraMinima\""),
                        containsString("id=\"calcDtfEstampasList\""),
                        containsString("id=\"calcDtfPrecioPrenda\""),
                        containsString("id=\"calcDtfTotal\""),
                        containsString("id=\"btnCopiarDtf\""),
                        containsString("id=\"calcSublimacionPanel\""),
                        containsString("id=\"calcPresDimension\""),
                        containsString("id=\"calcPresCantidad\""),
                        containsString("id=\"btnCalcAgregarLinea\""),
                        containsString("id=\"calcPresLineasBody\""),
                        containsString("id=\"calcError\""),
                        containsString("id=\"calcFeedback\""),
                        containsString("id=\"btnCopiarPresupuesto\""),
                        containsString("js/calculadora-admin.js"),
                        not(containsString("id=\"calcConfigForm\"")),
                        not(containsString("Variables de costos solo diseño")),
                        not(containsString("id=\"btnSimularCalc\"")),
                        not(containsString("id=\"btnAplicarCalc\"")),
                        not(containsString("id=\"calcMatrizBody\"")),
                        not(containsString("Matriz de dimensiones solo diseño"))
                )));

        assertTrue(dashboardJs.contains("'calculadora'"), "dashboard.js debe incluir 'calculadora' para ADMIN");
        assertFalse(dashboardJs.contains("EMPLEADO: ['pedidos', 'clientes', 'pagos', 'calculadora']"),
                "EMPLEADO no debe ver calculadora");

        // ACT & ASSERT — Node validation
        assertTrue(Files.exists(CALCULADORA_JS_PATH), "Debe existir static/js/calculadora-admin.js");
        String script = """
                const assert = require('assert');
                const CalcAdmin = require(process.argv[2]);
                assert.strictEqual(typeof CalcAdmin.validarLineaPresupuesto, 'function');
                assert.strictEqual(typeof CalcAdmin.parsearDimensionMedida, 'function');
                assert.strictEqual(typeof CalcAdmin.validarPresupuestoDtf, 'function');
                assert.strictEqual(typeof CalcAdmin.calcularResumenDtfLocal, 'function');

                const valid = CalcAdmin.validarLineaPresupuesto({ dimensionId: 1, cantidad: 5 });
                assert.strictEqual(valid.valido, true);

                const zeroQty = CalcAdmin.validarLineaPresupuesto({ dimensionId: 1, cantidad: 0 });
                assert.strictEqual(zeroQty.valido, false);
                assert.strictEqual(zeroQty.campo, 'cantidad');

                const negQty = CalcAdmin.validarLineaPresupuesto({ dimensionId: 1, cantidad: -3 });
                assert.strictEqual(negQty.valido, false);

                const badDim = CalcAdmin.validarLineaPresupuesto({ dimensionId: 0, cantidad: 2 });
                assert.strictEqual(badDim.valido, false);
                assert.strictEqual(badDim.campo, 'dimensionId');

                assert.deepStrictEqual(CalcAdmin.parsearDimensionMedida('10 x 10'), { anchoCm: '10', largoCm: '10' });
                assert.deepStrictEqual(CalcAdmin.parsearDimensionMedida('21 x 29.7'), { anchoCm: '21', largoCm: '29.7' });
                assert.deepStrictEqual(CalcAdmin.parsearDimensionMedida('1m completo'), { anchoCm: '58', largoCm: '100' });

                const tarifasMock = [
                  { id: 6, nombreEstampa: 'Logo chico', medidaCm: '10 x 10', entranPorMetro: 12, precioTramo1: 17375 },
                  { id: 9, nombreEstampa: 'Espalda', medidaCm: '40 x 50', entranPorMetro: 2, precioTramo1: 31750 }
                ];
                const dtfPayload = {
                  costoMetroDtf: 23000,
                  cantidadPrendas: 20,
                  cantidadBajadas: 2,
                  incluirCompraMinima: true,
                  estampas: [
                    { lado: 'FRENTE', tarifaEstampadoId: 6 },
                    { lado: 'ESPALDA', tarifaEstampadoId: 9 }
                  ]
                };
                assert.strictEqual(CalcAdmin.validarPresupuestoDtf(dtfPayload).valido, true);
                const resLocal = CalcAdmin.calcularResumenDtfLocal(dtfPayload, tarifasMock);
                assert.strictEqual(resLocal.subtotalBajadasTotal, 100000);
                assert.strictEqual(resLocal.montoCompraMinima, 23000);
                assert.strictEqual(resLocal.totalGeneral, (17375 + 31750) * 20 + 100000 + 23000);
                assert.strictEqual(resLocal.estampas[0].anchoCm, '10');
                assert.strictEqual(resLocal.estampas[0].cantidad, 20);

                const dupLado = CalcAdmin.validarPresupuestoDtf({
                  ...dtfPayload,
                  estampas: [
                    { lado: 'FRENTE', tarifaEstampadoId: 6 },
                    { lado: 'FRENTE', tarifaEstampadoId: 9 }
                  ]
                });
                assert.strictEqual(dupLado.valido, false);
                """;
        NodeRunResult run = ejecutarScriptNode(script, CALCULADORA_JS_PATH.toString());
        assertEquals(0, run.exitCode(), "Fallo al validar calculadora-admin.js: " + run.output());
    }

    private NodeRunResult ejecutarScriptNode(String scriptContent, String moduleArg) throws IOException, InterruptedException {
        Path tempScript = Files.createTempFile("mz-calc-node-", ".cjs");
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
