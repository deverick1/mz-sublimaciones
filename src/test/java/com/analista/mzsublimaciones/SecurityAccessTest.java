package com.analista.mzsublimaciones;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration security test suite for role-based endpoint access following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-04 of [SEG-01].
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "CA-01: Usuario anónimo recibe 401 en {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero"
    })
    @DisplayName("CA-01: Rechaza con 401 Unauthorized a usuarios no autenticados en APIs administrativas")
    void shouldReturnUnauthorized_whenUnauthenticatedUserRequestsAdminEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "CA-02: Rol EMPLEADO recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 200",
            "/api/pagos, 403",
            "/api/clientes, 403",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "EMPLEADO")
    @DisplayName("CA-02: Aplica matriz de autorización para el rol EMPLEADO")
    void shouldEnforceEmpleadoAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-03: Rol CAJERO recibe HTTP {1} en {0}")
    @CsvSource({
            "/api/pedidos, 200",
            "/api/pagos, 200",
            "/api/clientes, 200",
            "/api/insumos, 403",
            "/api/reportes/financiero, 403"
    })
    @WithMockUser(roles = "CAJERO")
    @DisplayName("CA-03: Aplica matriz de autorización para el rol CAJERO")
    void shouldEnforceCajeroAccessMatrix_whenEndpointIsRequested(String endpoint, int expectedStatus) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "CA-04: Rol ADMIN accede con 200 OK a {0}")
    @ValueSource(strings = {
            "/api/pedidos",
            "/api/pagos",
            "/api/clientes",
            "/api/insumos",
            "/api/reportes/financiero"
    })
    @WithMockUser(roles = "ADMIN")
    @DisplayName("CA-04: Permite acceso total (200 OK) al rol ADMIN en todas las APIs")
    void shouldAllowAccess_whenAdminRequestsAdminEndpoint(String endpoint) throws Exception {
        // ARRANGE
        var request = get(endpoint);

        // ACT
        ResultActions result = mockMvc.perform(request);

        // ASSERT
        result.andExpect(status().isOk());
    }
}
