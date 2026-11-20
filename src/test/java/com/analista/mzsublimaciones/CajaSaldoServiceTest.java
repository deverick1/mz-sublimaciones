package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.CobrarSaldoCajaRequest;
import com.analista.mzsublimaciones.Dto.CobroSaldoResponse;
import com.analista.mzsublimaciones.Dto.ResumenCajaPedidoResponse;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MetodoPago;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.TipoPago;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.CajaSaldoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link CajaSaldoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-05, CA-06, CA-07 and Business Rules RN-01 to RN-06 of [M06].
 */
@ExtendWith(MockitoExtension.class)
class CajaSaldoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private InsumoBaseRepository insumoBaseRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private CajaSaldoService cajaSaldoService;

    @BeforeEach
    void setUp() {
        cajaSaldoService = new CajaSaldoService(
                pedidoRepository,
                pagoRepository,
                productoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository
        );
    }

    @Test
    @DisplayName("CA-05/CA-06: Cobrar saldo restante en Caja sobre DIGITAL_PACK SENADO pasa a PAGADO_DISPONIBLE y habilita descarga")
    void shouldUnlockDigitalPackAndTransitionToPagadoDisponible_whenRemainingBalancePaidInCaja() {
        // ARRANGE
        Usuario cajero = crearUsuario(5L, "Cajero Local", "cajero@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        Producto pack = crearProducto(30, "Pack Escolar", TipoProducto.DIGITAL_PACK);
        Pedido pedido = crearPedido(
                300, cliente, EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"), new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                false, false
        );
        PedidoItem itemDigital = crearItem(pedido, 30, null, 1, new BigDecimal("10000.00"));
        pedido.setItems(List.of(itemDigital));

        when(usuarioRepository.findByEmail("cajero@mz.com")).thenReturn(Optional.of(cajero));
        when(pedidoRepository.findByIdForUpdate(300)).thenReturn(Optional.of(pedido));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(pagoRepository.save(any(Pago.class))).thenAnswer(inv -> {
            Pago pago = inv.getArgument(0);
            pago.setId(901);
            return pago;
        });

        // ACT
        CobroSaldoResponse response = cajaSaldoService.registrarCobroSaldo(
                new CobrarSaldoCajaRequest(300, new BigDecimal("5000.00"), MetodoPago.EFECTIVO, null),
                "cajero@mz.com"
        );

        // ASSERT
        assertEquals(901, response.pagoId());
        assertEquals(EstadoPedidoV3.PAGADO_DISPONIBLE, response.estadoV3());
        assertEquals(new BigDecimal("10000.00"), response.montoPagadoAcumulado());
        assertEquals(new BigDecimal("0.00"), response.saldoPendiente());
        assertTrue(response.pagado());
        assertTrue(response.descargasHabilitadas());
        assertTrue(response.habilitadoParaEntrega());
        assertEquals(TipoPago.SALDO_RESTANTE, response.tipoPago());
        assertEquals(5L, response.registradoPorId());
        assertTrue(itemDigital.isDescargaHabilitada());

        ArgumentCaptor<Pago> pagoCaptor = ArgumentCaptor.forClass(Pago.class);
        verify(pagoRepository).save(pagoCaptor.capture());
        assertEquals("Caja", pagoCaptor.getValue().getCanalRecepcion());
        assertEquals("EFECTIVO", pagoCaptor.getValue().getMetodo());
        assertEquals(5L, pagoCaptor.getValue().getRegistradoPorId());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-06: Cobrar saldo restante de pedido Mixto en TERMINADO preserva estado, no re-descuenta stock y habilita digital")
    void shouldPreserveWorkshopStateNotRedeductStockAndUnlockDigitalPart_whenMixedTerminadoOrderIsPaidInCaja() {
        // ARRANGE
        Usuario admin = crearUsuario(1L, "Admin", "admin@mz.com", Rol.ADMIN);
        Cliente cliente = crearCliente(10);
        Producto remera = crearProducto(10, "Remera", TipoProducto.FISICO_PERSONALIZADO);
        Producto pack = crearProducto(30, "Pack Escolar", TipoProducto.DIGITAL_PACK);
        Pedido pedido = crearPedido(
                301, cliente, EstadoPedidoV3.TERMINADO,
                new BigDecimal("30000.00"), new BigDecimal("15000.00"), new BigDecimal("15000.00"),
                true, false
        );
        PedidoItem itemFisico = crearItem(pedido, 10, 80L, 2, new BigDecimal("10000.00"));
        PedidoItem itemDigital = crearItem(pedido, 30, null, 1, new BigDecimal("10000.00"));
        pedido.setItems(List.of(itemFisico, itemDigital));

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(pedidoRepository.findByIdForUpdate(301)).thenReturn(Optional.of(pedido));
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(productoRepository.findById(30)).thenReturn(Optional.of(pack));
        when(pagoRepository.save(any(Pago.class))).thenAnswer(inv -> {
            Pago pago = inv.getArgument(0);
            pago.setId(902);
            return pago;
        });

        // ACT
        CobroSaldoResponse response = cajaSaldoService.registrarCobroSaldo(
                new CobrarSaldoCajaRequest(301, new BigDecimal("15000.00"), MetodoPago.MERCADO_PAGO, "POS-991"),
                "admin@mz.com"
        );

        // ASSERT
        assertEquals(EstadoPedidoV3.TERMINADO, response.estadoV3());
        assertEquals(new BigDecimal("0.00"), response.saldoPendiente());
        assertTrue(response.pagado());
        assertTrue(response.habilitadoParaEntrega());
        assertTrue(response.descargasHabilitadas());
        assertTrue(itemDigital.isDescargaHabilitada());
        assertFalse(itemFisico.isDescargaHabilitada());
        assertEquals("POS-991", response.referenciaComprobante());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @Test
    @DisplayName("CA-05/CA-06: Primer cobro >= 50% en Caja sobre pedido físico PENDIENTE_SENA confirma taller y descuenta 'A Producir'")
    void shouldTransitionPendingOrderToConfirmadoAndDeductStockOnce_whenFirstPaymentIsCollectedInCaja() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Mostrador", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        Producto remera = crearProducto(10, "Remera", TipoProducto.FISICO_PERSONALIZADO);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Blanca M", 2);
        Pedido pedido = crearPedido(
                302, cliente, EstadoPedidoV3.PENDIENTE_SENA,
                new BigDecimal("20000.00"), new BigDecimal("0.00"), new BigDecimal("20000.00"),
                false, false
        );
        PedidoItem itemFisico = crearItem(pedido, 10, 80L, 3, new BigDecimal("6666.67"));
        pedido.setItems(List.of(itemFisico));

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(302)).thenReturn(Optional.of(pedido));
        when(productoRepository.findById(10)).thenReturn(Optional.of(remera));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));
        when(pagoRepository.save(any(Pago.class))).thenAnswer(inv -> {
            Pago pago = inv.getArgument(0);
            pago.setId(903);
            return pago;
        });

        // ACT
        CobroSaldoResponse response = cajaSaldoService.registrarCobroSaldo(
                new CobrarSaldoCajaRequest(302, new BigDecimal("10000.00"), MetodoPago.EFECTIVO, null),
                "empleado@mz.com"
        );

        // ASSERT
        assertEquals(EstadoPedidoV3.CONFIRMADO, response.estadoV3());
        assertEquals(TipoPago.SENA_50, response.tipoPago());
        assertEquals(new BigDecimal("10000.00"), response.saldoPendiente());
        assertFalse(response.pagado());
        assertFalse(response.habilitadoParaEntrega());
        assertTrue(pedido.isStockDescontado());
        assertTrue(pedido.isRequiereReposicion());
        assertEquals(-1, insumo.getStockActual());

        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        assertEquals(TipoMovimientoStock.VENTA, movCaptor.getValue().getTipo());
        assertEquals(-3, movCaptor.getValue().getCantidadDelta());
        assertEquals(-1, movCaptor.getValue().getStockResultante());
        assertEquals(302, movCaptor.getValue().getPedidoId());
        assertEquals(empleado, movCaptor.getValue().getUsuario());
    }

    @ParameterizedTest(name = "CA-05 Validación Caja: {0} -> {2}")
    @MethodSource("invalidCajaCollectionsProvider")
    @DisplayName("CA-05: Rechaza pedido inexistente (404), cancelado/saldado (409), monto inválido, sobrepago o seña inicial < 50% (400)")
    void shouldRejectInvalidCajaCollection_whenBusinessRulesFail(
            String escenario,
            Pedido pedidoExistente,
            CobrarSaldoCajaRequest request,
            HttpStatus expectedStatus,
            String expectedMessage
    ) {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Mostrador", "empleado@mz.com", Rol.EMPLEADO);
        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        if (request != null && request.pedidoId() != null) {
            when(pedidoRepository.findByIdForUpdate(request.pedidoId()))
                    .thenReturn(Optional.ofNullable(pedidoExistente));
        }

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> cajaSaldoService.registrarCobroSaldo(request, "empleado@mz.com")
        );

        // ASSERT
        assertEquals(expectedStatus, ex.getStatusCode());
        assertEquals(expectedMessage, ex.getReason());
        verifyNoInteractions(pagoRepository, insumoBaseRepository, movimientoStockRepository);
    }

    static Stream<Arguments> invalidCajaCollectionsProvider() {
        Cliente cliente = new Cliente();
        cliente.setId(10);

        Pedido cancelado = crearPedido(
                501, cliente, EstadoPedidoV3.CANCELADO,
                new BigDecimal("10000.00"), new BigDecimal("0.00"), new BigDecimal("10000.00"),
                false, false
        );
        Pedido saldado = crearPedido(
                502, cliente, EstadoPedidoV3.PAGADO_DISPONIBLE,
                new BigDecimal("10000.00"), new BigDecimal("10000.00"), new BigDecimal("0.00"),
                true, true
        );
        Pedido senado = crearPedido(
                503, cliente, EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"), new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                true, false
        );
        Pedido impago = crearPedido(
                504, cliente, EstadoPedidoV3.PENDIENTE_SENA,
                new BigDecimal("10000.00"), new BigDecimal("0.00"), new BigDecimal("10000.00"),
                false, false
        );

        return Stream.of(
                Arguments.of(
                        "pedido inexistente",
                        null,
                        new CobrarSaldoCajaRequest(999, new BigDecimal("5000.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"
                ),
                Arguments.of(
                        "pedido cancelado",
                        cancelado,
                        new CobrarSaldoCajaRequest(501, new BigDecimal("5000.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.CONFLICT,
                        "No se pueden registrar cobros sobre un pedido cancelado"
                ),
                Arguments.of(
                        "pedido ya saldado",
                        saldado,
                        new CobrarSaldoCajaRequest(502, new BigDecimal("1000.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.CONFLICT,
                        "El pedido ya se encuentra saldado al 100%"
                ),
                Arguments.of(
                        "metodo nulo",
                        senado,
                        new CobrarSaldoCajaRequest(503, new BigDecimal("5000.00"), null, null),
                        HttpStatus.BAD_REQUEST,
                        "Debés seleccionar un método de pago válido (EFECTIVO o MERCADO_PAGO)"
                ),
                Arguments.of(
                        "monto <= 0",
                        senado,
                        new CobrarSaldoCajaRequest(503, new BigDecimal("0.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.BAD_REQUEST,
                        "El monto a cobrar debe ser mayor a cero"
                ),
                Arguments.of(
                        "sobrepago",
                        senado,
                        new CobrarSaldoCajaRequest(503, new BigDecimal("6000.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.BAD_REQUEST,
                        "El monto ingresado supera el saldo pendiente del pedido"
                ),
                Arguments.of(
                        "primer cobro menor al 50%",
                        impago,
                        new CobrarSaldoCajaRequest(504, new BigDecimal("3000.00"), MetodoPago.EFECTIVO, null),
                        HttpStatus.BAD_REQUEST,
                        "El pago inicial mínimo debe cubrir al menos el 50% del total del pedido"
                )
        );
    }

    @Test
    @DisplayName("CA-07: Consulta resumen cronológico de Caja por pedido sin filtrar costos internos")
    void shouldReturnChronologicalCajaSummaryWithoutInternalCosts_whenPedidoExists() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                300, cliente, EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"), new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                false, false
        );
        Pago pagoInicial = new Pago();
        pagoInicial.setId(801);
        pagoInicial.setPedido(pedido);
        pagoInicial.setMontoDecimal(new BigDecimal("5000.00"));
        pagoInicial.setMonto(5000.0);
        pagoInicial.setMetodo("EFECTIVO");
        pagoInicial.setTipoPago(TipoPago.SENA_50);
        pagoInicial.setCanalRecepcion("Mostrador");
        pagoInicial.setRegistradoPorId(2L);
        pagoInicial.setFechaHora(LocalDateTime.of(2026, 11, 19, 10, 30));

        when(pedidoRepository.findById(300)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(300)).thenReturn(List.of(pagoInicial));

        // ACT
        ResumenCajaPedidoResponse resumen = cajaSaldoService.obtenerResumenCajaPedido(300);

        // ASSERT
        assertEquals(300, resumen.pedidoId());
        assertEquals("MZ-2026-300", resumen.codigoPedido());
        assertEquals(new BigDecimal("10000.00"), resumen.total());
        assertEquals(new BigDecimal("5000.00"), resumen.montoPagado());
        assertEquals(new BigDecimal("5000.00"), resumen.saldoPendiente());
        assertFalse(resumen.pagado());
        assertFalse(resumen.habilitadoParaEntrega());
        assertEquals(1, resumen.pagos().size());
        assertEquals(801, resumen.pagos().get(0).pagoId());
        assertEquals("Mostrador", resumen.pagos().get(0).canalRecepcion());
        assertEquals(2L, resumen.pagos().get(0).registradoPorId());
    }

    private Usuario crearUsuario(Long id, String nombre, String email, Rol rol) {
        Usuario u = new Usuario(nombre, email, "hash", rol);
        u.setId(id);
        u.setActivo(true);
        return u;
    }

    private Cliente crearCliente(int id) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setNombre("Ana");
        c.setApellido("Pérez");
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
        return i;
    }

    private static Pedido crearPedido(
            int id,
            Cliente cliente,
            EstadoPedidoV3 estadoV3,
            BigDecimal total,
            BigDecimal montoPagado,
            BigDecimal saldoPendiente,
            boolean stockDescontado,
            boolean pagado
    ) {
        Pedido p = new Pedido();
        p.setId(id);
        p.setCodigo("MZ-2026-" + id);
        p.setCliente(cliente);
        p.setCanal(CanalPedido.PRESENCIAL);
        p.setEstadoV3(estadoV3);
        p.setTotalDecimal(total);
        p.setMontoPagado(montoPagado);
        p.setSaldoPendiente(saldoPendiente);
        p.setMonto(total.doubleValue());
        p.setSaldoRestante(saldoPendiente.doubleValue());
        p.setStockDescontado(stockDescontado);
        p.setPagado(pagado);
        return p;
    }

    private PedidoItem crearItem(Pedido pedido, int productoId, Long insumoBaseId, int cantidad, BigDecimal precioUnitario) {
        PedidoItem item = new PedidoItem();
        item.setPedido(pedido);
        item.setProductoId(productoId);
        item.setNombreProducto("Item " + productoId);
        item.setInsumoBaseId(insumoBaseId);
        item.setCantidad(cantidad);
        item.setPrecioUnitario(precioUnitario.doubleValue());
        item.setPrecioUnitarioAplicado(precioUnitario);
        item.setSubtotalDecimal(precioUnitario.multiply(BigDecimal.valueOf(cantidad)));
        item.setDescargaHabilitada(false);
        return item;
    }
}
