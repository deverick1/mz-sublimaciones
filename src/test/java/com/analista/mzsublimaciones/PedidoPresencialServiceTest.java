package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutProItemRequest;
import com.analista.mzsublimaciones.Dto.ClienteMostradorRequest;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionItemInterno;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.PedidoOperativoResponse;
import com.analista.mzsublimaciones.Dto.PedidoPresencialRequest;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.FormaEntrega;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MetodoPago;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.TramoSublimacion;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.PedidoPresencialService;
import com.analista.mzsublimaciones.Service.PricingEngineService;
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
 * Unit test suite for {@link PedidoPresencialService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-04 and RNF01/RNF04 of [M06].
 */
@ExtendWith(MockitoExtension.class)
class PedidoPresencialServiceTest {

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
    private PagoRepository pagoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InsumoBaseRepository insumoBaseRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    private PedidoPresencialService service;

    @BeforeEach
    void setUp() {
        service = new PedidoPresencialService(
                pricingEngineService,
                usuarioRepository,
                clienteRepository,
                pedidoRepository,
                archivoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository
        );
    }

    @Test
    @DisplayName("CA-01/CA-02/CA-04: ADMIN crea pedido presencial con cliente nuevo, seña 50% EFECTIVO, descuento stock y costos visibles")
    void shouldCreatePhysicalPresencialOrderWithNewClientCashDepositAndAdminCosts_whenAdminRegisters() {
        // ARRANGE
        Usuario admin = crearUsuario(1L, "Admin Mostrador", "admin@mz.com", Rol.ADMIN);
        Producto remera = crearProducto(10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca M", 10);

        PedidoPresencialRequest request = new PedidoPresencialRequest(
                null,
                new ClienteMostradorRequest("Lucía", "Gómez", "3624001122", "lucia@correo.com", "Av. Sarmiento 123"),
                FormaEntrega.RETIRO,
                null,
                "Retira viernes",
                MetodoPago.EFECTIVO,
                new BigDecimal("15000.00"),
                null,
                List.of(new CheckoutProItemRequest(
                        10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 2, "M", "Blanco", "Diseño pecho", List.of()
                ))
        );

        CotizacionItemInterno itemInterno = crearItemCotizado(
                10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO, CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION, 4L, "Hoja A4", 80L, 2,
                new BigDecimal("15000.00"), new BigDecimal("9000.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacion(
                List.of(itemInterno),
                new BigDecimal("30000.00"),
                new BigDecimal("18000.00"),
                new BigDecimal("12000.00"),
                new BigDecimal("15000.00")
        );

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            c.setId(55);
            return c;
        });
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) {
                p.setId(401);
            }
            return p;
        });
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));

        // ACT
        PedidoOperativoResponse response = service.registrarPedidoPresencial(request, "admin@mz.com");

        // ASSERT
        assertNotNull(response);
        assertEquals(401, response.pedidoId());
        assertEquals(CanalPedido.PRESENCIAL, response.canal());
        assertEquals(EstadoPedidoV3.CONFIRMADO, response.estadoV3());
        assertEquals(new BigDecimal("30000.00"), response.total());
        assertEquals(new BigDecimal("18000.00"), response.costoTotal());
        assertEquals(new BigDecimal("12000.00"), response.gananciaEstimada());
        assertEquals(new BigDecimal("15000.00"), response.montoPagado());
        assertEquals(new BigDecimal("15000.00"), response.saldoPendiente());
        assertFalse(response.pagado());
        assertTrue(response.stockDescontado());
        assertFalse(response.requiereReposicion());
        assertEquals(1L, response.registradoPorId());
        assertEquals(new BigDecimal("9000.00"), response.items().get(0).costoUnitarioAplicado());

        ArgumentCaptor<Cliente> clienteCaptor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(clienteCaptor.capture());
        assertNull(clienteCaptor.getValue().getUsuario());
        assertEquals("Lucía", clienteCaptor.getValue().getNombre());

        ArgumentCaptor<Pago> pagoCaptor = ArgumentCaptor.forClass(Pago.class);
        verify(pagoRepository).save(pagoCaptor.capture());
        Pago pago = pagoCaptor.getValue();
        assertEquals("EFECTIVO", pago.getMetodo());
        assertEquals(TipoPago.SENA_50, pago.getTipoPago());
        assertEquals("Mostrador", pago.getCanalRecepcion());
        assertEquals(1L, pago.getRegistradoPorId());
        assertEquals(new BigDecimal("15000.00"), pago.getMontoDecimal());

        assertEquals(8, insumo.getStockActual());
        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        MovimientoStock mov = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.VENTA, mov.getTipo());
        assertEquals(-2, mov.getCantidadDelta());
        assertEquals(8, mov.getStockResultante());
        assertEquals(admin, mov.getUsuario());
    }

    @Test
    @DisplayName("CA-03 / CA-04 / RNF01: EMPLEADO opera con stock 'A Producir' (negativo) sin recibir costos ni ganancias")
    void shouldHideCostsAndProfitsAndAllowNegativeStockAProducir_whenEmpleadoRegistersPresencialOrder() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Mostrador", "empleado@mz.com", Rol.EMPLEADO);
        Cliente clienteExistente = crearCliente(15, "Carlos", "Vera");
        Producto remera = crearProducto(10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca L", 1);

        PedidoPresencialRequest request = new PedidoPresencialRequest(
                15,
                null,
                FormaEntrega.RETIRO,
                null,
                null,
                MetodoPago.MERCADO_PAGO,
                new BigDecimal("25000.00"),
                "QR-LOCAL-01",
                List.of(new CheckoutProItemRequest(
                        10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 4, "L", "Blanco", null, List.of()
                ))
        );

        CotizacionItemInterno itemInterno = crearItemCotizado(
                10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO, CategoriaProducto.TEXTIL,
                TecnicaEstampado.SUBLIMACION, 4L, "Hoja A4", 80L, 4,
                new BigDecimal("10000.00"), new BigDecimal("6000.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacion(
                List.of(itemInterno),
                new BigDecimal("40000.00"),
                new BigDecimal("24000.00"),
                new BigDecimal("16000.00"),
                new BigDecimal("20000.00")
        );

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(clienteRepository.findById(15)).thenReturn(Optional.of(clienteExistente));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) {
                p.setId(402);
            }
            return p;
        });
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));

        // ACT
        PedidoOperativoResponse response = service.registrarPedidoPresencial(request, "empleado@mz.com");

        // ASSERT
        assertEquals(-3, insumo.getStockActual());
        assertTrue(response.requiereReposicion());
        assertTrue(response.stockDescontado());
        assertEquals(2L, response.registradoPorId());
        assertEquals(new BigDecimal("25000.00"), response.montoPagado());
        assertEquals(new BigDecimal("15000.00"), response.saldoPendiente());
        assertNull(response.costoTotal());
        assertNull(response.gananciaEstimada());
        assertNull(response.items().get(0).costoUnitarioAplicado());
    }

    @ParameterizedTest(name = "CA-03: Digital puro presencial abonando {0} pasa a {1} (descargaHabilitada={4})")
    @CsvSource({
            "5000.00, SENADO, 5000.00, false, false",
            "10000.00, PAGADO_DISPONIBLE, 0.00, true, true"
    })
    @DisplayName("CA-03: Pedido presencial Digital Puro bloquea descarga en SENADO (50%) y habilita en PAGADO_DISPONIBLE (100%)")
    void shouldApplyDepositOrFullPaymentRulesForDigitalPack_whenPresencialOrderIsDigitalOnly(
            BigDecimal montoAbonado,
            EstadoPedidoV3 expectedEstado,
            BigDecimal expectedSaldo,
            boolean expectedPagado,
            boolean expectedDescarga
    ) {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Mostrador", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(15, "Carlos", "Vera");
        Producto pack = crearProducto(30, "Mega Pack Escolar", TipoProducto.DIGITAL_PACK);

        PedidoPresencialRequest request = new PedidoPresencialRequest(
                15,
                null,
                FormaEntrega.DIGITAL,
                null,
                null,
                MetodoPago.EFECTIVO,
                montoAbonado,
                null,
                List.of(new CheckoutProItemRequest(
                        30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of()
                ))
        );

        CotizacionItemInterno itemPack = crearItemCotizado(
                30, "Mega Pack Escolar", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                TecnicaEstampado.NONE, null, null, null, 1,
                new BigDecimal("10000.00"), new BigDecimal("0.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacion(
                List.of(itemPack),
                new BigDecimal("10000.00"),
                new BigDecimal("0.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("5000.00")
        );

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(clienteRepository.findById(15)).thenReturn(Optional.of(cliente));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) {
                p.setId(403);
            }
            return p;
        });
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));

        // ACT
        PedidoOperativoResponse response = service.registrarPedidoPresencial(request, "empleado@mz.com");

        // ASSERT
        assertEquals(expectedEstado, response.estadoV3());
        assertEquals(expectedSaldo, response.saldoPendiente());
        assertEquals(expectedPagado, response.pagado());
        assertEquals(expectedDescarga, response.items().get(0).descargaHabilitada());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-03: Pedido presencial Mixto abonado al 100% confirma taller, descuenta stock una vez y habilita pack digital")
    void shouldDeductStockOnceAndUnlockDigitalItemOnlyWhenPaidInFull_whenMixedPresencialOrderIsTotal100() {
        // ARRANGE
        Usuario admin = crearUsuario(1L, "Admin", "admin@mz.com", Rol.ADMIN);
        Cliente cliente = crearCliente(15, "Carlos", "Vera");
        Producto taza = crearProducto(20, "Taza Cerámica", TipoProducto.FISICO_LISO);
        Producto pack = crearProducto(30, "Mega Pack", TipoProducto.DIGITAL_PACK);
        InsumoBase insumoTaza = crearInsumoBase(90L, "Taza Blanca", 12);

        PedidoPresencialRequest request = new PedidoPresencialRequest(
                15,
                null,
                FormaEntrega.RETIRO,
                null,
                null,
                MetodoPago.EFECTIVO,
                new BigDecimal("25000.00"),
                null,
                List.of(
                        new CheckoutProItemRequest(20, null, 90L, TecnicaEstampado.NONE, 1, null, "Blanco", null, List.of()),
                        new CheckoutProItemRequest(30, null, null, TecnicaEstampado.NONE, 1, null, null, null, List.of())
                )
        );

        CotizacionItemInterno itemTaza = crearItemCotizado(
                20, "Taza Cerámica", TipoProducto.FISICO_LISO, CategoriaProducto.TAZA,
                TecnicaEstampado.NONE, null, null, 90L, 1,
                new BigDecimal("15000.00"), new BigDecimal("6000.00")
        );
        CotizacionItemInterno itemPack = crearItemCotizado(
                30, "Mega Pack", TipoProducto.DIGITAL_PACK, CategoriaProducto.DIGITAL,
                TecnicaEstampado.NONE, null, null, null, 1,
                new BigDecimal("10000.00"), new BigDecimal("0.00")
        );
        CotizacionCarritoInterna cotizacion = crearCotizacion(
                List.of(itemTaza, itemPack),
                new BigDecimal("25000.00"),
                new BigDecimal("6000.00"),
                new BigDecimal("19000.00"),
                new BigDecimal("12500.00")
        );

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(clienteRepository.findById(15)).thenReturn(Optional.of(cliente));
        when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            if (p.getId() == 0) {
                p.setId(404);
            }
            return p;
        });
        when(productoRepository.findById(20)).thenReturn(Optional.of(taza));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(insumoBaseRepository.findByIdForUpdate(90L)).thenReturn(Optional.of(insumoTaza));

        // ACT
        PedidoOperativoResponse response = service.registrarPedidoPresencial(request, "admin@mz.com");

        // ASSERT
        assertEquals(EstadoPedidoV3.CONFIRMADO, response.estadoV3());
        assertTrue(response.pagado());
        assertEquals(new BigDecimal("0.00"), response.saldoPendiente());
        assertTrue(response.stockDescontado());
        assertEquals(11, insumoTaza.getStockActual());
        assertFalse(response.items().get(0).descargaHabilitada());
        assertTrue(response.items().get(1).descargaHabilitada());
    }

    @ParameterizedTest(name = "CA-01/CA-02 Validación: {0} -> {4}")
    @MethodSource("invalidPresencialRequestsProvider")
    @DisplayName("CA-01 / CA-02: Rechaza con ResponseStatusException reglas de cliente, método pago, seña mínima 50%, sobrepago y archivos")
    void shouldRejectInvalidPresencialOrder_whenBusinessRulesFail(
            String caso,
            PedidoPresencialRequest request,
            boolean cotizarRequerido,
            boolean requiereDosCaras,
            HttpStatus expectedStatus,
            String expectedMessage
    ) {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Mostrador", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(15, "Carlos", "Vera");
        lenient().when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        lenient().when(clienteRepository.findById(15)).thenReturn(Optional.of(cliente));

        if (cotizarRequerido) {
            CotizacionItemInterno itemCot = crearItemCotizado(
                    10, "Remera Modal", TipoProducto.FISICO_PERSONALIZADO, CategoriaProducto.TEXTIL,
                    TecnicaEstampado.SUBLIMACION, 4L, requiereDosCaras ? "Frente + espalda" : "Logo chico", 80L, 1,
                    new BigDecimal("10000.00"), new BigDecimal("6000.00")
            );
            CotizacionCarritoInterna cotizacion = crearCotizacion(
                    List.of(itemCot),
                    new BigDecimal("10000.00"),
                    new BigDecimal("6000.00"),
                    new BigDecimal("4000.00"),
                    new BigDecimal("5000.00")
            );
            lenient().when(pricingEngineService.cotizarInterno(any())).thenReturn(cotizacion);
        }

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.registrarPedidoPresencial(request, "empleado@mz.com")
        );

        // ASSERT
        assertEquals(expectedStatus, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(pedidoRepository, pagoRepository);
    }

    static Stream<Arguments> invalidPresencialRequestsProvider() {
        CheckoutProItemRequest simpleItem = new CheckoutProItemRequest(
                10, 1L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null, List.of()
        );
        CheckoutProItemRequest badKeyItem = new CheckoutProItemRequest(
                10, 1L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null,
                List.of(new CheckoutArchivoRequest(CaraDiseno.UNICA, "public/portadas/x.png", "x.png", "image/png", 500L))
        );
        CheckoutProItemRequest partialDoubleFace = new CheckoutProItemRequest(
                10, 4L, 80L, TecnicaEstampado.SUBLIMACION, 1, "M", "Blanco", null,
                List.of(new CheckoutArchivoRequest(CaraDiseno.FRENTE, "private/disenos-clientes/f.png", "f.png", "image/png", 500L))
        );

        return Stream.of(
                Arguments.of(
                        "sin clienteId ni clienteNuevo",
                        new PedidoPresencialRequest(null, null, FormaEntrega.RETIRO, null, null, MetodoPago.EFECTIVO, new BigDecimal("5000.00"), null, List.of(simpleItem)),
                        false, false, HttpStatus.BAD_REQUEST,
                        "Debés seleccionar un cliente existente o cargar los datos del cliente"
                ),
                Arguments.of(
                        "metodoPago nulo",
                        new PedidoPresencialRequest(15, null, FormaEntrega.RETIRO, null, null, null, new BigDecimal("5000.00"), null, List.of(simpleItem)),
                        false, false, HttpStatus.BAD_REQUEST,
                        "Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)"
                ),
                Arguments.of(
                        "envío sin dirección",
                        new PedidoPresencialRequest(15, null, FormaEntrega.ENVIO, "  ", null, MetodoPago.EFECTIVO, new BigDecimal("5000.00"), null, List.of(simpleItem)),
                        false, false, HttpStatus.BAD_REQUEST,
                        "La dirección de envío es obligatoria"
                ),
                Arguments.of(
                        "storageKey privado inválido",
                        new PedidoPresencialRequest(15, null, FormaEntrega.RETIRO, null, null, MetodoPago.EFECTIVO, new BigDecimal("5000.00"), null, List.of(badKeyItem)),
                        false, false, HttpStatus.BAD_REQUEST,
                        "Clave de archivo de diseño inválida para mostrador"
                ),
                Arguments.of(
                        "monto abonado menor al 50%",
                        new PedidoPresencialRequest(15, null, FormaEntrega.RETIRO, null, null, MetodoPago.EFECTIVO, new BigDecimal("4999.99"), null, List.of(simpleItem)),
                        true, false, HttpStatus.BAD_REQUEST,
                        "La seña inicial mínima en mostrador es del 50% del total del pedido"
                ),
                Arguments.of(
                        "monto abonado mayor al total",
                        new PedidoPresencialRequest(15, null, FormaEntrega.RETIRO, null, null, MetodoPago.EFECTIVO, new BigDecimal("10500.00"), null, List.of(simpleItem)),
                        true, false, HttpStatus.BAD_REQUEST,
                        "El monto abonado no puede superar el total del pedido"
                ),
                Arguments.of(
                        "doble cara incompleta",
                        new PedidoPresencialRequest(15, null, FormaEntrega.RETIRO, null, null, MetodoPago.EFECTIVO, new BigDecimal("5000.00"), null, List.of(partialDoubleFace)),
                        true, true, HttpStatus.BAD_REQUEST,
                        "La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos"
                )
        );
    }

    private Usuario crearUsuario(Long id, String nombre, String email, Rol rol) {
        Usuario u = new Usuario(nombre, email, "hash", rol);
        u.setId(id);
        u.setActivo(true);
        return u;
    }

    private Cliente crearCliente(int id, String nombre, String apellido) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setNombre(nombre);
        c.setApellido(apellido);
        return c;
    }

    private Producto crearProducto(int id, String nombre, TipoProducto tipo) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setCategoriaComercial(tipo == TipoProducto.DIGITAL_PACK ? CategoriaProducto.DIGITAL : CategoriaProducto.TEXTIL);
        p.setTecnicaDefault(tipo == TipoProducto.DIGITAL_PACK ? TecnicaEstampado.NONE : TecnicaEstampado.SUBLIMACION);
        return p;
    }

    private InsumoBase crearInsumoBase(Long id, String nombre, int stockActual) {
        InsumoBase i = new InsumoBase();
        i.setId(id);
        i.setNombre(nombre);
        i.setCategoria(CategoriaInsumo.TEXTIL_SUBLIMACION);
        i.setStockActual(stockActual);
        i.setStockMinimo(2);
        i.setCostoUnitario(new BigDecimal("4000.00"));
        i.setActivo(true);
        return i;
    }

    private CotizacionItemInterno crearItemCotizado(
            int productoId,
            String nombreProducto,
            TipoProducto tipoProducto,
            CategoriaProducto categoria,
            TecnicaEstampado tecnica,
            Long tarifaId,
            String nombreEstampa,
            Long insumoBaseId,
            int cantidad,
            BigDecimal precioUnitario,
            BigDecimal costoUnitario
    ) {
        boolean dosCaras = nombreEstampa != null && nombreEstampa.toLowerCase().contains("frente");
        BigDecimal qty = BigDecimal.valueOf(cantidad);
        CotizacionItemPublicoDto pub = new CotizacionItemPublicoDto(
                productoId, nombreProducto, tipoProducto, categoria, tecnica,
                tarifaId, nombreEstampa, null, insumoBaseId, "M", "Blanco", cantidad,
                tecnica == TecnicaEstampado.SUBLIMACION, dosCaras,
                precioUnitario, precioUnitario, new BigDecimal("0.00"),
                precioUnitario.multiply(qty).setScale(2, RoundingMode.HALF_UP), false
        );
        return new CotizacionItemInterno(
                pub,
                costoUnitario,
                costoUnitario.multiply(qty).setScale(2, RoundingMode.HALF_UP)
        );
    }

    private CotizacionCarritoInterna crearCotizacion(
            List<CotizacionItemInterno> itemsInternos,
            BigDecimal total,
            BigDecimal costoTotal,
            BigDecimal ganancia,
            BigDecimal sena50
    ) {
        List<CotizacionItemPublicoDto> pubItems = itemsInternos.stream().map(CotizacionItemInterno::publico).toList();
        int unidades = pubItems.stream().mapToInt(CotizacionItemPublicoDto::cantidad).sum();
        CotizacionCarritoPublicaResponse resumen = new CotizacionCarritoPublicaResponse(
                pubItems, unidades, 0, TramoSublimacion.NINGUNO, 0, null, "OK",
                new BigDecimal("0.00"), total, sena50, total.subtract(sena50).setScale(2, RoundingMode.HALF_UP)
        );
        return new CotizacionCarritoInterna(
                itemsInternos, resumen, total, costoTotal, ganancia, sena50, total.subtract(sena50).setScale(2, RoundingMode.HALF_UP)
        );
    }
}
