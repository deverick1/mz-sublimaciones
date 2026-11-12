package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test suite verifying Thymeleaf view rendering following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-05 of [SEG-01] / [RNF-01].
 */
@SpringBootTest
@AutoConfigureMockMvc
class ViewRenderingTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "CA-05: Ruta {0} responde HTTP 200 OK")
    @ValueSource(strings = {
            "/",
            "/catalogo-personalizado",
            "/catalogo-general",
            "/carrito",
            "/editor",
            "/perfil",
            "/admin"
    })
    @DisplayName("CA-05: Renderiza correctamente todas las vistas públicas y administrativas")
    void shouldRenderViewWithOkStatus_whenRouteIsRequested(String route) throws Exception {
        // ARRANGE
        var request = get(route);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }
}
