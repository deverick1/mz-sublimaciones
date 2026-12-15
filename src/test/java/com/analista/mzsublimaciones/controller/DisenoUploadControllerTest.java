package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.response.DisenoClienteUploadResponse;
import com.analista.mzsublimaciones.dto.response.DisenoDobleCaraResponse;
import com.analista.mzsublimaciones.model.CaraDiseno;
import com.analista.mzsublimaciones.service.DisenoClienteService;
import com.analista.mzsublimaciones.service.DisenoStorage;
import com.analista.mzsublimaciones.service.JwtService;
import com.analista.mzsublimaciones.dto.response.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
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

    @Test
    @DisplayName("Preview privado: subir mockup-*.png emite previewUrl con token JWT y diseño común lo omite")
    void shouldReturnPreviewUrlOnlyForMockupImage_whenUploadingWithJwtService() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);

        MockMultipartFile mockupFile = new MockMultipartFile("file", "mockup-frente.png", "image/png", new byte[]{1, 2, 3});
        MockMultipartFile normalFile = new MockMultipartFile("file", "arte-frente.png", "image/png", new byte[]{1, 2, 3});

        when(disenoClienteService.parsearCara("FRENTE")).thenReturn(CaraDiseno.FRENTE);
        when(disenoClienteService.subirDiseno(eq(mockupFile), eq(CaraDiseno.FRENTE))).thenReturn(
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/mockup-1.png",
                        "private/disenos-clientes/mockup-1.png",
                        CaraDiseno.FRENTE,
                        "mockup-frente.png",
                        "mockup-frente.png",
                        "image/png",
                        3L
                ));
        when(disenoClienteService.subirDiseno(eq(normalFile), eq(CaraDiseno.FRENTE))).thenReturn(
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/arte-1.png",
                        "private/disenos-clientes/arte-1.png",
                        CaraDiseno.FRENTE,
                        "arte-frente.png",
                        "arte-frente.png",
                        "image/png",
                        3L
                ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new DisenoUploadController(storage, null, disenoClienteService, jwtService)
        ).build();

        // ACT
        ResultActions mockupRes = mockMvc.perform(multipart("/api/publico/disenos/upload")
                .file(mockupFile)
                .param("cara", "FRENTE"));
        ResultActions normalRes = mockMvc.perform(multipart("/api/publico/disenos/upload")
                .file(normalFile)
                .param("cara", "FRENTE"));

        // ASSERT
        mockupRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.previewUrl").value(containsString("/api/publico/disenos/preview?storageKey=")))
                .andExpect(jsonPath("$.previewUrl").value(containsString("&token=")));
        normalRes.andExpect(status().isOk())
                .andExpect(jsonPath("$.previewUrl").doesNotExist());
    }

    @Test
    @DisplayName("Preview privado: GET /preview entrega PNG con token válido, rechaza 403 token inválido y 415 si no es imagen")
    void shouldStreamImageWithSecurityHeadersAndRejectInvalidTokenOrNonImage_whenPreviewRequested() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);

        String pngKey = "private/disenos-clientes/mockup-frente.png";
        String pdfKey = "private/disenos-clientes/doc.pdf";
        String validToken = jwtService.generarTokenPreview(pngKey);
        String validPdfToken = jwtService.generarTokenPreview(pdfKey);
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        AtomicBoolean pdfClosed = new AtomicBoolean(false);

        when(disenoClienteService.abrirStreamPrivado(pngKey))
                .thenReturn(new StoredObject(pngKey, "image/png", pngBytes.length, new ByteArrayInputStream(pngBytes)));
        when(disenoClienteService.abrirStreamPrivado(pdfKey))
                .thenReturn(new StoredObject(pdfKey, "application/pdf", 4L, new ByteArrayInputStream(new byte[]{1, 2, 3, 4}) {
                    @Override
                    public void close() throws IOException {
                        pdfClosed.set(true);
                        super.close();
                    }
                }));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new DisenoUploadController(storage, null, disenoClienteService, jwtService)
        ).build();

        // ACT
        MvcResult asyncInit = mockMvc.perform(get("/api/publico/disenos/preview")
                        .param("storageKey", pngKey)
                        .param("token", validToken))
                .andExpect(request().asyncStarted())
                .andReturn();
        ResultActions okRes = mockMvc.perform(asyncDispatch(asyncInit));
        ResultActions forbiddenRes = mockMvc.perform(get("/api/publico/disenos/preview")
                .param("storageKey", pngKey)
                .param("token", "token-invalido"));
        ResultActions unsupportedRes = mockMvc.perform(get("/api/publico/disenos/preview")
                .param("storageKey", pdfKey)
                .param("token", validPdfToken));

        // ASSERT
        okRes.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(pngBytes));

        forbiddenRes.andExpect(status().isForbidden());
        unsupportedRes.andExpect(status().isUnsupportedMediaType());
        assertTrue(pdfClosed.get(), "Debe cerrar el StoredObject cuando el tipo MIME no es imagen");
    }

    @ParameterizedTest(name = "Upload imagen editable ({0}, {1}) emite disenoUrl firmada y omite previewUrl")
    @CsvSource({
            "arte-frente.png, image/png, private/disenos-clientes/arte-png-1.png",
            "foto-cliente.jpg, image/jpeg, private/disenos-clientes/foto-jpg-1.jpg"
    })
    @DisplayName("Edición desde carrito: POST /upload emite disenoUrl firmada para imágenes originales y omite previewUrl")
    void shouldReturnSignedDisenoUrlWithoutPreviewUrl_whenUploadingNonMockupImage(
            String fileName,
            String contentType,
            String storageKey
    ) throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);

        MockMultipartFile imageFile = new MockMultipartFile("file", fileName, contentType, new byte[]{1, 2, 3});
        when(disenoClienteService.parsearCara("FRENTE")).thenReturn(CaraDiseno.FRENTE);
        when(disenoClienteService.subirDiseno(eq(imageFile), eq(CaraDiseno.FRENTE))).thenReturn(
                new DisenoClienteUploadResponse(
                        storageKey,
                        storageKey,
                        CaraDiseno.FRENTE,
                        fileName,
                        fileName,
                        contentType,
                        3L
                ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new DisenoUploadController(storage, null, disenoClienteService, jwtService)
        ).build();

        // ACT
        ResultActions result = mockMvc.perform(multipart("/api/publico/disenos/upload")
                .file(imageFile)
                .param("cara", "FRENTE"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.storageKey").value(storageKey))
                .andExpect(jsonPath("$.disenoUrl").value(containsString("/api/publico/disenos/preview?storageKey=")))
                .andExpect(jsonPath("$.disenoUrl").value(containsString("&token=")))
                .andExpect(jsonPath("$.previewUrl").doesNotExist());
    }

    @Test
    @DisplayName("Edición desde carrito: POST /upload omite disenoUrl y previewUrl cuando el archivo es PDF")
    void shouldOmitDisenoUrlAndPreviewUrl_whenUploadingPdfDocument() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);

        MockMultipartFile pdfFile = new MockMultipartFile("file", "vector.pdf", "application/pdf", new byte[]{0x25, 0x50, 0x44, 0x46});
        when(disenoClienteService.parsearCara("UNICA")).thenReturn(CaraDiseno.UNICA);
        when(disenoClienteService.subirDiseno(eq(pdfFile), eq(CaraDiseno.UNICA))).thenReturn(
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/vector-1.pdf",
                        "private/disenos-clientes/vector-1.pdf",
                        CaraDiseno.UNICA,
                        "vector.pdf",
                        "vector.pdf",
                        "application/pdf",
                        4L
                ));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new DisenoUploadController(storage, null, disenoClienteService, jwtService)
        ).build();

        // ACT
        ResultActions result = mockMvc.perform(multipart("/api/publico/disenos/upload")
                .file(pdfFile)
                .param("cara", "UNICA"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.disenoUrl").doesNotExist())
                .andExpect(jsonPath("$.previewUrl").doesNotExist());
    }

    @Test
    @DisplayName("Edición desde carrito: POST /upload-doble-cara emite disenoUrl firmada para FRENTE y ESPALDA cuando son imágenes")
    void shouldReturnSignedDisenoUrlsForBothFaces_whenUploadingDoubleFaceImagesWithJwtService() throws Exception {
        // ARRANGE
        DisenoClienteService disenoClienteService = mock(DisenoClienteService.class);
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "MzSublimacionesPreviewTestSecretKeyMin32Bytes2026!");
        ReflectionTestUtils.setField(jwtService, "expirationMs", 86400000L);

        MockMultipartFile frente = new MockMultipartFile("frente", "frente.png", "image/png", new byte[]{1, 2, 3});
        MockMultipartFile espalda = new MockMultipartFile("espalda", "espalda.jpg", "image/jpeg", new byte[]{4, 5, 6});
        DisenoDobleCaraResponse dobleResponse = new DisenoDobleCaraResponse(
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/frente-1.png", "private/disenos-clientes/frente-1.png",
                        CaraDiseno.FRENTE, "frente.png", "frente.png", "image/png", 3L),
                new DisenoClienteUploadResponse(
                        "private/disenos-clientes/espalda-1.jpg", "private/disenos-clientes/espalda-1.jpg",
                        CaraDiseno.ESPALDA, "espalda.jpg", "espalda.jpg", "image/jpeg", 3L)
        );
        when(disenoClienteService.subirDisenoDobleCara(any(), any())).thenReturn(dobleResponse);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new DisenoUploadController(storage, null, disenoClienteService, jwtService)
        ).build();

        // ACT
        ResultActions result = mockMvc.perform(multipart("/api/publico/disenos/upload-doble-cara")
                .file(frente)
                .file(espalda));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.frente.storageKey").value("private/disenos-clientes/frente-1.png"))
                .andExpect(jsonPath("$.frente.disenoUrl").value(containsString("/api/publico/disenos/preview?storageKey=")))
                .andExpect(jsonPath("$.frente.disenoUrl").value(containsString("&token=")))
                .andExpect(jsonPath("$.espalda.storageKey").value("private/disenos-clientes/espalda-1.jpg"))
                .andExpect(jsonPath("$.espalda.disenoUrl").value(containsString("/api/publico/disenos/preview?storageKey=")))
                .andExpect(jsonPath("$.espalda.disenoUrl").value(containsString("&token=")));
    }
}
