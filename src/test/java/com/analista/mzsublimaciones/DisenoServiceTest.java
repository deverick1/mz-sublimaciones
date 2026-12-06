package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Repository.PedidoItemDisenoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link DisenoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01, CA-02, CA-04 and Business Rule RN-01 of [WEB-03].
 */
class DisenoServiceTest {

    private PedidoItemDisenoRepository repository;
    private PedidoRepository pedidoRepository;
    private DisenoStorage storage;
    private DisenoService service;

    @BeforeEach
    void setUp() {
        repository = mock(PedidoItemDisenoRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        storage = mock(DisenoStorage.class);
        service = new DisenoService(repository, pedidoRepository, storage);
    }

    @Test
    @DisplayName("CA-01: Valida imagen PNG real, sanitiza el nombre y la guarda en almacenamiento externo")
    void shouldSaveValidatedPngAndSanitizeFilename_whenPngIsValid() throws Exception {
        // ARRANGE
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", buffer);
        byte[] png = buffer.toByteArray();
        MockMultipartFile archivo = new MockMultipartFile("disenos", "arte final.png", "image/png", png);
        when(storage.guardar(png, ".png")).thenReturn("uuid.png");
        when(repository.save(any(PedidoItemDiseno.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DisenoService.ArchivoValidado validado = service.validarArchivos(List.of(archivo)).get(0);
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setNombreArchivo(validado.nombreArchivo());
        diseno.setTipoContenido(validado.tipoContenido());

        // ACT
        service.guardarDiseno(diseno, validado);

        // ASSERT
        assertEquals("uuid.png", diseno.getClaveAlmacenamiento());
        assertEquals("arte_final.png", diseno.getNombreArchivo());
        assertEquals("image/png", diseno.getTipoContenido());
        assertTrue(diseno.isDisponible());
        verify(storage).guardar(png, ".png");
    }

    @Test
    @DisplayName("CA-02: Admite y guarda archivo PDF con encabezado mágico válido")
    void shouldSavePdfDesign_whenMagicHeaderIsValid() throws Exception {
        // ARRANGE
        byte[] pdfBytes = "%PDF-1.4 header and vector data".getBytes();
        MockMultipartFile archivoPdf = new MockMultipartFile("disenos", "vector_logo.pdf", "application/pdf", pdfBytes);
        when(storage.guardar(pdfBytes, ".pdf")).thenReturn("uuid-logo.pdf");

        // ACT
        DisenoService.DisenoSubido subido = service.subirDisenoPublico(archivoPdf);

        // ASSERT
        assertEquals("uuid-logo.pdf", subido.clave());
        assertEquals("vector_logo.pdf", subido.nombreArchivo());
        verify(storage).guardar(pdfBytes, ".pdf");
    }

    @ParameterizedTest(name = "RN-01: Archivo falso {0} ({1}) es rechazado con HTTP 400")
    @CsvSource({
            "payload.png, image/png, not an image",
            "falso.pdf, application/pdf, esto no es pdf"
    })
    @DisplayName("RN-01: Rechaza con HTTP 400 Bad Request archivos sin firma binaria PNG, JPEG o PDF válida")
    void shouldRejectFileWithBadRequest_whenContentIsNotValidImageOrPdf(
            String filename,
            String mimeType,
            String payload
    ) throws Exception {
        // ARRANGE
        MockMultipartFile archivoFalso = new MockMultipartFile("disenos", filename, mimeType, payload.getBytes());

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.subirDisenoPublico(archivoFalso));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Los diseños deben ser archivos PNG, JPEG o PDF válidos.", ex.getReason());
        verify(storage, never()).guardar(any(), any());
    }

    @Test
    @DisplayName("CA-04: Elimina archivos físicos vencidos conservando metadata con disponible en falso")
    void shouldDeleteExpiredStorageFilesAndKeepMetadata_whenDesignsAreExpired() throws Exception {
        // ARRANGE
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setId(9);
        diseno.setClaveAlmacenamiento("uuid.png");
        diseno.setDisponible(true);
        when(repository.findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(any()))
                .thenReturn(List.of(diseno));
        when(pedidoRepository.findByFechaInicioProduccionBeforeWithLegacyDesign(any()))
                .thenReturn(List.of());

        // ACT
        int eliminados = service.eliminarDisenosVencidos(LocalDateTime.now());

        // ASSERT
        assertEquals(1, eliminados);
        assertNull(diseno.getClaveAlmacenamiento());
        assertFalse(diseno.isDisponible());
        verify(storage).eliminar("uuid.png");
    }

    @Test
    @DisplayName("CA-04: Limpia fotos heredadas en pedidos después de 7 días desde el inicio de producción")
    void shouldClearLegacyPhotoDesign_whenOrderEnteredProductionOverSevenDaysAgo() {
        // ARRANGE
        Pedido pedido = new Pedido();
        pedido.setFotoDiseno("legacy-base64-data");
        when(repository.findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(any()))
                .thenReturn(List.of());
        when(pedidoRepository.findByFechaInicioProduccionBeforeWithLegacyDesign(any()))
                .thenReturn(List.of(pedido));

        // ACT
        service.eliminarDisenosVencidos(LocalDateTime.now());

        // ASSERT
        assertNull(pedido.getFotoDiseno());
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("Pedidos BugFix: Lee diseño con clave private/disenos-clientes/ desde ObjectStorageService")
    void shouldReadDesignFromObjectStorage_whenStorageKeyIsPrivateDisenosClientes() throws Exception {
        // ARRANGE
        ObjectStorageService objectStorageService = mock(ObjectStorageService.class);
        DisenoService servicioConObjectStorage = new DisenoService(repository, pedidoRepository, storage, objectStorageService);
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        String clave = "private/disenos-clientes/arte-123.png";

        Pedido pedido = new Pedido();
        pedido.setId(3);
        PedidoItem item = new PedidoItem();
        item.setId(5);
        item.setPedido(pedido);
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setId(7);
        diseno.setPedidoItem(item);
        diseno.setClaveAlmacenamiento(clave);
        diseno.setTipoContenido("image/png");
        diseno.setNombreArchivo("arte-123.png");

        when(repository.findById(7)).thenReturn(Optional.of(diseno));
        when(objectStorageService.openStream(clave))
                .thenReturn(new StoredObject(clave, "image/png", png.length, new ByteArrayInputStream(png)));

        // ACT
        DisenoService.ArchivoAlmacenado resultado = servicioConObjectStorage.leerDiseno(3, 5, 7);

        // ASSERT
        assertArrayEquals(png, resultado.contenido());
        assertEquals("image/png", resultado.tipoContenido());
        assertEquals("arte-123.png", resultado.nombreArchivo());
        verify(storage, never()).leer(any());
    }

    @Test
    @DisplayName("Pedidos BugFix: Elimina diseño con clave private/disenos-clientes/ desde ObjectStorageService")
    void shouldDeleteFromObjectStorage_whenStorageKeyIsPrivateDisenosClientes() throws Exception {
        // ARRANGE
        ObjectStorageService objectStorageService = mock(ObjectStorageService.class);
        DisenoService servicioConObjectStorage = new DisenoService(repository, pedidoRepository, storage, objectStorageService);
        String clave = "private/disenos-clientes/arte-123.png";

        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setId(7);
        diseno.setClaveAlmacenamiento(clave);
        diseno.setDisponible(true);

        when(repository.findByPedidoId(3)).thenReturn(List.of(diseno));

        // ACT
        servicioConObjectStorage.eliminarDisenosDelPedido(3);

        // ASSERT
        assertNull(diseno.getClaveAlmacenamiento());
        assertFalse(diseno.isDisponible());
        verify(objectStorageService).deleteIfExists(clave);
        verify(storage, never()).eliminar(any());
    }
}
