package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.DisenoClienteUploadResponse;
import com.analista.mzsublimaciones.Dto.DisenoDobleCaraResponse;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Service.DisenoClienteService;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link DisenoClienteService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-05, CA-06 and Business Rules RN-04, RN-05 of [M03].
 */
class DisenoClienteServiceTest {

    private ObjectStorageService objectStorageService;
    private DisenoClienteService disenoClienteService;

    @BeforeEach
    void setUp() {
        objectStorageService = mock(ObjectStorageService.class);
        disenoClienteService = new DisenoClienteService(objectStorageService);
    }

    @ParameterizedTest(name = "CA-05: Formato {0} ({1}) con cara {2} sube a private/disenos-clientes/")
    @CsvSource(nullValues = "NULL", value = {
            "frente logo.png, png, FRENTE, FRENTE, image/png, frente_logo.png",
            "dorso final.jpg, jpg, ESPALDA, ESPALDA, image/jpeg, dorso_final.jpg",
            "vector arte.pdf, pdf, NULL, UNICA, application/pdf, vector_arte.pdf"
    })
    @DisplayName("CA-05 / RN-05: Valida PNG, JPEG y PDF y almacena en ObjectStorageService privado bajo disenos-clientes")
    void shouldUploadDesignToPrivateDisenosClientesFolder_whenFormatAndCaraAreValid(
            String originalFilename,
            String format,
            CaraDiseno inputCara,
            CaraDiseno expectedCara,
            String expectedContentType,
            String expectedSanitizedName
    ) throws Exception {
        // ARRANGE
        byte[] content = generarBytesValidos(format);
        MockMultipartFile file = new MockMultipartFile("file", originalFilename, expectedContentType, content);
        String expectedKey = "private/disenos-clientes/uuid-123." + ("jpg".equals(format) ? "jpg" : format);
        when(objectStorageService.upload(
                eq(StorageVisibility.PRIVATE),
                eq("disenos-clientes"),
                anyString(),
                eq(expectedContentType),
                any(InputStream.class),
                eq((long) content.length)
        )).thenReturn(new ObjectUploadResult(expectedKey, expectedContentType, content.length, null));

        // ACT
        DisenoClienteUploadResponse response = disenoClienteService.subirDiseno(file, inputCara);

        // ASSERT
        assertNotNull(response);
        assertEquals(expectedKey, response.storageKey());
        assertEquals(expectedKey, response.clave());
        assertEquals(expectedCara, response.cara());
        assertEquals(expectedSanitizedName, response.nombreOriginal());
        assertEquals(expectedSanitizedName, response.nombre());
        assertEquals(expectedContentType, response.contentType());
        assertTrue(response.storageKey().startsWith("private/disenos-clientes/"));
        verify(objectStorageService).upload(
                eq(StorageVisibility.PRIVATE),
                eq("disenos-clientes"),
                eq(expectedSanitizedName),
                eq(expectedContentType),
                any(InputStream.class),
                eq((long) content.length)
        );
    }

    @Test
    @DisplayName("CA-05 / RN-04: Sube diseño doble cara (FRENTE + ESPALDA) para Frente + espalda")
    void shouldUploadBothFacesAtomically_whenDoubleFaceFilesAreValid() throws Exception {
        // ARRANGE
        byte[] png = generarBytesValidos("png");
        byte[] pdf = generarBytesValidos("pdf");
        MockMultipartFile frente = new MockMultipartFile("frente", "frente.png", "image/png", png);
        MockMultipartFile espalda = new MockMultipartFile("espalda", "espalda.pdf", "application/pdf", pdf);

        when(objectStorageService.upload(
                eq(StorageVisibility.PRIVATE),
                eq("disenos-clientes"),
                eq("frente.png"),
                eq("image/png"),
                any(InputStream.class),
                eq((long) png.length)
        )).thenReturn(new ObjectUploadResult("private/disenos-clientes/frente-1.png", "image/png", png.length, null));

        when(objectStorageService.upload(
                eq(StorageVisibility.PRIVATE),
                eq("disenos-clientes"),
                eq("espalda.pdf"),
                eq("application/pdf"),
                any(InputStream.class),
                eq((long) pdf.length)
        )).thenReturn(new ObjectUploadResult("private/disenos-clientes/espalda-2.pdf", "application/pdf", pdf.length, null));

        // ACT
        DisenoDobleCaraResponse response = disenoClienteService.subirDisenoDobleCara(frente, espalda);

        // ASSERT
        assertNotNull(response);
        assertEquals(CaraDiseno.FRENTE, response.frente().cara());
        assertEquals("private/disenos-clientes/frente-1.png", response.frente().storageKey());
        assertEquals(CaraDiseno.ESPALDA, response.espalda().cara());
        assertEquals("private/disenos-clientes/espalda-2.pdf", response.espalda().storageKey());
    }

    @Test
    @DisplayName("CA-05: Limpia el archivo FRENTE recién subido si falla la validación de ESPALDA")
    void shouldDeleteFrontFileFromStorage_whenBackFileUploadFailsInDoubleFace() throws Exception {
        // ARRANGE
        byte[] png = generarBytesValidos("png");
        MockMultipartFile frenteValido = new MockMultipartFile("frente", "frente.png", "image/png", png);
        MockMultipartFile espaldaFalsa = new MockMultipartFile("espalda", "espalda.pdf", "application/pdf", "NO_PDF".getBytes());

        when(objectStorageService.upload(
                eq(StorageVisibility.PRIVATE),
                eq("disenos-clientes"),
                anyString(),
                eq("image/png"),
                any(InputStream.class),
                anyLong()
        )).thenReturn(new ObjectUploadResult("private/disenos-clientes/frente-huerfano.png", "image/png", png.length, null));

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> disenoClienteService.subirDisenoDobleCara(frenteValido, espaldaFalsa)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(objectStorageService).deleteIfExists("private/disenos-clientes/frente-huerfano.png");
    }

    @ParameterizedTest(name = "CA-05: Rechaza defecto \"{0}\" sin invocar almacenamiento")
    @ValueSource(strings = {"VACIO", "MAYOR_10MB", "PNG_FALSO", "PDF_FALSO"})
    @DisplayName("CA-05: Rechaza archivos vacíos, mayores a 10 MB o con firma binaria falsa")
    void shouldRejectInvalidFileAndNeverCallStorage_whenInputIsInvalid(String defectType) throws Exception {
        // ARRANGE
        MockMultipartFile badFile = switch (defectType) {
            case "VACIO" -> new MockMultipartFile("file", "vacio.png", "image/png", new byte[0]);
            case "MAYOR_10MB" -> new MockMultipartFile("file", "pesado.pdf", "application/pdf", new byte[(10 * 1024 * 1024) + 1]);
            case "PNG_FALSO" -> new MockMultipartFile("file", "fake.png", "image/png", "not-png".getBytes());
            case "PDF_FALSO" -> new MockMultipartFile("file", "fake.pdf", "application/pdf", "not-pdf".getBytes());
            default -> throw new IllegalArgumentException(defectType);
        };

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> disenoClienteService.subirDiseno(badFile, CaraDiseno.UNICA)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(objectStorageService, never()).upload(any(), any(), any(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("CA-05: Rechaza valor inválido en parámetro cara al parsear")
    void shouldRejectInvalidCaraValue_whenCaraIsUnsupported() {
        // ARRANGE
        String caraInvalida = "LATERAL";

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> disenoClienteService.parsearCara(caraInvalida)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("La cara del diseño debe ser UNICA, FRENTE o ESPALDA", exception.getReason());
    }

    @ParameterizedTest(name = "CA-06: Rechaza clave inválida o ajena a disenos-clientes: \"{0}\"")
    @ValueSource(strings = {
            "",
            "public/portadas/a.png",
            "private/packs-digitales/pack.rar",
            "private/disenos-clientes/../packs-digitales/pack.rar"
    })
    @DisplayName("CA-06: Bloquea claves privadas fuera de private/disenos-clientes/ o con traversal")
    void shouldRejectUnauthorizedOrInvalidPrivateStorageKey_whenOpeningWorkshopStream(String key) throws Exception {
        // ARRANGE — clave de entrada provista por ValueSource

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> disenoClienteService.abrirStreamPrivado(key)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Clave de diseño privado inválida", exception.getReason());
        verify(objectStorageService, never()).openStream(anyString());
    }

    @Test
    @DisplayName("CA-06: Abre stream privado de diseño válido para taller desde ObjectStorageService")
    void shouldOpenPrivateDesignStream_whenStorageKeyBelongsToDisenosClientes() throws Exception {
        // ARRANGE
        String key = "private/disenos-clientes/ok.png";
        StoredObject storedObject = new StoredObject(key, "image/png", 4L, new ByteArrayInputStream(new byte[]{1, 2, 3, 4}));
        when(objectStorageService.openStream(key)).thenReturn(storedObject);

        // ACT
        StoredObject result = disenoClienteService.abrirStreamPrivado(key);

        // ASSERT
        assertSame(storedObject, result);
        verify(objectStorageService).openStream(key);
    }

    private byte[] generarBytesValidos(String format) throws Exception {
        if ("pdf".equals(format)) {
            return "%PDF-1.7 vector content".getBytes();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }
}
