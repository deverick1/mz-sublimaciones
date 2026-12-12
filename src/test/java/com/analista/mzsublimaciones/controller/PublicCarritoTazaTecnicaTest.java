package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.ProductoRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PublicCarritoTazaTecnicaTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private TarifaEstampadoRepository tarifaRepository;

    @Test
    @DisplayName("Taza personalizada: acepta Sublimación + tarifa TAZA y rechaza DTF o tarifa TEXTIL")
    void shouldQuoteTazaWithSublimacionTazaRateAndRejectDtfOrTextilRate_whenPublicEndpointsCalled() throws Exception {
        // ARRANGE
        Producto taza = new Producto();
        taza.setNombre("Taza Sublimable Test");
        taza.setTipo(TipoProducto.FISICO_PERSONALIZADO);
        taza.setCategoriaComercial(CategoriaProducto.TAZA);
        taza.setTecnicaDefault(TecnicaEstampado.SUBLIMACION);
        taza.setPrecioFijo(new BigDecimal("6000.00"));
        taza.setPrecio(6000.0);
        taza.setCostoFijo(new BigDecimal("2500.00"));
        taza.setTaza(true);
        taza.setPersonalizable(true);
        taza.setActivo(true);
        taza.setPublicado(true);
        taza = productoRepository.save(taza);

        MvcResult tarifasTazaRes = mockMvc.perform(get("/api/publico/tarifas")
                        .param("tecnica", "SUBLIMACION")
                        .param("categoriaProducto", "TAZA"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tarifasTaza = objectMapper.readTree(tarifasTazaRes.getResponse().getContentAsString());
        assertTrue(tarifasTaza.size() >= 1, "Debe existir al menos una tarifa SUBLIMACION para TAZA");
        long tarifaTazaId = tarifasTaza.get(0).get("id").asLong();

        TarifaEstampado tarifaTextil = tarifaRepository.findByActivoTrueAndTecnicaAndCategoriaProductoOrderByIdAsc(
                        TecnicaEstampado.SUBLIMACION, CategoriaProducto.TEXTIL)
                .stream()
                .findFirst()
                .orElseThrow();

        String bodyValido = """
                {
                  "items": [
                    {
                      "productoId": %d,
                      "tarifaEstampadoId": %d,
                      "tecnica": "SUBLIMACION",
                      "cantidad": 2
                    }
                  ]
                }
                """.formatted(taza.getId(), tarifaTazaId);

        String bodyDtf = """
                {
                  "items": [
                    {
                      "productoId": %d,
                      "tarifaEstampadoId": %d,
                      "tecnica": "DTF",
                      "cantidad": 1
                    }
                  ]
                }
                """.formatted(taza.getId(), tarifaTazaId);

        String bodyTarifaTextil = """
                {
                  "items": [
                    {
                      "productoId": %d,
                      "tarifaEstampadoId": %d,
                      "tecnica": "SUBLIMACION",
                      "cantidad": 1
                    }
                  ]
                }
                """.formatted(taza.getId(), tarifaTextil.getId());

        // ACT & ASSERT
        mockMvc.perform(post("/api/publico/carrito/cotizar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyValido))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].tecnicaAplicada").value("SUBLIMACION"));

        mockMvc.perform(post("/api/publico/carrito/cotizar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyDtf))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/publico/carrito/cotizar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyTarifaTextil))
                .andExpect(status().isBadRequest());
    }
}
