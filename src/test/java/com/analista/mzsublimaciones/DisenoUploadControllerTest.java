package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.DisenoUploadController;
import com.analista.mzsublimaciones.Dto.DisenoClienteUploadResponse;
import com.analista.mzsublimaciones.Dto.DisenoDobleCaraResponse;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Service.DisenoClienteService;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.nio.file.NoSuchFileException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit test suite for {@link DisenoUploadController} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-03 of [WEB-03] and CA-05/CA-06 of [M03].
 */
class DisenoUploadControllerTest {

    private DisenoStorage storage;
    private DisenoUploadController controller;

    @BeforeEach
    void setUp() {
        storage = mock(DisenoStorage.class);
        controller = new DisenoUploadController(storage);
    }

    @Test
    @DisplayName("CA-03: Obtener diseño por clave devuelve los bytes y Content-Type PNG cuando existe")
    void shouldReturnOkWithBytesAndPngContentType_whenDesignExists() throws IOException {
        // ARRANGE
        byte[] contenido = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        when(storage.leer("abc-123.png")).thenReturn(contenido);

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("abc-123.png");

        // ASSERT
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.IMAGE_PNG, response.getHeaders().getContentType());
        assertArrayEquals(contenido, response.getBody());
        verify(storage).leer("abc-123.png");
    }

    @Test
    @DisplayName("CA-03: Obtener diseño devuelve 404 Not Found cuando el archivo no existe")
    void shouldReturnNotFound_whenDesignFileDoesNotExist() throws IOException {
        // ARRANGE
        when(storage.leer("inexistente.jpg")).thenThrow(new NoSuchFileException("inexistente.jpg"));

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("inexistente.jpg");

        // ASSERT
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verify(storage).leer("inexistente.jpg");
    }

    @Test
    @DisplayName("CA-03: Obtener diseño devuelve 400 Bad Request cuando la clave de almacenamiento es inválida")
    void shouldReturnBadRequest_whenStorageKeyIsInvalid() throws IOException {
        // ARRANGE
        when(storage.leer("../hack.png")).thenThrow(new IllegalArgumentException("Clave inválida"));

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno("../hack.png");

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(storage).leer("../hack.png");
    }

    @Test
    @DisplayName("M03-CA05: POST /api/publico/disenos/upload persiste con cara en ObjectStorage privado")
    void shouldUploadDesignWithFaceToPrivateStorage_whenPostUploadIsCalled() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        MockMultipartFile file = new MockMultipartFile("file", "frente.png", "image/png", new byte[]{1, 2, 3});
        DisenoClienteUploadResponse uploadResponse = new DisenoClienteUploadResponse(
                "private/disenos-clientes/frente-uuid.png",
                "private/disenos-clientes/frente-uuid.png",
                CaraDiseno.FRENTE,
                "frente.png",
                "frente.png",
                "image/png",
                3L
        );
        when(disenoClienteService.parsearCara("FRENTE")).thenReturn(CaraDiseno.FRENTE);
        when(disenoClienteService.subirDiseno(any(), eq(CaraDiseno.FRENTE))).thenReturn(uploadResponse);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new DisenoUploadController(disenoClienteService)).build();

        // ACT
        ResultActions result = mockMvc.perform(multipart("/api/publico/disenos/upload")
                .file(file)
                .param("cara", "FRENTE"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.storageKey").value("private/disenos-clientes/frente-uuid.png"))
                .andExpect(jsonPath("$.clave").value("private/disenos-clientes/frente-uuid.png"))
                .andExpect(jsonPath("$.cara").value("FRENTE"))
                .andExpect(jsonPath("$.nombreOriginal").value("frente.png"));
    }

    @Test
    @DisplayName("M03-CA05: POST /api/publico/disenos/upload-doble-cara sube FRENTE y ESPALDA juntos")
    void shouldUploadDoubleFaceDesign_whenPostUploadDobleCaraIsCalled() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        MockMultipartFile frente = new MockMultipartFile("frente", "frente.png", "image/png", new byte[]{1, 2, 3});
        MockMultipartFile espalda = new MockMultipartFile("espalda", "espalda.jpg", "image/jpeg", new byte[]{4, 5, 6});
        DisenoDobleCaraResponse dobleResponse = new DisenoDobleCaraResponse(
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/f.png", "private/disenos-clientes/f.png",
                        CaraDiseno.FRENTE, "frente.png", "frente.png", "image/png", 3L),
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/e.jpg", "private/disenos-clientes/e.jpg",
                        CaraDiseno.ESPALDA, "espalda.jpg", "espalda.jpg", "image/jpeg", 3L)
        );
        when(disenoClienteService.subirDisenoDobleCara(any(), any())).thenReturn(dobleResponse);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new DisenoUploadController(disenoClienteService)).build();

        // ACT
        ResultActions result = mockMvc.perform(multipart("/api/publico/disenos/upload-doble-cara")
                .file(frente)
                .file(espalda));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.frente.cara").value("FRENTE"))
                .andExpect(jsonPath("$.frente.storageKey").value("private/disenos-clientes/f.png"))
                .andExpect(jsonPath("$.espalda.cara").value("ESPALDA"))
                .andExpect(jsonPath("$.espalda.storageKey").value("private/disenos-clientes/e.jpg"));
    }

    @Test
    @DisplayName("M03-CA06: Bloquea con 403 Forbidden la lectura de claves private/ desde el endpoint público")
    void shouldReturnForbidden_whenPublicEndpointRequestsPrivatePrefixKey() throws IOException {
        // ARRANGE
        String privateKey = "private/disenos-clientes/secret.png";

        // ACT
        ResponseEntity<byte[]> response = controller.obtenerDiseno(privateKey);

        // ASSERT
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(storage, never()).leer(privateKey);
    }
}
