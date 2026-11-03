package com.analista.mzsublimaciones;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ViewRenderingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testRenderAllViews() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/catalogo-personalizado")).andExpect(status().isOk());
        mockMvc.perform(get("/catalogo-general")).andExpect(status().isOk());
        mockMvc.perform(get("/carrito")).andExpect(status().isOk());
        mockMvc.perform(get("/editor")).andExpect(status().isOk());
        mockMvc.perform(get("/perfil")).andExpect(status().isOk());
        mockMvc.perform(get("/admin")).andExpect(status().isOk());
    }
}

