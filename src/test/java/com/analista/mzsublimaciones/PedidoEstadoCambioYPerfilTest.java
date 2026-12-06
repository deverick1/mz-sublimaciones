package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Controller.PedidoController;
import com.analista.mzsublimaciones.Dto.PedidoNotificacionEvent;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.DisenoService;
import com.analista.mzsublimaciones.Service.PedidoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ATDD/TDD AAA test suite for direct Admin order status transitions,
 * v3 state synchronization, email event publishing, and Client Profile rendering.
 */
class PedidoEstadoCambioYPerfilTest {

    private static final Path PANELES_DETALLE_HTML =
            Path.of("src/main/resources/templates/admin/componentesAdmin/paneles-detalle.html");
    private static final Path PEDIDOS_HTML_PATH =
            Path.of("src/main/resources/templates/admin/secciones/pedidos.html");
    private static final Path PEDIDOS_JS_PATH = Path.of("src/main/resources/static/js/pedidos.js").toAbsolutePath();
    private static final Path ADMIN_CSS_PATH = Path.of("src/main/resources/static/css/admin.css");
    private static final Path DASHBOARD_JS_PATH = Path.of("src/main/resources/static/js/dashboard.js");
    private static final Path PERFIL_JS_PATH = Path.of("src/main/resources/static/js/perfil.js").toAbsolutePath();
    private static final Path PERFIL_CSS_PATH = Path.of("src/main/resources/static/css/perfil.css");

    @Test
    @DisplayName("Estado Admin CA-01: cambiarEstado actualiza estado, sincroniza estadoV3 y publica email al terminar")
    void shouldUpdateEstadoSyncEstadoV3AndPublishEmailOnTerminado_whenAdminChangesOrderStatus() {
        // ARRANGE
        PedidoRepository pedidoRepository = mock(PedidoRepository.class);
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        PagoRepository pagoRepository = mock(PagoRepository.class);
        DisenoService disenoService = mock(DisenoService.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        PedidoService pedidoService = new PedidoService(
                pedidoRepository, productoRepository, pagoRepository, disenoService, eventPublisher
        );

        Pedido pedido = new Pedido();
        pedido.setId(42);
        pedido.setEstado("pendiente");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT & ASSERT
        Pedido confirmado = pedidoService.cambiarEstado(42, "confirmado");
        assertEquals("confirmado", confirmado.getEstado());
        assertEquals(EstadoPedidoV3.CONFIRMADO, confirmado.getEstadoV3());

        Pedido enProduccion = pedidoService.cambiarEstado(42, "en_produccion");
        assertEquals("produccion", enProduccion.getEstado());
        assertEquals(EstadoPedidoV3.EN_PRODUCCION, enProduccion.getEstadoV3());
        assertNotNull(enProduccion.getFechaInicioProduccion());

        Pedido terminado = pedidoService.cambiarEstado(42, "terminado");
        assertEquals("terminado", terminado.getEstado());
        assertEquals(EstadoPedidoV3.TERMINADO, terminado.getEstadoV3());
        verify(eventPublisher).publishEvent(new PedidoNotificacionEvent(42, TipoNotificacionEmail.PEDIDO_TERMINADO));

        Pedido entregado = pedidoService.cambiarEstado(42, "entregado");
        assertEquals("entregado", entregado.getEstado());
        assertEquals(EstadoPedidoV3.ENTREGADO, entregado.getEstadoV3());

        Pedido cancelado = pedidoService.cambiarEstado(42, "cancelado");
        assertEquals("cancelado", cancelado.getEstado());
        assertEquals(EstadoPedidoV3.CANCELADO, cancelado.getEstadoV3());
    }

    @ParameterizedTest(name = "Estado Admin CA-02: Rechaza estado inválido ({0}) con 400 BAD_REQUEST")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "inventado"})
    @DisplayName("Estado Admin CA-02: cambiarEstado rechaza estados nulos, vacíos o desconocidos con 400")
    void shouldRejectInvalidEstadoWithBadRequest_whenAdminSendsUnknownStatus(String invalidStatus) {
        // ARRANGE
        PedidoService pedidoService = new PedidoService(
                mock(PedidoRepository.class),
                mock(ProductoRepository.class),
                mock(PagoRepository.class),
                mock(DisenoService.class),
                null
        );

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> pedidoService.cambiarEstado(42, invalidStatus)
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    @DisplayName("Estado Admin CA-03: confirmar() pasa pedido confirmado v3 a produccion sin volver a descontar stock")
    void shouldStartProductionWithoutDoubleDeductingStock_whenConfirmingAlreadyConfirmedV3Order() {
        // ARRANGE
        PedidoRepository pedidoRepository = mock(PedidoRepository.class);
        ProductoRepository productoRepository = mock(ProductoRepository.class);
        PedidoService pedidoService = new PedidoService(
                pedidoRepository, productoRepository, mock(PagoRepository.class), mock(DisenoService.class), null
        );

        Pedido pedido = new Pedido();
        pedido.setId(42);
        pedido.setEstado("confirmado");
        pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
        pedido.setStockDescontado(true);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        Pedido resultado = pedidoService.confirmar(42);

        // ASSERT
        assertEquals("produccion", resultado.getEstado());
        assertEquals(EstadoPedidoV3.EN_PRODUCCION, resultado.getEstadoV3());
        assertNotNull(resultado.getFechaInicioProduccion());
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Estado Admin CA-04: PUT /api/pedidos/{id}/estado actualiza y devuelve estado y estadoV3")
    void shouldExposePutEstadoEndpoint_whenPedidoControllerReceivesStatusChange() throws Exception {
        // ARRANGE
        PedidoService pedidoService = mock(PedidoService.class);
        Pedido actualizado = new Pedido();
        actualizado.setId(42);
        actualizado.setEstado("terminado");
        actualizado.setEstadoV3(EstadoPedidoV3.TERMINADO);
        when(pedidoService.cambiarEstado(42, "terminado")).thenReturn(actualizado);

        PedidoController controller = new PedidoController(
                mock(PedidoRepository.class),
                mock(ClienteRepository.class),
                mock(ProductoRepository.class),
                pedidoService,
                mock(DisenoService.class)
        );
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(put("/api/pedidos/42/estado")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"terminado\"}"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("terminado"))
                .andExpect(jsonPath("$.estadoV3").value("TERMINADO"));
    }

    @Test
    @DisplayName("Perfil Cliente CA-05: perfil.js normaliza estados v3/legados y calcula pasos de progreso 0..4")
    void shouldNormalizeStatesAndComputeProgressSteps_whenRunningPerfilJsInNode() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PERFIL_JS_PATH), "Debe existir static/js/perfil.js");
        String script = """
                const assert = require('assert');
                const Perfil = require(process.argv[2]);

                assert.strictEqual(Perfil.normalizarEstadoPerfil({ estado: 'EN_PRODUCCION' }), 'produccion');
                assert.strictEqual(Perfil.normalizarEstadoPerfil({ estado: '', estadoV3: 'TERMINADO' }), 'terminado');
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('pendiente'), 1);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('confirmado'), 1);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('produccion'), 2);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('en_produccion'), 2);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('terminado'), 3);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('entregado'), 4);
                assert.strictEqual(Perfil.obtenerPasoProgresoPedido('cancelado'), 0);
                """;

        // ACT
        Path tempScript = Files.createTempFile("mz-perfil-estado-", ".cjs");
        try {
            Files.writeString(tempScript, script);
            ProcessBuilder pb = new ProcessBuilder("node", tempScript.toString(), PERFIL_JS_PATH.toString());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();

            // ASSERT
            assertEquals(0, exitCode, "Fallo en helpers de perfil.js: " + output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    @Test
    @DisplayName("UI Admin/Perfil CA-06: HTML, JS y CSS integran selector de estado, barra <progress> y recarga sin caché")
    void shouldWireAdminStatusSelectorAndPerfilProgressBar_whenInspectingFrontendFiles() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PANELES_DETALLE_HTML));
        assertTrue(Files.exists(PEDIDOS_JS_PATH));
        assertTrue(Files.exists(DASHBOARD_JS_PATH));
        assertTrue(Files.exists(PERFIL_JS_PATH));
        assertTrue(Files.exists(PERFIL_CSS_PATH));

        // ACT
        String panelesHtml = Files.readString(PANELES_DETALLE_HTML);
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH);
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH);
        String perfilJs = Files.readString(PERFIL_JS_PATH);
        String perfilCss = Files.readString(PERFIL_CSS_PATH);

        // ASSERT
        assertTrue(panelesHtml.contains("id=\"pedidoEstadoSelect\""),
                "paneles-detalle.html debe incluir #pedidoEstadoSelect");
        assertTrue(panelesHtml.contains("id=\"pedidoEstadoGuardarBtn\""),
                "paneles-detalle.html debe incluir #pedidoEstadoGuardarBtn");
        assertTrue(pedidosJs.contains("pedidoEstadoGuardarBtn"),
                "pedidos.js debe enlazar #pedidoEstadoGuardarBtn");
        assertTrue(pedidosJs.contains("/estado"),
                "pedidos.js debe llamar a /api/pedidos/{id}/estado");
        assertTrue(pedidosJs.contains("confirmado"),
                "pedidos.js debe contemplar pedidos en estado confirmado");
        assertTrue(dashboardJs.contains("confirmado:") && dashboardJs.contains("en_produccion:"),
                "dashboard.js debe mapear etiquetas confirmado y en_produccion");
        assertTrue(perfilJs.contains("pedido-progress-bar") && perfilJs.contains("<progress"),
                "perfil.js debe renderizar la barra nativa <progress class=\"pedido-progress-bar\">");
        assertTrue(perfilJs.contains("visibilitychange") && perfilJs.contains("cache: 'no-store'"),
                "perfil.js debe refrescar pedidos sin caché al volver a la pestaña");
        assertTrue(perfilCss.contains("::-webkit-progress-value") && perfilCss.contains("::-moz-progress-bar"),
                "perfil.css debe estilar ::-webkit-progress-value y ::-moz-progress-bar");
        assertFalse(perfilCss.contains("::-webkit-progress-value,\r\n") && perfilCss.contains("::-webkit-progress-value,\n"),
                "perfil.css no debe agrupar pseudo-elementos -webkit- y -moz- en la misma regla");
    }

    @Test
    @DisplayName("Pedidos UI CA-07: Unifica 'Pago pendiente' dentro de 'Pendiente' en filtro y etiquetas")
    void shouldUnifyPagoPendienteIntoPendiente_whenInspectingPedidosHtmlAndDashboardJs() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PEDIDOS_HTML_PATH), "Debe existir admin/secciones/pedidos.html");
        assertTrue(Files.exists(DASHBOARD_JS_PATH), "Debe existir static/js/dashboard.js");

        // ACT
        String pedidosHtml = Files.readString(PEDIDOS_HTML_PATH);
        String dashboardJs = Files.readString(DASHBOARD_JS_PATH);

        // ASSERT
        assertTrue(pedidosHtml.contains("data-estado=\"pendiente\""),
                "pedidos.html debe mantener el filtro data-estado=\"pendiente\"");
        assertFalse(pedidosHtml.contains("data-estado=\"pendiente_pago\""),
                "pedidos.html no debe mostrar filtro separado data-estado=\"pendiente_pago\"");
        assertFalse(pedidosHtml.contains(">Pago pendiente<"),
                "pedidos.html no debe mostrar el botón 'Pago pendiente'");
        assertTrue(dashboardJs.contains("pendiente_pago: 'Pendiente'"),
                "dashboard.js debe mapear pendiente_pago a 'Pendiente'");
        assertFalse(dashboardJs.contains("'Pago pendiente'"),
                "dashboard.js no debe usar la etiqueta 'Pago pendiente'");
    }

    @Test
    @DisplayName("Pedidos UI CA-08: Filtra pedidos por confirmar bajo Pendiente y formatea Saldo pendiente como %/monto")
    void shouldFilterUnifiedPendienteOrdersAndFormatSaldoWithPercentage_whenRunningPedidosJsInNode() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PEDIDOS_JS_PATH), "Debe existir static/js/pedidos.js");
        String script = """
                const assert = require('assert');
                const Pedidos = require(process.argv[2]);

                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('pendiente_pago', 'pendiente'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('pendiente_sena', 'pendiente'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('pendiente', 'pendiente'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('confirmado', 'pendiente'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('senado', 'pendiente'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('pendiente_pago', 'todos'), true);
                assert.strictEqual(Pedidos.coincideFiltroEstadoPedido('produccion', 'pendiente'), false);

                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(5000, 10000), '50%/5.000');
                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(10000, 10000), '100%/10.000');
                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(2500, 10000), '25%/2.500');
                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(0, 10000), '');
                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(10, 100000), '1%/10');
                assert.strictEqual(Pedidos.formatearSaldoPendienteTabla(5000, 0), '100%/5.000');
                """;

        // ACT
        Path tempScript = Files.createTempFile("mz-pedidos-ui-", ".cjs");
        try {
            Files.writeString(tempScript, script);
            ProcessBuilder pb = new ProcessBuilder("node", tempScript.toString(), PEDIDOS_JS_PATH.toString());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();

            // ASSERT
            assertEquals(0, exitCode, "Fallo en helpers de pedidos.js: " + output);
        } finally {
            Files.deleteIfExists(tempScript);
        }
    }

    @Test
    @DisplayName("Fecha Entrega CA-09: actualizarFechaEntrega guarda ISO LocalDate y permite limpiar a null")
    void shouldUpdateAndClearFechaEntrega_whenAdminCallsActualizarFechaEntrega() {
        // ARRANGE
        PedidoRepository pedidoRepository = mock(PedidoRepository.class);
        PedidoService pedidoService = new PedidoService(
                pedidoRepository,
                mock(ProductoRepository.class),
                mock(PagoRepository.class),
                mock(DisenoService.class),
                null
        );
        Pedido pedido = new Pedido();
        pedido.setId(42);
        pedido.setEstado("confirmado");
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        Pedido conFecha = pedidoService.actualizarFechaEntrega(42, "2026-12-20");
        LocalDate guardada = conFecha.getFechaEntrega();
        Pedido sinFecha = pedidoService.actualizarFechaEntrega(42, "");

        // ASSERT
        assertEquals(LocalDate.of(2026, 12, 20), guardada);
        assertNull(sinFecha.getFechaEntrega());
    }

    @Test
    @DisplayName("Fecha Entrega CA-10: actualizarFechaEntrega rechaza formatos inválidos con 400 BAD_REQUEST")
    void shouldRejectMalformedFechaEntregaWithBadRequest_whenFormatIsInvalid() {
        // ARRANGE
        PedidoRepository pedidoRepository = mock(PedidoRepository.class);
        PedidoService pedidoService = new PedidoService(
                pedidoRepository,
                mock(ProductoRepository.class),
                mock(PagoRepository.class),
                mock(DisenoService.class),
                null
        );
        Pedido pedido = new Pedido();
        pedido.setId(42);
        when(pedidoRepository.findByIdForUpdate(42)).thenReturn(Optional.of(pedido));

        // ACT & ASSERT
        ResponseStatusException exDmy = assertThrows(
                ResponseStatusException.class,
                () -> pedidoService.actualizarFechaEntrega(42, "20-12-2026")
        );
        ResponseStatusException exTxt = assertThrows(
                ResponseStatusException.class,
                () -> pedidoService.actualizarFechaEntrega(42, "no-es-fecha")
        );
        assertEquals(HttpStatus.BAD_REQUEST, exDmy.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, exTxt.getStatusCode());
    }

    @Test
    @DisplayName("Fecha Entrega CA-11: PUT /api/pedidos/{id}/fecha-entrega actualiza y devuelve fechaEntrega ISO")
    void shouldExposePutFechaEntregaEndpoint_whenPedidoControllerReceivesDateUpdate() throws Exception {
        // ARRANGE
        PedidoService pedidoService = mock(PedidoService.class);
        Pedido actualizado = new Pedido();
        actualizado.setId(42);
        actualizado.setFechaEntrega(LocalDate.of(2026, 12, 20));
        when(pedidoService.actualizarFechaEntrega(42, "2026-12-20")).thenReturn(actualizado);

        PedidoController controller = new PedidoController(
                mock(PedidoRepository.class),
                mock(ClienteRepository.class),
                mock(ProductoRepository.class),
                pedidoService,
                mock(DisenoService.class)
        );
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();

        // ACT
        ResultActions result = mockMvc.perform(put("/api/pedidos/42/fecha-entrega")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fechaEntrega\":\"2026-12-20\"}"));

        // ASSERT
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaEntrega").value("2026-12-20"));
    }

    @Test
    @DisplayName("Fecha Entrega CA-12: pedidos.js y admin.css incluyen input date editable dentro del detalle del pedido")
    void shouldRenderInteractiveFechaEntregaInputInPedidosDrawer_whenInspectingPedidosJsAndCss() throws Exception {
        // ARRANGE
        assertTrue(Files.exists(PEDIDOS_JS_PATH));
        assertTrue(Files.exists(ADMIN_CSS_PATH));

        // ACT
        String pedidosJs = Files.readString(PEDIDOS_JS_PATH);
        String adminCss = Files.readString(ADMIN_CSS_PATH);

        // ASSERT
        assertTrue(pedidosJs.contains("pedidoFechaEntregaForm"),
                "pedidos.js debe renderizar #pedidoFechaEntregaForm");
        assertTrue(pedidosJs.contains("pedidoFechaEntregaInput"),
                "pedidos.js debe renderizar #pedidoFechaEntregaInput");
        assertTrue(pedidosJs.contains("type=\"date\""),
                "pedidos.js debe usar input nativo type=\"date\"");
        assertTrue(pedidosJs.contains("/fecha-entrega"),
                "pedidos.js debe guardar mediante PUT /api/pedidos/{id}/fecha-entrega");
        assertTrue(adminCss.contains(".drawer-date-control"),
                "admin.css debe definir estilos .drawer-date-control");
    }
}
