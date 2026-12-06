package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PedidoController;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.PedidoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ATDD/TDD test suite for Pedido design downloads in {@link PedidoController} and {@code pedidos.js}.
 */
class PedidoControllerDisenoDownloadTest {

    private static final Path PEDIDOS_JS_PATH = Path.of("src/main/resources/static/js/pedidos.js");

    @Test
    @DisplayName("Pedidos BugFix: GET /api/pedidos/{id}/items/{itemId}/disenos/{disenoId}?download=true retorna attachment")
    void shouldReturnAttachmentDisposition_whenObtenerDisenoCalledWithDownloadTrue() throws Exception {
        // ARRANGE
        DisenoService disenoService = mock(DisenoService.class);
        byte[] payload = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        when(disenoService.leerDiseno(10, 20, 30))
                .thenReturn(new DisenoService.ArchivoAlmacenado(payload, "image/png", "estampa.png"));

        PedidoController controller = new PedidoController(
                mock(PedidoRepository.class),
                mock(ClienteRepository.class),
                mock(ProductoRepository.class),
                mock(PedidoService.class),
                disenoService
        );
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/10/items/20/disenos/30")
                .param("download", "true"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("estampa.png")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("Pedidos BugFix: GET /api/pedidos/{id}/items/{itemId}/disenos/{disenoId} sin download retorna inline")
    void shouldReturnInlineDisposition_whenObtenerDisenoCalledWithoutDownloadParam() throws Exception {
        // ARRANGE
        DisenoService disenoService = mock(DisenoService.class);
        byte[] payload = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        when(disenoService.leerDiseno(10, 20, 30))
                .thenReturn(new DisenoService.ArchivoAlmacenado(payload, "image/png", "estampa.png"));

        PedidoController controller = new PedidoController(
                mock(PedidoRepository.class),
                mock(ClienteRepository.class),
                mock(ProductoRepository.class),
                mock(PedidoService.class),
                disenoService
        );
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/10/items/20/disenos/30"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("estampa.png")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("Pedidos BugFix: pedidos.js descarga diseños vía apiRequest + Blob sin usar target=\"_blank\"")
    void shouldWireAuthenticatedBlobDownloadInPedidosJs_whenInspectingOrdersDrawerScript() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PEDIDOS_JS_PATH), "Debe existir static/js/pedidos.js");

        // ACT
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH);

        // ASSERT
        assertTrue(pedidosJs.contains("descargarArchivoDiseno"),
                "pedidos.js debe definir descargarArchivoDiseno");
        assertTrue(pedidosJs.contains("data-download-url"),
                "pedidos.js debe usar data-download-url para los botones de descarga");
        assertTrue(pedidosJs.contains("download"),
                "pedidos.js debe asignar atributo download al enlace Blob temporal");
        assertTrue(pedidosJs.contains("createObjectURL"),
                "pedidos.js debe crear Object URL para el Blob autenticado");
        assertTrue(pedidosJs.contains("revokeObjectURL"),
                "pedidos.js debe liberar Object URL tras descargar");
        assertFalse(pedidosJs.contains("link.target = '_blank'"),
                "pedidos.js no debe abrir descargas de taller con link.target = '_blank'");
        assertFalse(pedidosJs.contains("class=\"btn-download-diseno\"") && pedidosJs.contains("target=\"_blank\""),
                "pedidos.js no debe usar target=\"_blank\" en botones .btn-download-diseno");
    }
}
