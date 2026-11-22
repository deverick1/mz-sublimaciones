package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.TallerPedidoController;
import com.analista.mzsublimaciones.Dto.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutProItemRequest;
import com.analista.mzsublimaciones.Dto.CheckoutProRequest;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionItemInterno;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.MpPreferenciaCreada;
import com.analista.mzsublimaciones.Dto.TallerArchivoDto;
import com.analista.mzsublimaciones.Dto.TallerItemDetalleDto;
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
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.CheckoutProService;
import com.analista.mzsublimaciones.Service.MercadoPagoCheckoutProClient;
import com.analista.mzsublimaciones.Service.PricingEngineService;
import com.analista.mzsublimaciones.Service.TallerPedidoService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Suite ATDD/TDD/AAA para Módulo M12: Persistencia de geometría de estampa (V6) y exposición en Taller (M07).
 */
@ExtendWith(MockitoExtension.class)
class EditorGeometriaTallerM12Test {

    private static final Path V6_MIGRATION_PATH = Path.of("src/main/resources/db/migration/V6__m12_editor_geometria_estampa.sql");
    private static final Path PEDIDOS_JS_PATH = Path.of("src/main/resources/static/js/pedidos.js");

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
    @DisplayName("M12-CA01/CA02: Checkout web persiste posición %, ángulo, cm y DPI normalizados en DetallePedidoArchivo")
    void shouldPersistNormalizedEditorGeometryOnArchivos_whenCheckoutWebIncludesPlacementData() {
        // ARRANGE
        CheckoutProService checkoutProService = new CheckoutProService(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                mpClient
        );
        Usuario usuario = crearUsuario(100L, "ana@correo.com", Rol.CLIENTE);
        Cliente cliente = crearCliente(10, usuario);

        CheckoutArchivoRequest archivoConGeometria = new CheckoutArchivoRequest(
                CaraDiseno.FRENTE,
                "private/disenos-clientes/logo-frente.png",
                "logo-frente.png",
                "image/png",
                204800L,
                new BigDecimal("48.504"),
                new BigDecimal("32.754"),
                new BigDecimal("-15.004"),
                new BigDecimal("21.00"),
                new BigDecimal("29.70"),
                310
        );
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                FormaEntrega.RETIRO,
                null,
                null,
                List.of(new CheckoutProItemRequest(
                        10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of(archivoConGeometria)
                ))
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuario));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(cliente));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(crearCotizacionSimple(false));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) p.setId(501);
            return p;
        });
        when(mpClient.crearPreferencia(any())).thenReturn(new MpPreferenciaCreada("PREF-501", "https://mp.test/init/501"));

        // ACT
        checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com");

        // ASSERT
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DetallePedidoArchivo>> archivosCaptor = ArgumentCaptor.forClass(List.class);
        verify(archivoRepository).saveAll(archivosCaptor.capture());
        List<DetallePedidoArchivo> guardados = archivosCaptor.getValue();
        assertEquals(1, guardados.size());
        DetallePedidoArchivo saved = guardados.get(0);
        assertEquals(new BigDecimal("48.50"), saved.getPosXPct());
        assertEquals(new BigDecimal("32.75"), saved.getPosYPct());
        assertEquals(new BigDecimal("-15.00"), saved.getAnguloGrados());
        assertEquals(new BigDecimal("21.00"), saved.getAnchoCm());
        assertEquals(new BigDecimal("29.70"), saved.getAltoCm());
        assertEquals(310, saved.getDpiCalculado());
    }

    @ParameterizedTest(name = "M12-CA02: Rechaza geometría inválida ({0}) con 400 BAD_REQUEST")
    @CsvSource({
            "posXPct negativo, -0.01, 50.00, 0.00, 10.00, 10.00, 300, La posición horizontal de la estampa (posXPct) debe estar entre 0 y 100",
            "posXPct mayor a 100, 100.01, 50.00, 0.00, 10.00, 10.00, 300, La posición horizontal de la estampa (posXPct) debe estar entre 0 y 100",
            "posYPct negativo, 50.00, -1.00, 0.00, 10.00, 10.00, 300, La posición vertical de la estampa (posYPct) debe estar entre 0 y 100",
            "posYPct mayor a 100, 50.00, 105.00, 0.00, 10.00, 10.00, 300, La posición vertical de la estampa (posYPct) debe estar entre 0 y 100",
            "angulo menor a -180, 50.00, 50.00, -181.00, 10.00, 10.00, 300, El ángulo de rotación de la estampa (anguloGrados) debe estar entre -180 y 180",
            "angulo mayor a 180, 50.00, 50.00, 185.00, 10.00, 10.00, 300, El ángulo de rotación de la estampa (anguloGrados) debe estar entre -180 y 180",
            "anchoCm cero, 50.00, 50.00, 0.00, 0.00, 10.00, 300, Las dimensiones físicas de la estampa (anchoCm / altoCm) deben ser mayores a cero",
            "altoCm negativo, 50.00, 50.00, 0.00, 10.00, -5.00, 300, Las dimensiones físicas de la estampa (anchoCm / altoCm) deben ser mayores a cero",
            "dpi negativo, 50.00, 50.00, 0.00, 10.00, 10.00, -10, El valor dpiCalculado no puede ser negativo"
    })
    @DisplayName("M12-CA02: Rechaza coordenadas, rotación, dimensiones o DPI inválidos con 400 BAD_REQUEST")
    void shouldRejectOutOfRangeEditorGeometryWithBadRequest_whenCheckoutIncludesInvalidCoordinates(
            String caso,
            BigDecimal posX,
            BigDecimal posY,
            BigDecimal angulo,
            BigDecimal ancho,
            BigDecimal alto,
            Integer dpi,
            String expectedReason
    ) {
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
                "private/disenos-clientes/invalido.png",
                "invalido.png",
                "image/png",
                10000L,
                posX,
                posY,
                angulo,
                ancho,
                alto,
                dpi
        );
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                FormaEntrega.RETIRO,
                null,
                null,
                List.of(new CheckoutProItemRequest(
                        10, 1L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of(archivoInvalido)
                ))
        );
        lenient().when(pricingEngineService.cotizarInterno(any())).thenReturn(crearCotizacionSimple(false));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedReason, ex.getReason());
        verifyNoInteractions(pedidoRepository, mpClient);
    }

    @Test
    @DisplayName("M12-CA03/RNF01: TallerPedidoService expone geometría en TallerArchivoDto para EMPLEADO sin exponer costos")
    void shouldExposePersistedEditorGeometryInTallerDetailWithoutExposingCosts_whenEmpleadoQueriesDetail() {
        // ARRANGE
        TallerPedidoService tallerService = new TallerPedidoService(
                pedidoRepository,
                archivoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository
        );
        Usuario empleado = crearUsuario(2L, "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10, empleado);

        Pedido pedido = new Pedido();
        pedido.setId(600);
        pedido.setCodigo("MZ-2026-600");
        pedido.setCliente(cliente);
        pedido.setCanal(CanalPedido.WEB);
        pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        pedido.setTotalDecimal(new BigDecimal("15000.00"));
        pedido.setCostoTotal(new BigDecimal("9000.00"));
        pedido.setGananciaEstimada(new BigDecimal("6000.00"));
        pedido.setMontoPagado(new BigDecimal("7500.00"));
        pedido.setSaldoPendiente(new BigDecimal("7500.00"));

        PedidoItem item = new PedidoItem();
        item.setId(70);
        item.setPedido(pedido);
        item.setProductoId(10);
        item.setNombreProducto("Remera Modal");
        item.setTecnicaAplicada(TecnicaEstampado.SUBLIMACION);
        item.setCantidad(1);
        item.setPrecioUnitarioAplicado(new BigDecimal("15000.00"));
        item.setCostoUnitarioAplicado(new BigDecimal("9000.00"));
        item.setSubtotalDecimal(new BigDecimal("15000.00"));
        pedido.setItems(List.of(item));

        DetallePedidoArchivo archivo = new DetallePedidoArchivo();
        archivo.setId(1L);
        archivo.setPedidoItem(item);
        archivo.setCara(CaraDiseno.FRENTE);
        archivo.setStorageKey("private/disenos-clientes/logo.png");
        archivo.setNombreOriginal("logo.png");
        archivo.setContentType("image/png");
        archivo.setTamanoBytes(120000L);
        archivo.setPosXPct(new BigDecimal("50.00"));
        archivo.setPosYPct(new BigDecimal("42.50"));
        archivo.setAnguloGrados(new BigDecimal("90.00"));
        archivo.setAnchoCm(new BigDecimal("10.00"));
        archivo.setAltoCm(new BigDecimal("10.00"));
        archivo.setDpiCalculado(280);

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findById(600)).thenReturn(Optional.of(pedido));
        when(archivoRepository.findByPedidoItemId(70)).thenReturn(List.of(archivo));

        // ACT
        TallerPedidoDetalleResponse detalle = tallerService.obtenerDetalleTaller(600, "empleado@mz.com");

        // ASSERT
        assertNull(detalle.costoTotal());
        assertNull(detalle.gananciaEstimada());
        assertNull(detalle.items().get(0).costoUnitarioAplicado());
        TallerArchivoDto dto = detalle.items().get(0).archivos().get(0);
        assertEquals(new BigDecimal("50.00"), dto.posXPct());
        assertEquals(new BigDecimal("42.50"), dto.posYPct());
        assertEquals(new BigDecimal("90.00"), dto.anguloGrados());
        assertEquals(new BigDecimal("10.00"), dto.anchoCm());
        assertEquals(new BigDecimal("10.00"), dto.altoCm());
        assertEquals(280, dto.dpiCalculado());
    }

    @Test
    @DisplayName("M12-CA03: GET /api/pedidos/taller/{id} serializa geometría completa y omite campos financieros para EMPLEADO")
    void shouldSerializeGeometryFieldsInTallerControllerJson_whenTallerDetailEndpointCalled() throws Exception {
        // ARRANGE
        TallerPedidoService tallerService = mock(TallerPedidoService.class);
        TallerArchivoDto archivoDto = new TallerArchivoDto(
                1L,
                CaraDiseno.FRENTE,
                "logo.png",
                "image/png",
                120000L,
                "private/disenos-clientes/logo.png",
                "/api/pedidos/disenos/privado?storageKey=private%2Fdisenos-clientes%2Flogo.png",
                new BigDecimal("50.00"),
                new BigDecimal("42.50"),
                new BigDecimal("90.00"),
                new BigDecimal("10.00"),
                new BigDecimal("10.00"),
                280
        );
        TallerPedidoDetalleResponse detalle = new TallerPedidoDetalleResponse(
                600,
                "MZ-2026-600",
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                Pedido.FINANCIERO_SENIADO,
                10,
                "Ana Pérez",
                "retiro",
                null,
                null,
                new BigDecimal("15000.00"),
                null,
                null,
                new BigDecimal("7500.00"),
                new BigDecimal("7500.00"),
                false,
                false,
                false,
                true,
                LocalDateTime.of(2026, 11, 21, 10, 0),
                null,
                List.of(new TallerItemDetalleDto(
                        70, 10, "Remera Modal", TecnicaEstampado.SUBLIMACION, "M", "Blanco",
                        1, null, new BigDecimal("15000.00"), null, new BigDecimal("15000.00"),
                        false, List.of(archivoDto)
                ))
        );
        when(tallerService.obtenerDetalleTaller(600, "empleado@mz.com")).thenReturn(detalle);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TallerPedidoController(tallerService)).build();
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("empleado@mz.com", null, List.of());

        // ACT
        ResultActions result = mockMvc.perform(get("/api/pedidos/taller/600").principal(auth));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].archivos[0].posXPct").value(50.0))
                .andExpect(jsonPath("$.items[0].archivos[0].posYPct").value(42.5))
                .andExpect(jsonPath("$.items[0].archivos[0].anguloGrados").value(90.0))
                .andExpect(jsonPath("$.items[0].archivos[0].anchoCm").value(10.0))
                .andExpect(jsonPath("$.items[0].archivos[0].altoCm").value(10.0))
                .andExpect(jsonPath("$.items[0].archivos[0].dpiCalculado").value(280))
                .andExpect(content().string(not(containsString("costoTotal"))));
    }

    @Test
    @DisplayName("M12-CA04: carrito-estado.js mapea geometria*, contentType* y tamanoBytes* hacia el checkout")
    void shouldExtractEditorGeometryIntoCheckoutPayload_whenCarritoEstadoBuildsArchivos() throws Exception {
        // ARRANGE
        Assumptions.assumeTrue(isNodeAvailable(), "Node.js no está disponible en PATH");
        String utilPath = Path.of("src/main/resources/static/js/core/utilidades.js").toAbsolutePath().toString().replace("\\", "/");
        String cartPath = Path.of("src/main/resources/static/js/modulos/carrito-estado.js").toAbsolutePath().toString().replace("\\", "/");
        String script = """
                const assert = require('assert');
                const fs = require('fs');
                const vm = require('vm');
                const ctx = {
                    window: null,
                    document: { getElementById: () => null, querySelector: () => null, querySelectorAll: () => [], addEventListener: () => {} },
                    localStorage: { getItem: () => null, setItem: () => {}, removeItem: () => {} },
                    console, setTimeout, clearTimeout, alert: () => {},
                    JSON, Number, String, Boolean, Array, Object, Error, Math, Date
                };
                ctx.window = ctx;
                ctx.globalThis = ctx;
                vm.createContext(ctx);
                vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);
                vm.runInContext(fs.readFileSync('%s', 'utf8'), ctx);

                assert.strictEqual(typeof ctx.mzCart.extraerArchivosV3Item, 'function');
                const archivos = ctx.mzCart.extraerArchivosV3Item([{
                    archivoClaveFrente: 'private/disenos-clientes/f.png',
                    archivoNombreFrente: 'f.png',
                    contentTypeFrente: 'image/png',
                    tamanoBytesFrente: 45000,
                    geometriaFrente: { posXPct: 45.5, posYPct: 38.25, anguloGrados: -12, anchoCm: 21, altoCm: 29.7, dpiCalculado: 295 },
                    archivoClaveEspalda: 'private/disenos-clientes/e.png',
                    archivoNombreEspalda: 'e.png',
                    contentTypeEspalda: 'image/png',
                    tamanoBytesEspalda: 32000,
                    geometriaEspalda: { posXPct: 50, posYPct: 50, anguloGrados: 90, anchoCm: 10, altoCm: 10, dpiCalculado: 310 }
                }]);

                assert.strictEqual(archivos.length, 2);
                assert.strictEqual(archivos[0].cara, 'FRENTE');
                assert.strictEqual(archivos[0].contentType, 'image/png');
                assert.strictEqual(archivos[0].tamanoBytes, 45000);
                assert.strictEqual(archivos[0].posXPct, 45.5);
                assert.strictEqual(archivos[0].posYPct, 38.25);
                assert.strictEqual(archivos[0].anguloGrados, -12);
                assert.strictEqual(archivos[0].anchoCm, 21);
                assert.strictEqual(archivos[0].altoCm, 29.7);
                assert.strictEqual(archivos[0].dpiCalculado, 295);
                assert.strictEqual(archivos[1].cara, 'ESPALDA');
                assert.strictEqual(archivos[1].anguloGrados, 90);
                """.formatted(utilPath, cartPath);

        // ACT
        ProcessResult result = runNodeScript(script);

        // ASSERT
        assertEquals(0, result.exitCode(), "Fallo al extraer geometría en carrito-estado.js:\n" + result.output());
    }

    @Test
    @DisplayName("M12-CA01/CA05: Existe migración Flyway V6 idempotente y pedidos.js consulta y renderiza geometría de taller")
    void shouldIncludeFlywayV6MigrationAndWorkshopGeometryRendering_whenInspectingMigrationAndPedidosJs() throws IOException {
        // ARRANGE
        assertTrue(Files.exists(V6_MIGRATION_PATH), "Debe existir migración Flyway V6__m12_editor_geometria_estampa.sql");
        assertTrue(Files.exists(PEDIDOS_JS_PATH), "Debe existir static/js/pedidos.js");

        // ACT
        String migrationSql = Files.readString(V6_MIGRATION_PATH);
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH);

        // ASSERT
        assertTrue(migrationSql.contains("detalle_pedido_archivos"));
        assertTrue(migrationSql.contains("pos_x_pct"));
        assertTrue(migrationSql.contains("pos_y_pct"));
        assertTrue(migrationSql.contains("angulo_grados"));
        assertTrue(migrationSql.contains("ancho_cm"));
        assertTrue(migrationSql.contains("alto_cm"));
        assertTrue(migrationSql.contains("dpi_calculado"));

        assertTrue(pedidosJs.contains("/api/pedidos/taller/"), "pedidos.js debe consultar /api/pedidos/taller/{id}");
        assertTrue(pedidosJs.contains("posXPct"), "pedidos.js debe mostrar posXPct");
        assertTrue(pedidosJs.contains("anguloGrados"), "pedidos.js debe mostrar anguloGrados");
        assertTrue(pedidosJs.contains("dpiCalculado"), "pedidos.js debe mostrar dpiCalculado");
        assertTrue(pedidosJs.contains("textContent"), "pedidos.js debe insertar textos de taller de forma XSS-safe");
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

    private CotizacionCarritoInterna crearCotizacionSimple(boolean requiereDosCaras) {
        CotizacionItemPublicoDto pub = new CotizacionItemPublicoDto(
                10,
                "Remera Modal",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION,
                4L,
                requiereDosCaras ? "Frente + espalda" : "Logo bolsillo",
                "8 x 8",
                80L,
                "M",
                "Blanco",
                1,
                true,
                requiereDosCaras,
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

    private ProcessResult runNodeScript(String script) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("node", "-");
        pb.redirectErrorStream(true);
        Process process = pb.start();
        try (OutputStream os = process.getOutputStream()) {
            os.write(script.getBytes(StandardCharsets.UTF_8));
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new ProcessResult(exitCode, output);
    }

    private boolean isNodeAvailable() {
        try {
            Process process = new ProcessBuilder("node", "--version").start();
            return process.waitFor() == 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private record ProcessResult(int exitCode, String output) {
    }
}
