package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PublicCarritoController;
import com.analista.mzsublimaciones.Controller.TallerDisenoController;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.InsumoVariantePublicaDto;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.TramoSublimacion;
import com.analista.mzsublimaciones.Service.DisenoClienteService;
import com.analista.mzsublimaciones.Service.InsumoBaseService;
import com.analista.mzsublimaciones.Service.PricingEngineService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite verifying public cart quoting, available variants without costs
 * and private design workshop streaming following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-03, CA-06, CA-07 and Business Rule RN-06 of [M03].
 */
class PublicCarritoControllerTest {

    @Test
    @DisplayName("CA-03 / RN-06: POST /api/publico/carrito/cotizar retorna cotización completa sin filtrar costos ni ganancias")
    void shouldReturnPublicQuoteWithoutInternalCosts_whenCartIsQuotedAnonymously() throws Exception {
        // ARRANGE
        PricingEngineService pricingEngineService = mock(PricingEngineService.class);
        InsumoBaseService insumoBaseService = mock(InsumoBaseService.class);

        CotizacionItemPublicoDto itemDto = new CotizacionItemPublicoDto(
                1,
                "Remera Spun Sublimable",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION,
                1L,
                "Logo bolsillo",
                "8 x 8",
                10L,
                "M",
                "Blanco",
                5,
                true,
                false,
                new BigDecimal("11000.00"),
                new BigDecimal("9500.00"),
                new BigDecimal("7500.00"),
                new BigDecimal("47500.00"),
                false,
                true,
                5,
                5,
                0,
                new BigDecimal("8000.00")
        );

        CotizacionCarritoPublicaResponse responseDto = new CotizacionCarritoPublicaResponse(
                List.of(itemDto),
                5,
                5,
                TramoSublimacion.TRAMO_2_SEMI_MAYORISTA,
                5,
                TramoSublimacion.TRAMO_3_MAYORISTA,
                "¡Tramo Semi-mayorista activado! Agregá 5 prendas de Sublimación más para Mayorista (10+ u.).",
                new BigDecimal("7500.00"),
                new BigDecimal("47500.00"),
                new BigDecimal("23750.00"),
                new BigDecimal("23750.00")
        );

        when(pricingEngineService.cotizarPublico(any(CotizacionCarritoRequest.class))).thenReturn(responseDto);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new PublicCarritoController(pricingEngineService, insumoBaseService)
        ).build();

        String body = """
                {
                  "items": [
                    {
                      "productoId": 1,
                      "tarifaEstampadoId": 1,
                      "insumoBaseId": 10,
                      "tecnica": "SUBLIMACION",
                      "cantidad": 5,
                      "talle": "M",
                      "color": "Blanco"
                    }
                  ]
                }
                """;

        // ACT
        ResultActions result = mockMvc.perform(post("/api/publico/carrito/cotizar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadSublimacionTotal").value(5))
                .andExpect(jsonPath("$.tramoSublimacionAplicado").value("TRAMO_2_SEMI_MAYORISTA"))
                .andExpect(jsonPath("$.total").value(47500.0))
                .andExpect(jsonPath("$.montoSena50").value(23750.0))
                .andExpect(jsonPath("$.items[0].mayoristaAplicado").value(true))
                .andExpect(jsonPath("$.items[0].cantidadMinimaMayorista").value(5))
                .andExpect(jsonPath("$.items[0].cantidadAcumuladaProducto").value(5))
                .andExpect(jsonPath("$.items[0].faltanParaMayorista").value(0))
                .andExpect(jsonPath("$.items[0].precioMayoristaBase").value(8000.0))
                .andExpect(content().string(not(containsString("costoUnitarioAplicado"))))
                .andExpect(content().string(not(containsString("costoSubtotal"))))
                .andExpect(content().string(not(containsString("costoTotal"))))
                .andExpect(content().string(not(containsString("gananciaEstimada"))));
    }

    @Test
    @DisplayName("CA-07 / RN-06: GET /api/publico/insumos-disponibles omite consumibles, costos y stock numérico")
    void shouldListActiveNonConsumableVariantsWithoutCostOrNumericStock_whenPublicRequested() throws Exception {
        // ARRANGE
        PricingEngineService pricingEngineService = mock(PricingEngineService.class);
        InsumoBaseService insumoBaseService = mock(InsumoBaseService.class);

        InsumoVariantePublicaDto variante = new InsumoVariantePublicaDto(
                10L,
                "Remera Spun Blanca",
                CategoriaInsumo.TEXTIL_SUBLIMACION,
                "M",
                "Blanco",
                true
        );

        when(insumoBaseService.listarVariantesPublicas(CategoriaInsumo.TEXTIL_SUBLIMACION))
                .thenReturn(List.of(variante));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new PublicCarritoController(pricingEngineService, insumoBaseService)
        ).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/publico/insumos-disponibles")
                .param("categoria", "TEXTIL_SUBLIMACION"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].nombre").value("Remera Spun Blanca"))
                .andExpect(jsonPath("$[0].talle").value("M"))
                .andExpect(jsonPath("$[0].disponibleBajoProduccion").value(true))
                .andExpect(content().string(not(containsString("costoUnitario"))))
                .andExpect(content().string(not(containsString("stockActual"))))
                .andExpect(content().string(not(containsString("stockMinimo"))));
    }

    @Test
    @DisplayName("CA-06: GET /api/pedidos/disenos/privado transmite bytes privados por StreamingResponseBody")
    void shouldStreamPrivateDesignBytes_whenWorkshopRequestsValidKey() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        byte[] payload = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        String storageKey = "private/disenos-clientes/arte-frente.png";
        when(disenoClienteService.abrirStreamPrivado(storageKey))
                .thenReturn(new StoredObject(storageKey, "image/png", payload.length, new ByteArrayInputStream(payload)));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new TallerDisenoController(disenoClienteService)
        ).build();

        // ACT
        MvcResult asyncResult = mockMvc.perform(get("/api/pedidos/disenos/privado")
                        .param("storageKey", storageKey))
                .andExpect(request().asyncStarted())
                .andReturn();
        ResultActions finalResult = mockMvc.perform(asyncDispatch(asyncResult));

        // ASSERT
        finalResult.andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("Pedidos BugFix: GET /api/pedidos/disenos/privado con download=true envía attachment y sanitiza el filename")
    void shouldReturnAttachmentWithSanitizedFilename_whenDownloadParamIsTrue() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        byte[] payload = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        String storageKey = "private/disenos-clientes/arte-frente.png";
        when(disenoClienteService.abrirStreamPrivado(storageKey))
                .thenReturn(new StoredObject(storageKey, "image/png", payload.length, new ByteArrayInputStream(payload)));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new TallerDisenoController(disenoClienteService)
        ).build();

        // ACT
        MvcResult asyncResult = mockMvc.perform(get("/api/pedidos/disenos/privado")
                        .param("storageKey", storageKey)
                        .param("download", "true")
                        .param("filename", "../carpeta/logo\r\nfinal.png"))
                .andExpect(request().asyncStarted())
                .andReturn();
        ResultActions finalResult = mockMvc.perform(asyncDispatch(asyncResult));

        // ASSERT
        finalResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("logofinal.png")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, not(containsString(".."))))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, not(containsString("/"))))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("Pedidos BugFix: GET /api/pedidos/disenos/privado sin parámetro download responde Content-Disposition inline")
    void shouldReturnInlineDispositionByDefault_whenDownloadParamIsOmitted() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        byte[] payload = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        String storageKey = "private/disenos-clientes/arte-frente.png";
        when(disenoClienteService.abrirStreamPrivado(storageKey))
                .thenReturn(new StoredObject(storageKey, "image/png", payload.length, new ByteArrayInputStream(payload)));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new TallerDisenoController(disenoClienteService)
        ).build();

        // ACT
        MvcResult asyncResult = mockMvc.perform(get("/api/pedidos/disenos/privado")
                        .param("storageKey", storageKey))
                .andExpect(request().asyncStarted())
                .andReturn();
        ResultActions finalResult = mockMvc.perform(asyncDispatch(asyncResult));

        // ASSERT
        finalResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("arte-frente.png")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }
}
