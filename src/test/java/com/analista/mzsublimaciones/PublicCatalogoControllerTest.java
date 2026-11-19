package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PublicProductoController;
import com.analista.mzsublimaciones.Controller.TarifaEstampadoController;
import com.analista.mzsublimaciones.Dto.TarifaPublicaDto;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Service.CatalogoProductoService;
import com.analista.mzsublimaciones.Service.ProductoPublicDto;
import com.analista.mzsublimaciones.Service.TarifaEstampadoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite verifying public catalog and rates endpoints following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-05, CA-07 and Business Rule RN-06 of [M02].
 */
class PublicCatalogoControllerTest {

    @Test
    @DisplayName("CA-05 / RN-06: GET /api/publico/tarifas filtra por técnica y omite costoInsumoTotal")
    void shouldReturnActivePublicRatesWithoutInternalCost_whenFilteredByTechnique() throws Exception {
        // ARRANGE
        TarifaEstampadoService tarifaService = mock(TarifaEstampadoService.class);
        TarifaPublicaDto dto = new TarifaPublicaDto(
                1L,
                TecnicaEstampado.SUBLIMACION,
                "Logo bolsillo",
                "8 x 8",
                null,
                new BigDecimal("11000.00"),
                new BigDecimal("9500.00"),
                new BigDecimal("9000.00")
        );
        when(tarifaService.listarPublicas(TecnicaEstampado.SUBLIMACION)).thenReturn(List.of(dto));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TarifaEstampadoController(tarifaService)).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/publico/tarifas").param("tecnica", "SUBLIMACION"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreEstampa").value("Logo bolsillo"))
                .andExpect(jsonPath("$[0].precioTramo1").value(11000.0))
                .andExpect(jsonPath("$[0].costoInsumoTotal").doesNotExist());
    }

    @Test
    @DisplayName("CA-07 / RN-06: GET /api/publico/productos filtra por categoría/tipo y omite campos internos")
    void shouldFilterPublicProductsAndOmitInternalFields_whenQueryParamsProvided() throws Exception {
        // ARRANGE
        CatalogoProductoService catalogoService = mock(CatalogoProductoService.class);
        ProductoPublicDto dto = new ProductoPublicDto();
        dto.setId(30);
        dto.setNombre("Remera Personaliz.");
        dto.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        dto.setCategoriaComercial(CategoriaProducto.TEXTIL);
        dto.setTecnicaDefault(TecnicaEstampado.SUBLIMACION);
        dto.setPrecioFijo(new BigDecimal("11000.00"));
        dto.setDisponibleBajoProduccion(true);
        dto.setFotosPorColor(Map.of());

        when(catalogoService.listarCatalogoPublico(CategoriaProducto.TEXTIL, TipoProducto.FISICO_PERSONALIZADO))
                .thenReturn(List.of(dto));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PublicProductoController(catalogoService)).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/publico/productos")
                .param("categoria", "TEXTIL")
                .param("tipo", "FISICO_PERSONALIZADO"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Remera Personaliz."))
                .andExpect(jsonPath("$[0].disponibleBajoProduccion").value(true))
                .andExpect(jsonPath("$[0].costoFijo").doesNotExist())
                .andExpect(jsonPath("$[0].archivoDigitalKey").doesNotExist());
    }
}
