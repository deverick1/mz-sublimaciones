package com.analista.mzsublimaciones;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedUserCannotAccessAdminApis() throws Exception {
        mockMvc.perform(get("/api/pedidos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/pagos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/clientes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/insumos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reportes/financiero")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "EMPLEADO")
    void empleadoCanAccessPedidosButNotPagosOrInsumos() throws Exception {
        mockMvc.perform(get("/api/pedidos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/pagos")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/clientes")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/insumos")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reportes/financiero")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CAJERO")
    void cajeroCanAccessPedidosPagosClientesButNotInsumos() throws Exception {
        mockMvc.perform(get("/api/pedidos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/pagos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/clientes")).andExpect(status().isOk());
        mockMvc.perform(get("/api/insumos")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reportes/financiero")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanAccessAllApis() throws Exception {
        mockMvc.perform(get("/api/pedidos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/pagos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/clientes")).andExpect(status().isOk());
        mockMvc.perform(get("/api/insumos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/reportes/financiero")).andExpect(status().isOk());
    }
}
