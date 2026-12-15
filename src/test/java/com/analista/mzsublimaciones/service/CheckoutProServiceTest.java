package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProItemRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProRequest;
import com.analista.mzsublimaciones.dto.response.CheckoutProResponse;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.dto.response.CotizacionItemInterno;
import com.analista.mzsublimaciones.dto.response.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.dto.response.MpPreferenciaCreada;
import com.analista.mzsublimaciones.dto.request.MpPreferenciaRequest;
import com.analista.mzsublimaciones.dto.response.SaldoPreferenciaResponse;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.CaraDiseno;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.FormaEntrega;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Rol;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoPago;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.TramoSublimacion;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link CheckoutProService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-02, CA-03 and Business Rules RN-01, RN-02 of [M05].
 */
@ExtendWith(MockitoExtension.class)
class CheckoutProServiceTest {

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
    private MercadoPagoCheckoutProClient mpClient;

    private CheckoutProService checkoutProService;

    @BeforeEach
    void setUp() {
        checkoutProService = new CheckoutProService(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                mpClient
        );
    }

    @Test
    @DisplayName("CA-02 / RN-01: Checkout físico Seña 50% persiste snapshot BigDecimal y archivos FRENTE/ESPALDA sin descontar stock")
    void shouldCreatePendingPhysicalOrderWithArchivosAndDepositPreferenceWithoutDeductingStock_whenSena50Requested() {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);

        CheckoutProItemRequest itemReq = new CheckoutProItemRequest(
                10,
                4L,
                80L,
                TecnicaEstampado.SUBLIMACION,
                3,
                "M",
                "Blanco",
                "Logo adelante y frase atrás",
                List.of(
                        new CheckoutArchivoRequest(
                                CaraDiseno.FRENTE,
                                "private/disenos-clientes/frente.png",
                                "frente.png",
                                "image/png",
                                204800L
                        ),
                        new CheckoutArchivoRequest(
                                CaraDiseno.ESPALDA,
                                "private/disenos-clientes/espalda.pdf",
                                "espalda.pdf",
                                "application/pdf",
                                512000L
                        )
                )
        );
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                FormaEntrega.RETIRO,
                null,
                "Retiro por taller",
                List.of(itemReq)
        );

        CotizacionItemInterno itemInterno = crearItemCotizado(
                10,
                "Remera Modal Premium",
                TipoProducto.FISICO_PERSONALIZADO,
                CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION,
                4L,
                "Frente + espalda",
                "30x40 cm",
                80L,
                3,
                true,
                true,
                new BigDecimal("15000.00"),
                new BigDecimal("11840.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacionInterna(
                List.of(itemInterno),
                new BigDecimal("45000.00"),
                new BigDecimal("35520.00"),
                new BigDecimal("9480.00"),
                new BigDecimal("22500.00"),
                new BigDecimal("22500.00")
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido saved = invocation.getArgument(0);
            if (saved.getId() == 0) {
                saved.setId(101);
            }
            return saved;
        });
        when(mpClient.crearPreferencia(any(MpPreferenciaRequest.class)))
                .thenReturn(new MpPreferenciaCreada("PREF-101", "https://mp.test/init/101"));

        // ACT
        CheckoutProResponse response = checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com");

        // ASSERT
        assertNotNull(response);
        assertEquals(101, response.pedidoId());
        assertFalse(response.codigo().isBlank());
        assertEquals(EstadoPedidoV3.PENDIENTE_SENA, response.estadoV3());
        assertEquals(new BigDecimal("45000.00"), response.total());
        assertEquals(new BigDecimal("22500.00"), response.montoACobrar());
        assertEquals(TipoPago.SENA_50, response.tipoPago());
        assertEquals("PREF-101", response.preferenceId());
        assertEquals("https://mp.test/init/101", response.initPoint());

        ArgumentCaptor<Pedido> pedidoCaptor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(pedidoCaptor.capture());
        Pedido pedidoGuardado = pedidoCaptor.getAllValues().get(pedidoCaptor.getAllValues().size() - 1);
        assertEquals(CanalPedido.WEB, pedidoGuardado.getCanal());
        assertEquals(EstadoPedidoV3.PENDIENTE_SENA, pedidoGuardado.getEstadoV3());
        assertEquals(new BigDecimal("45000.00"), pedidoGuardado.getTotalDecimal());
        assertEquals(new BigDecimal("35520.00"), pedidoGuardado.getCostoTotal());
        assertEquals(new BigDecimal("9480.00"), pedidoGuardado.getGananciaEstimada());
        assertEquals(new BigDecimal("0.00"), pedidoGuardado.getMontoPagado());
        assertEquals(new BigDecimal("45000.00"), pedidoGuardado.getSaldoPendiente());
        assertFalse(pedidoGuardado.isStockDescontado());
        assertFalse(pedidoGuardado.isRequiereReposicion());
        assertEquals("PREF-101", pedidoGuardado.getMpPreferenceId());
        assertFalse(pedidoGuardado.getCodigo().isBlank());
        assertEquals(1, pedidoGuardado.getItems().size());

        PedidoItem itemGuardado = pedidoGuardado.getItems().get(0);
        assertEquals(4L, itemGuardado.getTarifaEstampadoId());
        assertEquals(80L, itemGuardado.getInsumoBaseId());
        assertEquals(TecnicaEstampado.SUBLIMACION, itemGuardado.getTecnicaAplicada());
        assertEquals(new BigDecimal("15000.00"), itemGuardado.getPrecioUnitarioAplicado());
        assertEquals(new BigDecimal("11840.00"), itemGuardado.getCostoUnitarioAplicado());
        assertEquals(new BigDecimal("45000.00"), itemGuardado.getSubtotalDecimal());
        assertFalse(itemGuardado.isDescargaHabilitada());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DetallePedidoArchivo>> archivosCaptor = ArgumentCaptor.forClass(List.class);
        verify(archivoRepository).saveAll(archivosCaptor.capture());
        List<DetallePedidoArchivo> archivosGuardados = archivosCaptor.getValue();
        assertEquals(2, archivosGuardados.size());
        assertTrue(archivosGuardados.stream().anyMatch(a ->
                a.getCara() == CaraDiseno.FRENTE && "private/disenos-clientes/frente.png".equals(a.getStorageKey())));
        assertTrue(archivosGuardados.stream().anyMatch(a ->
                a.getCara() == CaraDiseno.ESPALDA && "private/disenos-clientes/espalda.pdf".equals(a.getStorageKey())));

        ArgumentCaptor<MpPreferenciaRequest> prefCaptor = ArgumentCaptor.forClass(MpPreferenciaRequest.class);
        verify(mpClient).crearPreferencia(prefCaptor.capture());
        assertEquals(new BigDecimal("22500.00"), prefCaptor.getValue().monto());
        assertEquals(TipoPago.SENA_50, prefCaptor.getValue().tipoPago());
        assertEquals("ana@correo.com", prefCaptor.getValue().payerEmail());
    }

    @ParameterizedTest(name = "CA-02 / RN-02: {0} con {1} genera estado {2} y preferencia por {3}")
    @CsvSource({
            "DIGITAL_PURO, TOTAL_100, PENDIENTE_PAGO, 20000.00",
            "MIXTO, SENA_50, PENDIENTE_SENA, 10000.00",
            "MIXTO, TOTAL_100, PENDIENTE_SENA, 20000.00"
    })
    @DisplayName("CA-02 / RN-02: Permite TOTAL_100 en Digital Puro y elección libre SENA_50 o TOTAL_100 en Mixto")
    void shouldAllowSena50OrTotal100AcrossAllModalities_whenCheckoutRequested(
            String modalidad,
            TipoPago tipoPago,
            EstadoPedidoV3 expectedEstado,
            BigDecimal expectedMontoPreferencia
    ) {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);

        CheckoutProRequest request;
        CotizacionCarritoInterna cotizacion;
        if ("DIGITAL_PURO".equals(modalidad)) {
            request = new CheckoutProRequest(
                    tipoPago,
                    FormaEntrega.DIGITAL,
                    null,
                    null,
                    List.of(new CheckoutProItemRequest(
                            30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of()
                    ))
            );
            CotizacionItemInterno pack = crearItemCotizado(
                    30,
                    "Mega Pack Sublimación",
                    TipoProducto.DIGITAL_PACK,
                    CategoriaProducto.DIGITAL,
                    TecnicaEstampado.NONE,
                    null,
                    null,
                    null,
                    null,
                    1,
                    false,
                    false,
                    new BigDecimal("20000.00"),
                    new BigDecimal("0.00")
            );
            cotizacion = crearCotizacionInterna(
                    List.of(pack),
                    new BigDecimal("20000.00"),
                    new BigDecimal("0.00"),
                    new BigDecimal("20000.00"),
                    new BigDecimal("10000.00"),
                    new BigDecimal("10000.00")
            );
        } else {
            request = new CheckoutProRequest(
                    tipoPago,
                    FormaEntrega.RETIRO,
                    null,
                    null,
                    List.of(
                            new CheckoutProItemRequest(
                                    20, null, 90L, TecnicaEstampado.NONE, 1, "Único", "Blanco", null, List.of()
                            ),
                            new CheckoutProItemRequest(
                                    30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of()
                            )
                    )
            );
            CotizacionItemInterno taza = crearItemCotizado(
                    20,
                    "Taza Cerámica",
                    TipoProducto.FISICO_LISO,
                    CategoriaProducto.TAZA,
                    TecnicaEstampado.NONE,
                    null,
                    null,
                    null,
                    90L,
                    1,
                    false,
                    false,
                    new BigDecimal("12000.00"),
                    new BigDecimal("5000.00")
            );
            CotizacionItemInterno pack = crearItemCotizado(
                    30,
                    "Pack Escolar",
                    TipoProducto.DIGITAL_PACK,
                    CategoriaProducto.DIGITAL,
                    TecnicaEstampado.NONE,
                    null,
                    null,
                    null,
                    null,
                    1,
                    false,
                    false,
                    new BigDecimal("8000.00"),
                    new BigDecimal("0.00")
            );
            cotizacion = crearCotizacionInterna(
                    List.of(taza, pack),
                    new BigDecimal("20000.00"),
                    new BigDecimal("5000.00"),
                    new BigDecimal("15000.00"),
                    new BigDecimal("10000.00"),
                    new BigDecimal("10000.00")
            );
        }

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido saved = invocation.getArgument(0);
            if (saved.getId() == 0) {
                saved.setId(205);
            }
            return saved;
        });
        when(mpClient.crearPreferencia(any(MpPreferenciaRequest.class)))
                .thenReturn(new MpPreferenciaCreada("PREF-205", "https://mp.test/init/205"));

        // ACT
        CheckoutProResponse response = checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com");

        // ASSERT
        assertEquals(expectedEstado, response.estadoV3());
        assertEquals(expectedMontoPreferencia, response.montoACobrar());
        assertEquals(tipoPago, response.tipoPago());

        ArgumentCaptor<Pedido> pedidoCaptor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(pedidoCaptor.capture());
        Pedido pedidoGuardado = pedidoCaptor.getAllValues().get(pedidoCaptor.getAllValues().size() - 1);
        assertEquals(expectedEstado, pedidoGuardado.getEstadoV3());
        assertTrue(pedidoGuardado.getItems().stream().noneMatch(PedidoItem::isDescargaHabilitada));

        ArgumentCaptor<MpPreferenciaRequest> prefCaptor = ArgumentCaptor.forClass(MpPreferenciaRequest.class);
        verify(mpClient).crearPreferencia(prefCaptor.capture());
        assertEquals(expectedMontoPreferencia, prefCaptor.getValue().monto());
        assertEquals(tipoPago, prefCaptor.getValue().tipoPago());
    }

    @ParameterizedTest(name = "CA-02 / Validación: {0} -> 400 ({4})")
    @MethodSource("invalidCheckoutRequestsProvider")
    @DisplayName("CA-02 / RN-02: Rechaza con 400 BAD_REQUEST reglas de pago, envío sin dirección, claves inválidas y doble cara incompleta")
    void shouldRejectInvalidCheckoutRequest_whenBusinessRulesFail(
            String caso,
            CheckoutProRequest request,
            boolean cotizarRequerido,
            boolean requiereDosCaras,
            String expectedMessage
    ) {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        lenient().when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        lenient().when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));

        if (cotizarRequerido) {
            CotizacionItemInterno itemInterno = crearItemCotizado(
                    10,
                    "Remera Modal",
                    TipoProducto.FISICO_PERSONALIZADO,
                    CategoriaProducto.TEXTIL,
                    TecnicaEstampado.SUBLIMACION,
                    4L,
                    requiereDosCaras ? "Frente + espalda" : "Logo bolsillo",
                    "30x40 cm",
                    80L,
                    1,
                    true,
                    requiereDosCaras,
                    new BigDecimal("15000.00"),
                    new BigDecimal("11840.00")
            );
            CotizacionCarritoInterna cotizacion = crearCotizacionInterna(
                    List.of(itemInterno),
                    new BigDecimal("15000.00"),
                    new BigDecimal("11840.00"),
                    new BigDecimal("3160.00"),
                    new BigDecimal("7500.00"),
                    new BigDecimal("7500.00")
            );
            lenient().when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        }

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(pedidoRepository, mpClient);
    }

    @Test
    @DisplayName("Digital Puro exige TOTAL_100 y rechaza SENA_50 con HTTP 400 Bad Request")
    void shouldRejectSena50WithBadRequest_whenCartContainsOnlyDigitalPacks() {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.SENA_50,
                null,
                null,
                null,
                List.of(new CheckoutProItemRequest(
                        30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of()
                ))
        );
        CotizacionItemInterno pack = crearItemCotizado(
                30,
                "Pack PDF Sublimación",
                TipoProducto.DIGITAL_PACK,
                CategoriaProducto.DIGITAL,
                TecnicaEstampado.NONE,
                null,
                null,
                null,
                null,
                1,
                false,
                false,
                new BigDecimal("20000.00"),
                new BigDecimal("0.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacionInterna(
                List.of(pack),
                new BigDecimal("20000.00"),
                new BigDecimal("0.00"),
                new BigDecimal("20000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("10000.00")
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(
                "Los packs digitales requieren abonar el 100% del total para habilitar la descarga.",
                ex.getReason()
        );
        verifyNoInteractions(pedidoRepository, mpClient);
    }

    @Test
    @DisplayName("Digital Puro sin formaEntrega persiste formaEntrega='digital' y direccionEntrega=null")
    void shouldForceDigitalDeliveryAndNullAddress_whenCartContainsOnlyDigitalPacks() {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        CheckoutProRequest request = new CheckoutProRequest(
                TipoPago.TOTAL_100,
                null,
                "Av. Siempre Viva 742",
                null,
                List.of(new CheckoutProItemRequest(
                        30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of()
                ))
        );
        CotizacionItemInterno pack = crearItemCotizado(
                30,
                "Pack PDF Sublimación",
                TipoProducto.DIGITAL_PACK,
                CategoriaProducto.DIGITAL,
                TecnicaEstampado.NONE,
                null,
                null,
                null,
                null,
                1,
                false,
                false,
                new BigDecimal("20000.00"),
                new BigDecimal("0.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacionInterna(
                List.of(pack),
                new BigDecimal("20000.00"),
                new BigDecimal("0.00"),
                new BigDecimal("20000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("10000.00")
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(clienteRepository.findByUsuarioId(100L)).thenReturn(Optional.of(clienteAna));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido saved = invocation.getArgument(0);
            if (saved.getId() == 0) saved.setId(205);
            return saved;
        });
        when(mpClient.crearPreferencia(any(MpPreferenciaRequest.class)))
                .thenReturn(new MpPreferenciaCreada("PREF-205", "https://mp.test/init/205"));

        // ACT
        CheckoutProResponse response = checkoutProService.iniciarCheckoutWeb(request, "ana@correo.com");

        // ASSERT
        assertEquals(205, response.pedidoId());
        assertEquals(TipoPago.TOTAL_100, response.tipoPago());
        assertEquals(new BigDecimal("20000.00"), response.montoACobrar());

        ArgumentCaptor<Pedido> pedidoCaptor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(pedidoCaptor.capture());
        Pedido guardado = pedidoCaptor.getAllValues().get(pedidoCaptor.getAllValues().size() - 1);
        assertEquals("digital", guardado.getFormaEntrega());
        assertNull(guardado.getDireccionEntrega());
    }

    static Stream<Arguments> invalidCheckoutRequestsProvider() {
        CheckoutProItemRequest simplePhysicalItem = new CheckoutProItemRequest(
                10, 1L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of()
        );
        CheckoutProItemRequest badStorageKeyItem = new CheckoutProItemRequest(
                10,
                1L,
                80L,
                TecnicaEstampado.SUBLIMACION,
                1,
                "M",
                "Blanco",
                null,
                List.of(new CheckoutArchivoRequest(
                        CaraDiseno.UNICA,
                        "private/packs-digitales/hack.rar",
                        "hack.rar",
                        "application/vnd.rar",
                        1024L
                ))
        );
        CheckoutProItemRequest partialDoubleFaceItem = new CheckoutProItemRequest(
                10,
                4L,
                80L,
                TecnicaEstampado.SUBLIMACION,
                1,
                "M",
                "Blanco",
                null,
                List.of(new CheckoutArchivoRequest(
                        CaraDiseno.FRENTE,
                        "private/disenos-clientes/solo-frente.png",
                        "solo-frente.png",
                        "image/png",
                        102400L
                ))
        );

        return Stream.of(
                Arguments.of(
                        "tipoPago SALDO_RESTANTE en checkout inicial",
                        new CheckoutProRequest(TipoPago.SALDO_RESTANTE, FormaEntrega.RETIRO, null, null, List.of(simplePhysicalItem)),
                        false,
                        false,
                        "En el checkout inicial debés elegir Seña 50% o Total 100%"
                ),
                Arguments.of(
                        "envío sin dirección",
                        new CheckoutProRequest(TipoPago.SENA_50, FormaEntrega.ENVIO, "   ", null, List.of(simplePhysicalItem)),
                        false,
                        false,
                        "La dirección de envío es obligatoria"
                ),
                Arguments.of(
                        "storageKey fuera de private/disenos-clientes",
                        new CheckoutProRequest(TipoPago.SENA_50, FormaEntrega.RETIRO, null, null, List.of(badStorageKeyItem)),
                        false,
                        false,
                        "Clave de archivo de diseño inválida para checkout"
                ),
                Arguments.of(
                        "Frente + espalda con archivo parcial",
                        new CheckoutProRequest(TipoPago.SENA_50, FormaEntrega.RETIRO, null, null, List.of(partialDoubleFaceItem)),
                        true,
                        true,
                        "La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos"
                )
        );
    }

    @Test
    @DisplayName("CA-03 / RN-02: Genera preferencia MP para saldo restante del propietario por monto exacto pendiente")
    void shouldGenerateRemainingBalancePreferenceForOwner_whenOrderHasPendingBalance() {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        Pedido pedido = crearPedidoConSaldo(
                42,
                "MZ-2026-0042",
                clienteAna,
                EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("5000.00")
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(pedidoRepository.findById(42)).thenReturn(Optional.of(pedido));
        when(mpClient.crearPreferencia(any(MpPreferenciaRequest.class)))
                .thenReturn(new MpPreferenciaCreada("PREF-SALDO-42", "https://mp.test/saldo/42"));

        // ACT
        SaldoPreferenciaResponse response = checkoutProService.generarPreferenciaSaldoRestante(42, "ana@correo.com");

        // ASSERT
        assertNotNull(response);
        assertEquals(42, response.pedidoId());
        assertEquals("MZ-2026-0042", response.codigo());
        assertEquals(new BigDecimal("5000.00"), response.saldoPendiente());
        assertEquals("PREF-SALDO-42", response.preferenceId());
        assertEquals("https://mp.test/saldo/42", response.initPoint());

        ArgumentCaptor<MpPreferenciaRequest> prefCaptor = ArgumentCaptor.forClass(MpPreferenciaRequest.class);
        verify(mpClient).crearPreferencia(prefCaptor.capture());
        assertEquals(42, prefCaptor.getValue().pedidoId());
        assertEquals("MZ-2026-0042", prefCaptor.getValue().codigoPedido());
        assertEquals(new BigDecimal("5000.00"), prefCaptor.getValue().monto());
        assertEquals(TipoPago.SALDO_RESTANTE, prefCaptor.getValue().tipoPago());
    }

    @Test
    @DisplayName("CA-03 / Anti-IDOR: Rechaza con 403 FORBIDDEN si otro cliente intenta generar preferencia de saldo")
    void shouldRejectRemainingBalancePreferenceWithForbidden_whenUserIsNotOrderOwner() {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        Usuario intruso = crearUsuario(200L, "Carlos Intruso", "intruso@correo.com", Rol.CLIENTE);

        Pedido pedido = crearPedidoConSaldo(
                42,
                "MZ-2026-0042",
                clienteAna,
                EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("5000.00")
        );

        when(usuarioRepository.findByEmail("intruso@correo.com")).thenReturn(Optional.of(intruso));
        when(pedidoRepository.findById(42)).thenReturn(Optional.of(pedido));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.generarPreferenciaSaldoRestante(42, "intruso@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("No tenés permiso para operar sobre este pedido", ex.getReason());
        verifyNoInteractions(mpClient);
    }

    @ParameterizedTest(name = "CA-03: Pedido en {0} responde 409 CONFLICT")
    @MethodSource("nonPayableBalanceOrdersProvider")
    @DisplayName("CA-03: Rechaza con 409 CONFLICT preferencia de saldo si el pedido está saldado, cancelado o sin pago inicial")
    void shouldRejectRemainingBalancePreferenceWithConflict_whenOrderAlreadyPaidOrNotEligible(
            String escenario,
            EstadoPedidoV3 estadoV3,
            BigDecimal montoPagado,
            BigDecimal saldoPendiente,
            String expectedMessage
    ) {
        // ARRANGE
        Usuario usuarioAna = crearUsuario(100L, "Ana Pérez", "ana@correo.com", Rol.CLIENTE);
        Cliente clienteAna = crearCliente(10, usuarioAna);
        Pedido pedido = crearPedidoConSaldo(
                42,
                "MZ-2026-0042",
                clienteAna,
                estadoV3,
                new BigDecimal("10000.00"),
                montoPagado,
                saldoPendiente
        );

        when(usuarioRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(usuarioAna));
        when(pedidoRepository.findById(42)).thenReturn(Optional.of(pedido));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutProService.generarPreferenciaSaldoRestante(42, "ana@correo.com")
        );

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(mpClient);
    }

    static Stream<Arguments> nonPayableBalanceOrdersProvider() {
        return Stream.of(
                Arguments.of(
                        "saldado al 100%",
                        EstadoPedidoV3.PAGADO_DISPONIBLE,
                        new BigDecimal("10000.00"),
                        new BigDecimal("0.00"),
                        "El pedido ya se encuentra saldado al 100%"
                ),
                Arguments.of(
                        "cancelado",
                        EstadoPedidoV3.CANCELADO,
                        new BigDecimal("5000.00"),
                        new BigDecimal("5000.00"),
                        "No se puede generar preferencia de saldo sobre un pedido cancelado o sin pago inicial"
                ),
                Arguments.of(
                        "sin pago inicial",
                        EstadoPedidoV3.PENDIENTE_PAGO,
                        new BigDecimal("0.00"),
                        new BigDecimal("10000.00"),
                        "No se puede generar preferencia de saldo sobre un pedido cancelado o sin pago inicial"
                )
        );
    }

    private Usuario crearUsuario(Long id, String nombre, String email, Rol rol) {
        Usuario u = new Usuario(nombre, email, "hash", rol);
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

    private CotizacionItemInterno crearItemCotizado(
            int productoId,
            String nombreProducto,
            TipoProducto tipoProducto,
            CategoriaProducto categoria,
            TecnicaEstampado tecnica,
            Long tarifaId,
            String nombreEstampa,
            String medidaCm,
            Long insumoBaseId,
            int cantidad,
            boolean acumulaSublimacion,
            boolean requiereDosCaras,
            BigDecimal precioUnitarioAplicado,
            BigDecimal costoUnitarioAplicado
    ) {
        BigDecimal qty = BigDecimal.valueOf(cantidad);
        BigDecimal subtotal = precioUnitarioAplicado.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal costoSubtotal = costoUnitarioAplicado.multiply(qty).setScale(2, RoundingMode.HALF_UP);

        CotizacionItemPublicoDto publico = new CotizacionItemPublicoDto(
                productoId,
                nombreProducto,
                tipoProducto,
                categoria,
                tecnica,
                tarifaId,
                nombreEstampa,
                medidaCm,
                insumoBaseId,
                "M",
                "Blanco",
                cantidad,
                acumulaSublimacion,
                requiereDosCaras,
                precioUnitarioAplicado,
                precioUnitarioAplicado,
                new BigDecimal("0.00"),
                subtotal,
                false
        );
        return new CotizacionItemInterno(publico, costoUnitarioAplicado, costoSubtotal);
    }

    private CotizacionCarritoInterna crearCotizacionInterna(
            List<CotizacionItemInterno> itemsInternos,
            BigDecimal total,
            BigDecimal costoTotal,
            BigDecimal gananciaEstimada,
            BigDecimal montoSena50,
            BigDecimal saldoRestanteConSena50
    ) {
        List<CotizacionItemPublicoDto> itemsPublicos = itemsInternos.stream()
                .map(CotizacionItemInterno::publico)
                .toList();
        int totalUnidades = itemsPublicos.stream().mapToInt(CotizacionItemPublicoDto::cantidad).sum();
        int totalSub = itemsPublicos.stream()
                .filter(CotizacionItemPublicoDto::acumulaSublimacion)
                .mapToInt(CotizacionItemPublicoDto::cantidad)
                .sum();

        CotizacionCarritoPublicaResponse resumen = new CotizacionCarritoPublicaResponse(
                itemsPublicos,
                totalUnidades,
                totalSub,
                totalSub > 0 ? TramoSublimacion.TRAMO_1_MINORISTA : TramoSublimacion.NINGUNO,
                0,
                null,
                "Cotización válida",
                new BigDecimal("0.00"),
                total,
                montoSena50,
                saldoRestanteConSena50
        );
        return new CotizacionCarritoInterna(
                itemsInternos,
                resumen,
                total,
                costoTotal,
                gananciaEstimada,
                montoSena50,
                saldoRestanteConSena50
        );
    }

    private Pedido crearPedidoConSaldo(
            int id,
            String codigo,
            Cliente cliente,
            EstadoPedidoV3 estadoV3,
            BigDecimal total,
            BigDecimal montoPagado,
            BigDecimal saldoPendiente
    ) {
        Pedido p = new Pedido();
        p.setId(id);
        p.setCodigo(codigo);
        p.setCliente(cliente);
        p.setCanal(CanalPedido.WEB);
        p.setEstadoV3(estadoV3);
        p.setTotalDecimal(total);
        p.setMontoPagado(montoPagado);
        p.setSaldoPendiente(saldoPendiente);
        p.setMonto(total.doubleValue());
        p.setSaldoRestante(saldoPendiente.doubleValue());
        p.setPagado(saldoPendiente.compareTo(BigDecimal.ZERO) == 0);
        return p;
    }
}
