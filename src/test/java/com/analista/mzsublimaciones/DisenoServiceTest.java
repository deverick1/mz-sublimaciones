package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Repository.PedidoItemDisenoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    void guardaImagenPngValidadaEnAlmacenamientoExternoYMetadata() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", buffer);
        byte[] png = buffer.toByteArray();
        MockMultipartFile archivo = new MockMultipartFile(
                "disenos", "arte final.png", "image/png", png);
        when(storage.guardar(png, ".png")).thenReturn("uuid.png");
        when(repository.save(any(PedidoItemDiseno.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DisenoService.ArchivoValidado validado = service.validarArchivos(List.of(archivo)).get(0);
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setNombreArchivo(validado.nombreArchivo());
        diseno.setTipoContenido(validado.tipoContenido());

        service.guardarDiseno(diseno, validado);

        assertEquals("uuid.png", diseno.getClaveAlmacenamiento());
        assertEquals("arte_final.png", diseno.getNombreArchivo());
        assertEquals("image/png", diseno.getTipoContenido());
        assertEquals(true, diseno.isDisponible());
        verify(storage).guardar(png, ".png");
    }

    @Test
    void rechazaUnArchivoQueNoSeaUnaImagenValida() {
        MockMultipartFile archivo = new MockMultipartFile(
                "disenos", "payload.png", "image/png", "not an image".getBytes());

        assertThrows(RuntimeException.class, () -> service.validarArchivos(List.of(archivo)));
    }

    @Test
    void admiteYGuardaArchivoPdfValido() throws Exception {
        byte[] pdfBytes = "%PDF-1.4 header and vector data".getBytes();
        MockMultipartFile archivoPdf = new MockMultipartFile(
                "disenos", "vector_logo.pdf", "application/pdf", pdfBytes);
        when(storage.guardar(pdfBytes, ".pdf")).thenReturn("uuid-logo.pdf");

        DisenoService.DisenoSubido subido = service.subirDisenoPublico(archivoPdf);

        assertEquals("uuid-logo.pdf", subido.clave());
        assertEquals("vector_logo.pdf", subido.nombreArchivo());
        verify(storage).guardar(pdfBytes, ".pdf");
    }

    @Test
    void rechazaPdfSinEncabezadoMagico() {
        MockMultipartFile archivoFalso = new MockMultipartFile(
                "disenos", "falso.pdf", "application/pdf", "esto no es pdf".getBytes());

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.subirDisenoPublico(archivoFalso));
    }

    @Test
    void eliminaAlmacenamientoVencidoYConservaMetadataSinLaImagen() throws Exception {
        PedidoItemDiseno diseno = new PedidoItemDiseno();
        diseno.setId(9);
        diseno.setClaveAlmacenamiento("uuid.png");
        diseno.setDisponible(true);
        when(repository.findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(any()))
                .thenReturn(List.of(diseno));
        when(pedidoRepository.findByFechaInicioProduccionBeforeWithLegacyDesign(any()))
                .thenReturn(List.of());

        int eliminados = service.eliminarDisenosVencidos(LocalDateTime.now());

        assertEquals(1, eliminados);
        assertEquals(null, diseno.getClaveAlmacenamiento());
        assertFalse(diseno.isDisponible());
        verify(storage).eliminar("uuid.png");
    }

    @Test
    void tambienLimpiaFotosAnterioresSieteDiasDespuesDeEntrarEnProduccion() {
        Pedido pedido = new Pedido();
        pedido.setFotoDiseno("legacy-base64-data");
        when(repository.findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(any()))
                .thenReturn(List.of());
        when(pedidoRepository.findByFechaInicioProduccionBeforeWithLegacyDesign(any()))
                .thenReturn(List.of(pedido));

        service.eliminarDisenosVencidos(LocalDateTime.now());

        assertEquals(null, pedido.getFotoDiseno());
        verify(pedidoRepository).save(pedido);
    }
}
