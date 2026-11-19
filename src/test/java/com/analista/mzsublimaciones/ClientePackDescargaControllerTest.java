package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.ClientePackDescargaController;
import com.analista.mzsublimaciones.Dto.ClienteDescargaDto;
import com.analista.mzsublimaciones.Service.PackDigitalDescargaService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit controller test suite for {@link ClientePackDescargaController} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-04, CA-06 and Business Rules RN-01, RN-06 of [M04].
 */
class ClientePackDescargaControllerTest {

    @Test
    @DisplayName("CA-04 / RN-01: GET /cliente/packs/descargar/{id} transmite streaming con headers de seguridad")
    void shouldStreamPackWithSecurityHeaders_whenDownloadRequested() throws Exception {
        // ARRANGE
        PackDigitalDescargaService descargaService = mock(PackDigitalDescargaService.class);
        byte[] rarPayload = new byte[]{0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00, 0x11, 0x22};
        StoredObject storedObject = new StoredObject(
                "private/packs-digitales/escolar.rar",
                "application/vnd.rar",
                rarPayload.length,
                new ByteArrayInputStream(rarPayload)
        );
        PackDigitalDescargaService.DescargaPackPreparada preparada = new PackDigitalDescargaService.DescargaPackPreparada(
                storedObject,
                "escolar.rar",
                "application/vnd.rar",
                rarPayload.length
        );

        when(descargaService.prepararDescargaSegura(55, "ana@correo.com")).thenReturn(preparada);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ClientePackDescargaController(descargaService)).build();
        var auth = new UsernamePasswordAuthenticationToken("ana@correo.com", null, List.of());

        // ACT
        MvcResult asyncResult = mockMvc.perform(get("/cliente/packs/descargar/55").principal(auth))
                .andExpect(request().asyncStarted())
                .andReturn();
        ResultActions result = mockMvc.perform(asyncDispatch(asyncResult));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("escolar.rar")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType("application/vnd.rar"))
                .andExpect(content().bytes(rarPayload));
    }

    @Test
    @DisplayName("CA-06 / RN-06: GET /api/cliente/descargas retorna Mis Descargas sin archivoDigitalKey ni costoFijo")
    void shouldReturnMyDownloadsWithoutStorageKeyOrCost_whenAuthenticated() throws Exception {
        // ARRANGE
        PackDigitalDescargaService descargaService = mock(PackDigitalDescargaService.class);
        ClienteDescargaDto dto = new ClienteDescargaDto(
                55,
                500,
                30,
                "Mega Pack Escolar",
                "/storage/public/portadas/escolar.png",
                "escolar.rar",
                1048576L,
                "pagado_disponible",
                new BigDecimal("8500.00"),
                new BigDecimal("0.00"),
                true,
                "/cliente/packs/descargar/55",
                1
        );

        when(descargaService.listarDescargasCliente("ana@correo.com")).thenReturn(List.of(dto));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ClientePackDescargaController(descargaService)).build();
        var auth = new UsernamePasswordAuthenticationToken("ana@correo.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(get("/api/cliente/descargas").principal(auth));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].detalleId").value(55))
                .andExpect(jsonPath("$[0].nombrePack").value("Mega Pack Escolar"))
                .andExpect(jsonPath("$[0].descargaHabilitada").value(true))
                .andExpect(jsonPath("$[0].descargaUrl").value("/cliente/packs/descargar/55"))
                .andExpect(content().string(not(containsString("archivoDigitalKey"))))
                .andExpect(content().string(not(containsString("costoFijo"))));
    }
}
