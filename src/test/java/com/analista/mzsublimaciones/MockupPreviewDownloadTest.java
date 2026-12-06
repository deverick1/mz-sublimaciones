package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PedidoController;
import com.analista.mzsublimaciones.Dto.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutProItemRequest;
import com.analista.mzsublimaciones.Dto.CheckoutProRequest;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionItemInterno;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.MpPreferenciaCreada;
import com.analista.mzsublimaciones.Dto.TallerArchivoDto;
import com.analista.mzsublimaciones.Dto.TallerPedidoDetalleResponse;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.FormaEntrega;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.TramoSublimacion;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PedidoItemDisenoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.ProductoVarianteRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.CheckoutProService;
import com.analista.mzsublimaciones.Service.CheckoutService;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.DisenoStorage;
import com.analista.mzsublimaciones.Service.MercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.Service.PedidoService;
import com.analista.mzsublimaciones.Service.PricingEngineService;
import com.analista.mzsublimaciones.Service.TallerPedidoService;
import com.analista.mzsublimaciones.Storage.ObjectStorageService;
import com.analista.mzsublimaciones.Storage.StoredObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ATDD/TDD test suite covering end-to-end garment mockup preview persistence,
 * secure retrieval, and separate download alongside original design files.
 */
@ExtendWith(MockitoExtension.class)
class MockupPreviewDownloadTest {

    private static final Path V13_MIGRATION_PATH =
            Path.of("src/main/resources/db/migration/V13__preview_mockup_disenos.sql");
    private static final Path FLUJO_JS_PATH =
            Path.of("src/main/resources/static/js/modulos/editor-flujo.js").toAbsolutePath();
    private static final Path EDITOR_JS_PATH =
            Path.of("src/main/resources/static/js/editor-diseno.js").toAbsolutePath();
    private static final Path CARRITO_ESTADO_JS_PATH =
            Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath();
    private static final Path PEDIDOS_JS_PATH =
            Path.of("src/main/resources/static/js/pedidos.js").toAbsolutePath();

    @Mock
    private PricingEngineService pricingEngineService;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private DetallePedidoArchivoRepository archivoRepository;

    @Mock
    private InsumoBaseRepository insumoBaseRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    @Mock
    private MercadoPagoCheckoutProClient mpClient;

    @Test
    @DisplayName("Mockup Preview CA-01: Existe migración Flyway V13 idempotente para preview_storage_key y clave_preview")
    void shouldIncludeIdempotentFlywayV13Migration_whenInspectingPreviewColumns() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(V13_MIGRATION_PATH),
                "Debe existir migración Flyway V13__preview_mockup_disenos.sql");

        // ACT
        String sql = Files.readString(V13_MIGRATION_PATH);

        // ASSERT
        assertTrue(sql.contains("detalle_pedido_archivos"), "V13 debe alterar detalle_pedido_archivos");
        assertTrue(sql.contains("preview_storage_key"), "V13 debe agregar preview_storage_key");
        assertTrue(sql.contains("pedido_item_disenos"), "V13 debe alterar pedido_item_disenos");
        assertTrue(sql.contains("clave_preview"), "V13 debe agregar clave_preview");
        assertTrue(sql.contains("information_schema.COLUMNS"), "V13 debe ser idempotente con information_schema.COLUMNS");
    }

    @Test
    @DisplayName("Mockup Preview CA-02: CheckoutProService persiste previewStorageKey y TallerPedidoService expone previewDescargaUrl")
    void shouldPersistPreviewStorageKeyAndExposePreviewDescargaUrl_whenCheckoutAndTallerProcessMockup() {
        // ARRANGE
        CheckoutProService checkoutProService = new CheckoutProService(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                mpClient
        );
        TallerPedidoService tallerService = new TallerPedidoService(
                pedidoRepository,
                archivoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository
        );
        Usuario clienteUsuario = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Usuario empleado = crearUsuario(2L, "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10, clienteUsuario);

        CheckoutArchivoRequest archivoConPreview = new CheckoutArchivoRequest(
                CaraDiseno.FRENTE,
                "private/disenos-clientes/logo-frente.png",
                "logo-frente.png",
                "image/png",
                204800L,
                new BigDecimal("50.00"),
                new BigDecimal("45.00"),
                new BigDecimal("0.00"),
                new BigDecimal("20.00"),
                new BigDecimal("25.00"),
                300,
                "private/disenos-clientes/mockup-frente.jpg"
        );
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                FormaEntrega.RETIRO,
                null,
                null,
                List.of(new CheckoutProItemRequest(
                        10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of(archivoConPreview)
                ))
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(clienteUsuario));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(cliente));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(crearCotizacionSimple());
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) p.setId(701);
            return p;
        });
        when(mpClient.crearPreferencia(any())).thenReturn(new MpPreferenciaCreada("PREF-701", "https://mp.test/init/701"));

        // ACT
        checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DetallePedidoArchivo>> archivosCaptor = ArgumentCaptor.forClass(List.class);
        verify(archivoRepository).saveAll(archivosCaptor.capture());
        DetallePedidoArchivo saved = archivosCaptor.getValue().get(0);
        saved.setId(55L);

        Pedido pedidoTaller = new Pedido();
        pedidoTaller.setId(701);
        pedidoTaller.setCodigo("MZ-2026-701");
        pedidoTaller.setCliente(cliente);
        pedidoTaller.setCanal(CanalPedido.WEB);
        pedidoTaller.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        PedidoItem itemTaller = new PedidoItem();
        itemTaller.setId(88);
        itemTaller.setPedido(pedidoTaller);
        itemTaller.setProductoId(10);
        itemTaller.setNombreProducto("Remera Modal");
        itemTaller.setCantidad(1);
        itemTaller.setPrecioUnitarioAplicado(new BigDecimal("11000.00"));
        itemTaller.setSubtotalDecimal(new BigDecimal("11000.00"));
        pedidoTaller.setItems(List.of(itemTaller));

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findById(701)).thenReturn(Optional.of(pedidoTaller));
        when(archivoRepository.findByPedidoItemId(88)).thenReturn(List.of(saved));

        TallerPedidoDetalleResponse detalle = tallerService.obtenerDetalleTaller(701, "empleado@mz.com");

        // ASSERT
        assertEquals("private/disenos-clientes/mockup-frente.jpg", saved.getPreviewStorageKey());
        TallerArchivoDto dto = detalle.items().get(0).archivos().get(0);
        assertEquals("private/disenos-clientes/mockup-frente.jpg", dto.previewStorageKey());
        assertEquals(
                "/api/pedidos/disenos/privado?storageKey=private%2Fdisenos-clientes%2Fmockup-frente.jpg",
                dto.previewDescargaUrl()
        );
    }

    @Test
    @DisplayName("Mockup Preview CA-03: Rechaza con 400 BAD_REQUEST un previewStorageKey fuera de private/disenos-clientes/")
    void shouldRejectInvalidPreviewStorageKey_whenCheckoutProReceivesPackOrTraversalKey() {
        // ARRANGE
        CheckoutProService checkoutProService = new CheckoutProService(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                mpClient
        );
        CheckoutArchivoRequest archivoInvalido = new CheckoutArchivoRequest(
                CaraDiseno.FRENTE,
                "private/disenos-clientes/logo-frente.png",
                "logo-frente.png",
                "image/png",
                204800L,
                null,
                null,
                null,
                null,
                null,
                null,
                "private/packs-digitales/pack.rar"
        );
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                FormaEntrega.RETIRO,
                null,
                null,
                List.of(new CheckoutProItemRequest(
                        10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of(archivoInvalido)
                ))
        );
        lenient().when(pricingEngineService.cotizarInterno(any())).thenReturn(crearCotizacionSimple());

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(pedidoRepository, mpClient);
    }

    @Test
    @DisplayName("Mockup Preview CA-04: CheckoutService (Transferencia) guarda clavePreview válida y rechaza clave inválida")
    void shouldPersistClavePreviewAndRejectInvalidPreviewKey_whenCheckoutTransferenciaRuns() {
        // ARRANGE
        DisenoService disenoServiceMock = mock(DisenoService.class);
        ProductoRepository productoRepositoryMock = mock(ProductoRepository.class);
        ProductoVarianteRepository varianteRepositoryMock = mock(ProductoVarianteRepository.class);

        CheckoutService checkoutService = new CheckoutService(
                clienteRepository,
                pedidoRepository,
                productoRepositoryMock,
                varianteRepositoryMock,
                disenoServiceMock
        );

        Producto producto = new Producto();
        producto.setId(7);
        producto.setNombre("Remera");
        producto.setPrecio(12000);
        producto.setStock(10);
        producto.setPublicado(true);

        when(productoRepositoryMock.findById(7)).thenReturn(Optional.of(producto));
        when(disenoServiceMock.guardarDiseno(any(), any())).thenAnswer(inv -> inv.getArgument(0));
        when(clienteRepository.findByEmailIgnoreCase("cli@correo.com")).thenReturn(Optional.empty());
        when(clienteRepository.findFirstByTelefonoOrderByIdAsc("3624000000")).thenReturn(Optional.empty());
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(91);
            return p;
        });

        CheckoutPedidoRequest valido = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cli@correo.com",
                "retiro",
                "",
                "",
                "transferencia",
                "total",
                List.of(new CheckoutPedidoRequest.Item(
                        7, null, "Blanco", "M", null, 1, "",
                        List.of(new CheckoutPedidoRequest.Unidad(
                                null, null, "",
                                List.of(new CheckoutPedidoRequest.Diseno(
                                        "private/disenos-clientes/orig-1.png",
                                        "orig-1.png",
                                        "",
                                        "private/disenos-clientes/mockup-1.jpg"
                                ))
                        ))
                ))
        );

        CheckoutPedidoRequest invalido = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cli@correo.com",
                "retiro",
                "",
                "",
                "transferencia",
                "total",
                List.of(new CheckoutPedidoRequest.Item(
                        7, null, "Blanco", "M", null, 1, "",
                        List.of(new CheckoutPedidoRequest.Unidad(
                                null, null, "",
                                List.of(new CheckoutPedidoRequest.Diseno(
                                        "private/disenos-clientes/orig-1.png",
                                        "orig-1.png",
                                        "",
                                        "../escape.jpg"
                                ))
                        ))
                ))
        );

        // ACT
        checkoutService.registrarPedido(valido);
        ArgumentCaptor<PedidoItemDiseno> captor = ArgumentCaptor.forClass(PedidoItemDiseno.class);
        verify(disenoServiceMock).guardarDiseno(captor.capture(), any());
        PedidoItemDiseno guardado = captor.getValue();

        ResponseStatusException badEx = assertThrows(
                ResponseStatusException.class,
                () -> checkoutService.registrarPedido(invalido)
        );

        // ASSERT
        assertEquals("private/disenos-clientes/mockup-1.jpg", guardado.getClavePreview());
        assertTrue(guardado.isPreviewDisponible());
        assertEquals(HttpStatus.BAD_REQUEST, badEx.getStatusCode());
    }

    @Test
    @DisplayName("Mockup Preview CA-05: DisenoService lee preview de mockup y limpia clavePreview junto al original")
    void shouldReadAndCleanUpMockupPreviewFromObjectStorage_whenDisenoServiceHandlesClavePreview() throws Exception {
        // ARRANGE
        PedidoItemDisenoRepository disenoRepo = mock(PedidoItemDisenoRepository.class);
        DisenoStorage disenoStorage = mock(DisenoStorage.class);
        ObjectStorageService objectStorageService = mock(ObjectStorageService.class);
        DisenoService service = new DisenoService(disenoRepo, pedidoRepository, disenoStorage, objectStorageService);

        Pedido pedido = new Pedido();
        pedido.setId(3);
        PedidoItem item = new PedidoItem();
        item.setId(5);
        item.setPedido(pedido);

        PedidoItemDiseno conPreview = new PedidoItemDiseno();
        conPreview.setId(7);
        conPreview.setPedidoItem(item);
        conPreview.setNombreArchivo("arte-original.png");
        conPreview.setTipoContenido("image/png");
        conPreview.setClaveAlmacenamiento("private/disenos-clientes/arte-original.png");
        conPreview.setClavePreview("private/disenos-clientes/mockup-arte.jpg");
        conPreview.setDisponible(true);

        PedidoItemDiseno sinPreview = new PedidoItemDiseno();
        sinPreview.setId(8);
        sinPreview.setPedidoItem(item);
        sinPreview.setClaveAlmacenamiento("private/disenos-clientes/sin-mockup.png");
        sinPreview.setClavePreview(null);
        sinPreview.setDisponible(true);

        byte[] jpgBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        when(disenoRepo.findById(7)).thenReturn(Optional.of(conPreview));
        when(disenoRepo.findById(8)).thenReturn(Optional.of(sinPreview));
        when(disenoRepo.findByPedidoId(3)).thenReturn(List.of(conPreview));
        when(objectStorageService.openStream("private/disenos-clientes/mockup-arte.jpg"))
                .thenReturn(new StoredObject(
                        "private/disenos-clientes/mockup-arte.jpg",
                        "image/jpeg",
                        jpgBytes.length,
                        new ByteArrayInputStream(jpgBytes)
                ));

        // ACT
        DisenoService.ArchivoAlmacenado preview = service.leerPreviewDiseno(3, 5, 7);
        ResponseStatusException notFoundEx = assertThrows(
                ResponseStatusException.class,
                () -> service.leerPreviewDiseno(3, 5, 8)
        );
        service.eliminarDisenosDelPedido(3);

        // ASSERT
        assertArrayEquals(jpgBytes, preview.contenido());
        assertEquals("image/jpeg", preview.tipoContenido());
        assertEquals("mockup-arte-original.jpg", preview.nombreArchivo());
        assertEquals(HttpStatus.NOT_FOUND, notFoundEx.getStatusCode());
        verify(objectStorageService).deleteIfExists("private/disenos-clientes/arte-original.png");
        verify(objectStorageService).deleteIfExists("private/disenos-clientes/mockup-arte.jpg");
        assertNull(conPreview.getClavePreview());
    }

    @Test
    @DisplayName("Mockup Preview CA-06: GET /api/pedidos/{id}/items/{itemId}/disenos/{disenoId}/preview sirve attachment o inline")
    void shouldServePreviewWithAttachmentOrInlineDisposition_whenPedidoControllerReceivesPreviewRequest() throws Exception {
        // ARRANGE
        DisenoService disenoService = mock(DisenoService.class);
        byte[] payload = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        when(disenoService.leerPreviewDiseno(10, 20, 30))
                .thenReturn(new DisenoService.ArchivoAlmacenado(payload, "image/jpeg", "mockup-estampa.jpg"));

        PedidoController controller = new PedidoController(
                pedidoRepository,
                clienteRepository,
                mock(ProductoRepository.class),
                mock(PedidoService.class),
                disenoService
        );
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // ACT
        ResultActions attachmentResult = mockMvc.perform(
                get("/api/pedidos/10/items/20/disenos/30/preview").param("download", "true")
        );
        ResultActions inlineResult = mockMvc.perform(
                get("/api/pedidos/10/items/20/disenos/30/preview")
        );

        // ASSERT
        attachmentResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("mockup-estampa.jpg")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(payload));

        inlineResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("Mockup Preview CA-07: editor-flujo.js conserva previewStorageKey al guardar y clonar unidades sin clonar base64")
    void shouldPreserveAndClonePreviewStorageKeyWithoutBase64Bloat_whenUsingEditorFlujo() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(FLUJO_JS_PATH), "Debe existir js/modulos/editor-flujo.js");
        String script = """
                const assert = require('assert');
                const EditorFlujo = require(process.argv[2]);

                const draftRemera = EditorFlujo.crearBorradorEditor({
                    productId: 10,
                    nombre: 'Remera Blanca',
                    remera: true,
                    cantidad: 3
                });
                const wsRemera = {
                    FRENTE: {
                        archivoClave: 'private/disenos-clientes/frente.png',
                        archivoNombre: 'frente.png',
                        previewStorageKey: 'private/disenos-clientes/mockup-frente.jpg',
                        preview: 'data:image/jpeg;base64,HEAVY_FRENTE'
                    },
                    ESPALDA: {
                        archivoClave: 'private/disenos-clientes/espalda.png',
                        archivoNombre: 'espalda.png',
                        previewStorageKey: 'private/disenos-clientes/mockup-espalda.jpg',
                        preview: 'data:image/jpeg;base64,HEAVY_ESPALDA'
                    }
                };
                const cartRemera = EditorFlujo.confirmarBorradorEnCarrito([], draftRemera, wsRemera, { esRemera: true });
                assert.strictEqual(cartRemera[0].unidades.length, 3);
                assert.strictEqual(cartRemera[0].unidades[0].previewStorageKeyFrente, 'private/disenos-clientes/mockup-frente.jpg');
                assert.strictEqual(cartRemera[0].unidades[0].previewStorageKeyEspalda, 'private/disenos-clientes/mockup-espalda.jpg');
                assert.strictEqual(cartRemera[0].unidades[1].previewStorageKeyFrente, 'private/disenos-clientes/mockup-frente.jpg');
                assert.strictEqual(cartRemera[0].unidades[1].previewStorageKeyEspalda, 'private/disenos-clientes/mockup-espalda.jpg');
                assert.strictEqual(cartRemera[0].unidades[1].previewFrente, undefined);
                assert.strictEqual(cartRemera[0].unidades[1].previewEspalda, undefined);

                const draftTaza = EditorFlujo.crearBorradorEditor({
                    productId: 11,
                    nombre: 'Taza Blanca',
                    taza: true,
                    cantidad: 2
                });
                const wsTaza = {
                    FRENTE: {
                        archivoClave: 'private/disenos-clientes/taza.png',
                        archivoNombre: 'taza.png',
                        previewStorageKey: 'private/disenos-clientes/mockup-taza.jpg',
                        preview: 'data:image/jpeg;base64,HEAVY_TAZA'
                    }
                };
                const cartTaza = EditorFlujo.confirmarBorradorEnCarrito([], draftTaza, wsTaza, { esRemera: false });
                assert.strictEqual(cartTaza[0].unidades[0].previewStorageKey, 'private/disenos-clientes/mockup-taza.jpg');
                assert.strictEqual(cartTaza[0].unidades[1].previewStorageKey, 'private/disenos-clientes/mockup-taza.jpg');
                assert.strictEqual(cartTaza[0].unidades[1].preview, undefined);
                """;

        // ACT
        Path tempScript = Files.createTempFile("mz-preview-node-", ".cjs");
        try {
            Files.writeString(tempScript, script);
            ProcessBuilder pb = new ProcessBuilder("node", tempScript.toString(), FLUJO_JS_PATH.toString());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();

            // ASSERT
            assertEquals(0, exitCode, "Fallo en editor-flujo.js para previewStorageKey: " + output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    @Test
    @DisplayName("Mockup Preview CA-08: Scripts frontend suben mockup 800x800, envían previewStorageKey y muestran botón separado")
    void shouldWireMockupPreviewUploadAndSeparateDownloadButtons_whenInspectingFrontendScripts() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(EDITOR_JS_PATH));
        assertTrue(Files.exists(CARRITO_ESTADO_JS_PATH));
        assertTrue(Files.exists(PEDIDOS_JS_PATH));

        // ACT
        String editorJs = Files.readString(EDITOR_JS_PATH);
        String carritoEstadoJs = Files.readString(CARRITO_ESTADO_JS_PATH);
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH);

        // ASSERT
        assertTrue(editorJs.contains("exportarMockupParaServidor"),
                "editor-diseno.js debe exportar mockup para el servidor");
        assertTrue(editorJs.contains("previewStorageKey"),
                "editor-diseno.js debe guardar previewStorageKey en workspace");
        assertTrue(carritoEstadoJs.contains("previewStorageKey"),
                "carrito-estado.js debe incluir previewStorageKey en el checkout");
        assertTrue(pedidosJs.contains("previewDescargaUrl"),
                "pedidos.js debe soportar previewDescargaUrl para pedidos v3");
        assertTrue(pedidosJs.contains("previewDisponible"),
                "pedidos.js debe soportar previewDisponible para pedidos por transferencia");
        assertTrue(pedidosJs.contains("/preview"),
                "pedidos.js debe consumir el endpoint /preview para previsualizaciones por unidad");
        assertTrue(pedidosJs.contains("Descargar mockup"),
                "pedidos.js debe renderizar botón separado 'Descargar mockup'");
    }

    private Usuario crearUsuario(Long id, String email, Rol rol) {
        Usuario u = new Usuario("Usuario Test", email, "hash", rol);
        u.setId(id);
        u.setActivo(true);
        return u;
    }

    private Cliente crearCliente(int id, Usuario usuario) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setUsuario(usuario);
        c.setNombre("Ana");
        c.setApellido("Pérez");
        c.setEmail(usuario.getEmail());
        return c;
    }

    private CotizacionCarritoInterna crearCotizacionSimple() {
        CotizacionItemPublicoDto pub = new CotizacionItemPublicoDto(
                10,
                "Remera Modal",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION,
                4L,
                "Logo bolsillo",
                "8 x 8",
                80L,
                "M",
                "Blanco",
                1,
                true,
                false,
                new BigDecimal("11000.00"),
                new BigDecimal("11000.00"),
                new BigDecimal("0.00"),
                new BigDecimal("11000.00"),
                false
        );
        CotizacionItemInterno interno = new CotizacionItemInterno(pub, new BigDecimal("8542.00"), new BigDecimal("8542.00"));
        CotizacionCarritoPublicaResponse resumen = new CotizacionCarritoPublicaResponse(
                List.of(pub),
                1,
                1,
                TramoSublimacion.TRAMO_1_MINORISTA,
                4,
                TramoSublimacion.TRAMO_2_SEMI_MAYORISTA,
                "Tramo 1",
                new BigDecimal("0.00"),
                new BigDecimal("11000.00"),
                new BigDecimal("5500.00"),
                new BigDecimal("5500.00")
        );
        return new CotizacionCarritoInterna(
                List.of(interno),
                resumen,
                new BigDecimal("11000.00"),
                new BigDecimal("8542.00"),
                new BigDecimal("2458.00"),
                new BigDecimal("5500.00"),
                new BigDecimal("5500.00")
        );
    }
}
