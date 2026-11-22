package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.PackDigitalAdminRequest;
import com.analista.mzsublimaciones.Dto.PackDigitalAdminResponse;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.CatalogoProductoService;
import com.analista.mzsublimaciones.Service.PackDigitalAdminService;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.ObjectUploadResult;
import com.analista.mzsublimaciones.Storage.StorageVisibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * Unit test suite for {@link PackDigitalAdminService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-02, CA-03 and Business Rules RN-01, RN-04 of [M04].
 */
class PackDigitalAdminServiceTest {

    private ProductoRepository productoRepository;
    private ObjectStorageService objectStorageService;
    private CatalogoProductoService catalogoProductoService;
    private PackDigitalAdminService packDigitalAdminService;

    @BeforeEach
    void setUp() {
        productoRepository = mock(ProductoRepository.class);
        objectStorageService = mock(ObjectStorageService.class);
        catalogoProductoService = mock(CatalogoProductoService.class);
        packDigitalAdminService = new PackDigitalAdminService(
                productoRepository,
                objectStorageService,
                catalogoProductoService
        );
    }

    @Test
    @DisplayName("CA-02 / RN-04: Crea, edita y desactiva pack digital en BigDecimal conservando archivo en Storage")
    void shouldCreateUpdateAndSoftDeletePackPreservingStorageKey_whenValidAdminRequestsProvided() throws Exception {
        // ARRANGE
        Producto almacenado = new Producto();
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> {
            Producto p = invocation.getArgument(0);
            if (p.getId() == 0) {
                p.setId(12);
            }
            almacenado.setId(p.getId());
            almacenado.setNombre(p.getNombre());
            almacenado.setDescripcion(p.getDescripcion());
            almacenado.setTipo(p.getTipo());
            almacenado.setCategoriaComercial(p.getCategoriaComercial());
            almacenado.setTecnicaDefault(p.getTecnicaDefault());
            almacenado.setPrecioFijo(p.getPrecioFijo());
            almacenado.setCostoFijo(p.getCostoFijo());
            almacenado.setPublicado(p.isPublicado());
            almacenado.setActivo(p.isActivo());
            almacenado.setArchivoDigitalKey(p.getArchivoDigitalKey());
            return p;
        });
        when(productoRepository.findById(12)).thenAnswer(invocation -> Optional.of(almacenado));

        PackDigitalAdminRequest createReq = new PackDigitalAdminRequest(
                "Mega Pack Sublimación Escolar",
                "120 diseños editables en PNG y PDF",
                new BigDecimal("8500.00"),
                null,
                false
        );

        // ACT
        PackDigitalAdminResponse creado = packDigitalAdminService.crear(createReq);

        almacenado.setArchivoDigitalKey("private/packs-digitales/escolar.rar");
        PackDigitalAdminResponse actualizado = packDigitalAdminService.actualizar(
                12,
                new PackDigitalAdminRequest(
                        "Mega Pack Sublimación Escolar 2026",
                        "Actualizado",
                        new BigDecimal("9200.00"),
                        new BigDecimal("500.00"),
                        true
                )
        );

        packDigitalAdminService.desactivar(12);

        // ASSERT
        assertEquals(12, creado.id());
        assertEquals(new BigDecimal("8500.00"), creado.precioFijo());
        assertEquals(new BigDecimal("0.00"), creado.costoFijo());
        assertFalse(creado.publicado());
        assertFalse(creado.tieneArchivoDigital());

        assertTrue(actualizado.publicado());
        assertEquals(new BigDecimal("9200.00"), actualizado.precioFijo());
        assertEquals(new BigDecimal("500.00"), actualizado.costoFijo());

        assertFalse(almacenado.isActivo());
        assertFalse(almacenado.isPublicado());
        assertEquals("private/packs-digitales/escolar.rar", almacenado.getArchivoDigitalKey());
        assertEquals(TipoProducto.DIGITAL_PACK, almacenado.getTipo());
        assertEquals(CategoriaProducto.DIGITAL, almacenado.getCategoriaComercial());
        assertEquals(TecnicaEstampado.NONE, almacenado.getTecnicaDefault());
        assertTrue(almacenado.isDisenoListo());
        assertFalse(almacenado.isPersonalizable());
        assertFalse(almacenado.isBasico());
        assertFalse(almacenado.isTaza());
        assertEquals("Pack PDF", almacenado.getEtiqueta());
        verify(objectStorageService, never()).deleteIfExists(anyString());
    }

    @Test
    @DisplayName("CA-02: Bloquea con 409 Conflict al intentar publicar un pack sin archivo adjunto")
    void shouldRejectPublishWithoutDigitalFile_whenFileKeyIsMissing() {
        // ARRANGE
        PackDigitalAdminRequest reqSinArchivo = new PackDigitalAdminRequest(
                "Pack Sin Archivo",
                "Descripción",
                new BigDecimal("5000.00"),
                BigDecimal.ZERO,
                true
        );

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> packDigitalAdminService.crear(reqSinArchivo)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals("No se puede publicar un pack digital sin archivo adjunto", exception.getReason());
        verify(productoRepository, never()).save(any());
    }

    @ParameterizedTest(name = "CA-02: Validación \"{0}\" responde HTTP {1}")
    @MethodSource("invalidAdminPackOperationsProvider")
    @DisplayName("CA-02: Rechaza datos inválidos, IDs inexistentes o productos físicos con ResponseStatusException tipada")
    void shouldRejectInvalidPackRequest_whenValidationFails(
            String scenarioName,
            HttpStatus expectedStatus,
            String expectedMessage,
            Integer targetId,
            PackDigitalAdminRequest request
    ) {
        // ARRANGE
        Producto fisico = new Producto();
        fisico.setId(77);
        fisico.setTipo(TipoProducto.FISICO_LISO);
        fisico.setActivo(true);
        when(productoRepository.findById(77)).thenReturn(Optional.of(fisico));
        when(productoRepository.findById(999)).thenReturn(Optional.empty());

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> {
                    if (targetId == null) {
                        packDigitalAdminService.crear(request);
                    } else {
                        packDigitalAdminService.actualizar(targetId, request);
                    }
                }
        );

        assertNotNull(scenarioName);
        assertEquals(expectedStatus, exception.getStatusCode());
        assertEquals(expectedMessage, exception.getReason());
    }

    private static Stream<Arguments> invalidAdminPackOperationsProvider() {
        return Stream.of(
                Arguments.of("nombre vacío", HttpStatus.BAD_REQUEST,
                        "El nombre del pack digital es obligatorio", null,
                        new PackDigitalAdminRequest("   ", "desc", new BigDecimal("5000.00"), null, false)),
                Arguments.of("precio igual a cero", HttpStatus.BAD_REQUEST,
                        "El precio del pack digital debe ser mayor a cero", null,
                        new PackDigitalAdminRequest("Pack", "desc", BigDecimal.ZERO, null, false)),
                Arguments.of("costo fijo negativo", HttpStatus.BAD_REQUEST,
                        "El costo del pack digital no puede ser negativo", null,
                        new PackDigitalAdminRequest("Pack", "desc", new BigDecimal("5000.00"), new BigDecimal("-10.00"), false)),
                Arguments.of("pack inexistente", HttpStatus.NOT_FOUND,
                        "Pack digital no encontrado", 999,
                        new PackDigitalAdminRequest("Pack", "desc", new BigDecimal("5000.00"), null, false)),
                Arguments.of("producto físico no es DIGITAL_PACK", HttpStatus.NOT_FOUND,
                        "Pack digital no encontrado", 77,
                        new PackDigitalAdminRequest("Pack", "desc", new BigDecimal("5000.00"), null, false))
        );
    }

    @ParameterizedTest(name = "CA-03 / RN-01: Streaming {0} ({1}) sube íntegro a private/packs-digitales/")
    @CsvSource({
            "pack fiestas.rar, RAR4, application/vnd.rar, pack_fiestas.rar",
            "pack fuentes.rar, RAR5, application/vnd.rar, pack_fuentes.rar",
            "vectores 2026.zip, ZIP, application/zip, vectores_2026.zip",
            "moldes cajas.pdf, PDF, application/pdf, moldes_cajas.pdf",
            "pack vectores.7z, 7Z, application/x-7z-compressed, pack_vectores.7z",
            "plantillas sublimacion.tar.gz, GZ, application/gzip, plantillas_sublimacion.tar.gz"
    })
    @DisplayName("CA-03 / RN-01: Valida magic bytes por streaming (mark/reset), preserva bytes y limpia archivo previo")
    void shouldStreamValidPackToPrivateStorageAndDeletePrevious_whenFormatMatchesMagicBytes(
            String originalFilename,
            String format,
            String expectedMime,
            String expectedSanitizedName
    ) throws Exception {
        // ARRANGE
        Producto pack = new Producto();
        pack.setId(30);
        pack.setNombre("Mega Pack");
        pack.setTipo(TipoProducto.DIGITAL_PACK);
        pack.setCategoriaComercial(CategoriaProducto.DIGITAL);
        pack.setTecnicaDefault(TecnicaEstampado.NONE);
        pack.setPrecioFijo(new BigDecimal("8500.00"));
        pack.setArchivoDigitalKey("private/packs-digitales/anterior.rar");
        pack.setActivo(true);

        byte[] content = buildPackPayload(format);
        MockMultipartFile file = new MockMultipartFile("file", originalFilename, "application/octet-stream", content);
        String newKey = "private/packs-digitales/nuevo-" + expectedSanitizedName;
        AtomicReference<byte[]> streamedBytes = new AtomicReference<>();

        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(objectStorageService.upload(
                eq(StorageVisibility.PRIVATE),
                eq("packs-digitales"),
                eq(expectedSanitizedName),
                eq(expectedMime),
                any(InputStream.class),
                eq((long) content.length)
        )).thenAnswer(invocation -> {
            InputStream stream = invocation.getArgument(4);
            streamedBytes.set(stream.readAllBytes());
            return new ObjectUploadResult(newKey, expectedMime, content.length, null);
        });

        // ACT
        PackDigitalAdminResponse response = packDigitalAdminService.subirArchivo(30, file);

        // ASSERT
        assertEquals(newKey, response.archivoDigitalKey());
        assertEquals(expectedSanitizedName, response.archivoDigitalNombre());
        assertEquals(expectedMime, response.archivoDigitalContentType());
        assertEquals(content.length, response.archivoDigitalTamanoBytes());
        assertTrue(response.tieneArchivoDigital());
        assertArrayEquals(content, streamedBytes.get());
        verify(objectStorageService).deleteIfExists("private/packs-digitales/anterior.rar");
    }

    @ParameterizedTest(name = "CA-03: Rechaza defecto \"{0}\" sin invocar upload")
    @CsvSource({
            "VACIO, vacio.rar, El archivo del pack digital es obligatorio",
            "EXT_INVALIDA, malware.exe, 'Solo se admiten packs en formato .pdf, .zip, .rar, .7z o .gz/.tar.gz'",
            "RAR_FALSO, falso.rar, 'El archivo del pack debe ser un PDF, ZIP, RAR, 7Z o GZ válido'",
            "ZIP_FALSO, falso.zip, 'El archivo del pack debe ser un PDF, ZIP, RAR, 7Z o GZ válido'"
    })
    @DisplayName("CA-03: Rechaza archivo vacío, extensión no permitida o magic bytes falsificados")
    void shouldRejectInvalidFileExtensionOrMagicBytesWithoutUploading_whenFileIsFake(
            String defect,
            String filename,
            String expectedMessage
    ) throws Exception {
        // ARRANGE
        Producto pack = new Producto();
        pack.setId(30);
        pack.setTipo(TipoProducto.DIGITAL_PACK);
        pack.setActivo(true);
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        byte[] content = switch (defect) {
            case "VACIO" -> new byte[0];
            case "EXT_INVALIDA" -> "MZ executable".getBytes(StandardCharsets.UTF_8);
            case "RAR_FALSO", "ZIP_FALSO" -> "esto no es un archivo comprimido".getBytes(StandardCharsets.UTF_8);
            default -> throw new IllegalArgumentException(defect);
        };
        MockMultipartFile file = new MockMultipartFile("file", filename, "application/octet-stream", content);

        // ACT & ASSERT
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> packDigitalAdminService.subirArchivo(30, file)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(expectedMessage, exception.getReason());
        verify(objectStorageService, never()).upload(any(), any(), any(), any(), any(), anyLong());
    }

    private byte[] buildPackPayload(String format) {
        return switch (format) {
            case "RAR4" -> new byte[]{0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00, 0x4D, 0x5A};
            case "RAR5" -> new byte[]{0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00, 0x10};
            case "ZIP" -> new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00};
            case "PDF" -> "%PDF-1.7 pack imprimible".getBytes(StandardCharsets.UTF_8);
            case "7Z" -> new byte[]{0x37, 0x7A, (byte) 0xBC, (byte) 0xAF, 0x27, 0x1C, 0x00, 0x04};
            case "GZ" -> new byte[]{0x1F, (byte) 0x8B, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00};
            default -> throw new IllegalArgumentException(format);
        };
    }
}
