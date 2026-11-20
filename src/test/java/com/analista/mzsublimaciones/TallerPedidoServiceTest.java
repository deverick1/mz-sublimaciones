package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.CambiarEstadoTallerRequest;
import com.analista.mzsublimaciones.Dto.CancelarPedidoTallerRequest;
import com.analista.mzsublimaciones.Dto.TallerPedidoDetalleResponse;
import com.analista.mzsublimaciones.Dto.TallerPedidoResumenDto;
import com.analista.mzsublimaciones.Model.CanalPedido;
import com.analista.mzsublimaciones.Model.CaraDiseno;
import com.analista.mzsublimaciones.Model.CategoriaInsumo;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.Model.EstadoPedidoV3;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.MovimientoStock;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.Rol;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoMovimientoStock;
import com.analista.mzsublimaciones.Model.Usuario;
import com.analista.mzsublimaciones.Repository.DetallePedidoArchivoRepository;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.UsuarioRepository;
import com.analista.mzsublimaciones.Service.TallerPedidoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link TallerPedidoService} following ATDD and AAA pattern.
 * Covers Acceptance Criteria CA-01 to CA-05 and Business Rules RN-01 to RN-05 of [M07].
 */
@ExtendWith(MockitoExtension.class)
class TallerPedidoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private DetallePedidoArchivoRepository archivoRepository;

    @Mock
    private InsumoBaseRepository insumoBaseRepository;

    @Mock
    private MovimientoStockRepository movimientoStockRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private TallerPedidoService tallerService;

    @BeforeEach
    void setUp() {
        tallerService = new TallerPedidoService(
                pedidoRepository,
                archivoRepository,
                insumoBaseRepository,
                movimientoStockRepository,
                usuarioRepository
        );
    }

    @Test
    @DisplayName("CA-01: Cola de taller filtrable destaca pedidos 'A Producir' (requiereReposicion=true)")
    void shouldListFilteredWorkshopQueueHighlightingAProducir_whenFilterProvided() {
        // ARRANGE
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                600,
                "MZ-2026-600",
                cliente,
                CanalPedido.WEB,
                EstadoPedidoV3.CONFIRMADO,
                new BigDecimal("30000.00"),
                new BigDecimal("23680.00"),
                new BigDecimal("6320.00"),
                new BigDecimal("15000.00"),
                new BigDecimal("15000.00"),
                false,
                true,
                true
        );
        pedido.setItems(List.of(crearItem(70, pedido, 10, 80L, 2, new BigDecimal("15000.00"), new BigDecimal("11840.00"))));

        when(pedidoRepository.findColaTaller(EstadoPedidoV3.CONFIRMADO, true, CanalPedido.WEB))
                .thenReturn(List.of(pedido));

        // ACT
        List<TallerPedidoResumenDto> cola = tallerService.listarColaTaller(EstadoPedidoV3.CONFIRMADO, true, CanalPedido.WEB);

        // ASSERT
        assertEquals(1, cola.size());
        TallerPedidoResumenDto resumen = cola.get(0);
        assertEquals(600, resumen.pedidoId());
        assertEquals("MZ-2026-600", resumen.codigo());
        assertEquals(EstadoPedidoV3.CONFIRMADO, resumen.estadoV3());
        assertTrue(resumen.requiereReposicion());
        assertFalse(resumen.habilitadoParaEntrega());
        assertEquals(new BigDecimal("15000.00"), resumen.saldoPendiente());
        assertEquals(1, resumen.cantidadItems());
    }

    @Test
    @DisplayName("CA-02 / RNF01: Detalle para EMPLEADO incluye archivos FRENTE/ESPALDA con descargaUrl y oculta costos")
    void shouldReturnDetailWithFrontBackFilesAndHideCosts_whenEmpleadoQueriesDetail() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Taller", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                600, "MZ-2026-600", cliente, CanalPedido.WEB, EstadoPedidoV3.CONFIRMADO,
                new BigDecimal("30000.00"), new BigDecimal("23680.00"), new BigDecimal("6320.00"),
                new BigDecimal("15000.00"), new BigDecimal("15000.00"),
                false, false, true
        );
        PedidoItem item = crearItem(70, pedido, 10, 80L, 2, new BigDecimal("15000.00"), new BigDecimal("11840.00"));
        pedido.setItems(List.of(item));

        DetallePedidoArchivo frente = crearArchivo(1L, item, CaraDiseno.FRENTE, "private/disenos-clientes/frente.png", "frente.png");
        DetallePedidoArchivo espalda = crearArchivo(2L, item, CaraDiseno.ESPALDA, "private/disenos-clientes/espalda.pdf", "espalda.pdf");

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findById(600)).thenReturn(Optional.of(pedido));
        when(archivoRepository.findByPedidoItemId(70)).thenReturn(List.of(frente, espalda));

        // ACT
        TallerPedidoDetalleResponse detalle = tallerService.obtenerDetalleTaller(600, "empleado@mz.com");

        // ASSERT
        assertEquals(600, detalle.pedidoId());
        assertNull(detalle.costoTotal());
        assertNull(detalle.gananciaEstimada());
        assertEquals(1, detalle.items().size());
        assertNull(detalle.items().get(0).costoUnitarioAplicado());
        assertEquals(2, detalle.items().get(0).archivos().size());
        assertEquals(CaraDiseno.FRENTE, detalle.items().get(0).archivos().get(0).cara());
        assertTrue(detalle.items().get(0).archivos().get(0).descargaUrl()
                .startsWith("/api/pedidos/disenos/privado?storageKey="));
        assertEquals(CaraDiseno.ESPALDA, detalle.items().get(0).archivos().get(1).cara());
    }

    @Test
    @DisplayName("CA-02 / RNF01: Detalle para ADMIN expone costoTotal, gananciaEstimada y costoUnitarioAplicado")
    void shouldReturnDetailWithCostsAndProfit_whenAdminQueriesDetail() {
        // ARRANGE
        Usuario admin = crearUsuario(1L, "Admin", "admin@mz.com", Rol.ADMIN);
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                600, "MZ-2026-600", cliente, CanalPedido.WEB, EstadoPedidoV3.CONFIRMADO,
                new BigDecimal("30000.00"), new BigDecimal("23680.00"), new BigDecimal("6320.00"),
                new BigDecimal("15000.00"), new BigDecimal("15000.00"),
                false, false, true
        );
        PedidoItem item = crearItem(70, pedido, 10, 80L, 2, new BigDecimal("15000.00"), new BigDecimal("11840.00"));
        pedido.setItems(List.of(item));

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(pedidoRepository.findById(600)).thenReturn(Optional.of(pedido));
        when(archivoRepository.findByPedidoItemId(70)).thenReturn(List.of());

        // ACT
        TallerPedidoDetalleResponse detalle = tallerService.obtenerDetalleTaller(600, "admin@mz.com");

        // ASSERT
        assertEquals(new BigDecimal("23680.00"), detalle.costoTotal());
        assertEquals(new BigDecimal("6320.00"), detalle.gananciaEstimada());
        assertEquals(new BigDecimal("11840.00"), detalle.items().get(0).costoUnitarioAplicado());
    }

    @Test
    @DisplayName("CA-03: Avanza ciclo completo CONFIRMADO -> EN_PRODUCCION -> TERMINADO -> ENTREGADO con saldo 0.00")
    void shouldAdvanceThroughFullProductionLifecycle_whenOrderIsPaidInFull() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Taller", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                601, "MZ-2026-601", cliente, CanalPedido.WEB, EstadoPedidoV3.CONFIRMADO,
                new BigDecimal("30000.00"), new BigDecimal("18000.00"), new BigDecimal("12000.00"),
                new BigDecimal("30000.00"), new BigDecimal("0.00"),
                true, false, true
        );
        pedido.setItems(List.of(crearItem(71, pedido, 10, 80L, 2, new BigDecimal("15000.00"), new BigDecimal("9000.00"))));

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(601)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));
        when(archivoRepository.findByPedidoItemId(71)).thenReturn(List.of());

        // ACT & ASSERT - Paso 1: EN_PRODUCCION
        TallerPedidoDetalleResponse enProd = tallerService.avanzarEstado(
                601, new CambiarEstadoTallerRequest(EstadoPedidoV3.EN_PRODUCCION, null), "empleado@mz.com");
        assertEquals(EstadoPedidoV3.EN_PRODUCCION, enProd.estadoV3());
        assertEquals("produccion", pedido.getEstado());
        assertNotNull(pedido.getFechaInicioProduccion());

        // ACT & ASSERT - Paso 2: TERMINADO
        TallerPedidoDetalleResponse terminado = tallerService.avanzarEstado(
                601, new CambiarEstadoTallerRequest(EstadoPedidoV3.TERMINADO, null), "empleado@mz.com");
        assertEquals(EstadoPedidoV3.TERMINADO, terminado.estadoV3());
        assertEquals("terminado", pedido.getEstado());

        // ACT & ASSERT - Paso 3: ENTREGADO
        TallerPedidoDetalleResponse entregado = tallerService.avanzarEstado(
                601, new CambiarEstadoTallerRequest(EstadoPedidoV3.ENTREGADO, null), "empleado@mz.com");
        assertEquals(EstadoPedidoV3.ENTREGADO, entregado.estadoV3());
        assertEquals("entregado", pedido.getEstado());
    }

    @Test
    @DisplayName("CA-04 / RF10: Bloquea con 409 CONFLICT el paso TERMINADO -> ENTREGADO si existe saldo pendiente")
    void shouldBlockEntregadoWithConflict_whenOrderHasPendingBalance() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Taller", "empleado@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        Pedido pedido = crearPedido(
                602, "MZ-2026-602", cliente, CanalPedido.WEB, EstadoPedidoV3.TERMINADO,
                new BigDecimal("30000.00"), new BigDecimal("18000.00"), new BigDecimal("12000.00"),
                new BigDecimal("15000.00"), new BigDecimal("15000.00"),
                false, false, true
        );

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(602)).thenReturn(Optional.of(pedido));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> tallerService.avanzarEstado(
                        602, new CambiarEstadoTallerRequest(EstadoPedidoV3.ENTREGADO, null), "empleado@mz.com")
        );

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("No se puede marcar como ENTREGADO un pedido con saldo pendiente", ex.getReason());
        assertEquals(EstadoPedidoV3.TERMINADO, pedido.getEstadoV3());
    }

    @ParameterizedTest(name = "CA-03: Transición inválida {0} -> {1} rechaza con 409 CONFLICT")
    @MethodSource("invalidTransitionsProvider")
    @DisplayName("CA-03: Rechaza saltos o retrocesos inválidos en la máquina de estados con 409 CONFLICT")
    void shouldRejectInvalidStateTransitionWithConflict_whenTransitionViolatesStateMachine(
            EstadoPedidoV3 actual,
            EstadoPedidoV3 destino
    ) {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Taller", "empleado@mz.com", Rol.EMPLEADO);
        Pedido pedido = crearPedido(
                610, "MZ-2026-610", crearCliente(10), CanalPedido.WEB, actual,
                new BigDecimal("20000.00"), new BigDecimal("12000.00"), new BigDecimal("8000.00"),
                new BigDecimal("20000.00"), new BigDecimal("0.00"),
                true, false, true
        );

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(610)).thenReturn(Optional.of(pedido));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> tallerService.avanzarEstado(
                        610, new CambiarEstadoTallerRequest(destino, null), "empleado@mz.com")
        );

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Transición de estado de taller no permitida", ex.getReason());
    }

    static Stream<Arguments> invalidTransitionsProvider() {
        return Stream.of(
                Arguments.of(EstadoPedidoV3.PENDIENTE_SENA, EstadoPedidoV3.EN_PRODUCCION),
                Arguments.of(EstadoPedidoV3.CONFIRMADO, EstadoPedidoV3.TERMINADO),
                Arguments.of(EstadoPedidoV3.CONFIRMADO, EstadoPedidoV3.ENTREGADO),
                Arguments.of(EstadoPedidoV3.EN_PRODUCCION, EstadoPedidoV3.CONFIRMADO),
                Arguments.of(EstadoPedidoV3.EN_PRODUCCION, EstadoPedidoV3.ENTREGADO),
                Arguments.of(EstadoPedidoV3.TERMINADO, EstadoPedidoV3.EN_PRODUCCION),
                Arguments.of(EstadoPedidoV3.ENTREGADO, EstadoPedidoV3.TERMINADO),
                Arguments.of(EstadoPedidoV3.CANCELADO, EstadoPedidoV3.CONFIRMADO)
        );
    }

    @Test
    @DisplayName("CA-03: Solicitud de cambio de estado sin nuevoEstado devuelve 400 BAD_REQUEST")
    void shouldRejectNullTargetStateWithBadRequest_whenRequestHasNoEstado() {
        // ARRANGE
        CambiarEstadoTallerRequest requestVacio = new CambiarEstadoTallerRequest(null, null);

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> tallerService.avanzarEstado(601, requestVacio, "empleado@mz.com")
        );

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("El nuevo estado de taller es obligatorio", ex.getReason());
        verifyNoInteractions(pedidoRepository);
    }

    @Test
    @DisplayName("CA-05 / RF11: Cancelar pedido EN_PRODUCCION restituye InsumoBase, registra MovimientoStock(CANCELACION) y bloquea descarga")
    void shouldRestoreInsumoBaseStockAndRecordCancelacionMovement_whenCancellingConfirmedOrInProductionOrder() {
        // ARRANGE
        Usuario empleado = crearUsuario(7L, "Operador Taller", "taller@mz.com", Rol.EMPLEADO);
        Cliente cliente = crearCliente(10);
        InsumoBase insumo = crearInsumoBase(80L, "Remera Modal Blanca M", -3);

        Pedido pedido = crearPedido(
                603, "MZ-2026-603", cliente, CanalPedido.WEB, EstadoPedidoV3.EN_PRODUCCION,
                new BigDecimal("40000.00"), new BigDecimal("20000.00"), new BigDecimal("20000.00"),
                new BigDecimal("40000.00"), new BigDecimal("0.00"),
                true, true, true
        );
        PedidoItem itemFisico = crearItem(72, pedido, 10, 80L, 4, new BigDecimal("8000.00"), new BigDecimal("5000.00"));
        PedidoItem itemDigital = crearItem(73, pedido, 30, null, 1, new BigDecimal("8000.00"), new BigDecimal("0.00"));
        itemDigital.setDescargaHabilitada(true);
        pedido.setItems(List.of(itemFisico, itemDigital));

        when(usuarioRepository.findByEmail("taller@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(603)).thenReturn(Optional.of(pedido));
        when(insumoBaseRepository.findByIdForUpdate(80L)).thenReturn(Optional.of(insumo));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));
        when(archivoRepository.findByPedidoItemId(72)).thenReturn(List.of());
        when(archivoRepository.findByPedidoItemId(73)).thenReturn(List.of());

        // ACT
        TallerPedidoDetalleResponse cancelado = tallerService.cancelarPedido(
                603, new CancelarPedidoTallerRequest("Cliente desistió"), "taller@mz.com");

        // ASSERT
        assertEquals(EstadoPedidoV3.CANCELADO, cancelado.estadoV3());
        assertEquals("cancelado", pedido.getEstado());
        assertFalse(cancelado.stockDescontado());
        assertFalse(cancelado.requiereReposicion());
        assertFalse(itemDigital.isDescargaHabilitada());
        assertEquals(1, insumo.getStockActual());

        ArgumentCaptor<MovimientoStock> movCaptor = ArgumentCaptor.forClass(MovimientoStock.class);
        verify(movimientoStockRepository).save(movCaptor.capture());
        MovimientoStock mov = movCaptor.getValue();
        assertEquals(TipoMovimientoStock.CANCELACION, mov.getTipo());
        assertEquals(4, mov.getCantidadDelta());
        assertEquals(1, mov.getStockResultante());
        assertEquals(603, mov.getPedidoId());
        assertEquals(empleado, mov.getUsuario());
    }

    @Test
    @DisplayName("CA-05: Cancelar pedido SENADO o PENDIENTE_SENA sin stock descontado no toca InsumoBase")
    void shouldCancelPendingOrderWithoutTouchingStock_whenStockWasNotDeducted() {
        // ARRANGE
        Usuario empleado = crearUsuario(2L, "Juan Taller", "empleado@mz.com", Rol.EMPLEADO);
        Pedido pedido = crearPedido(
                604, "MZ-2026-604", crearCliente(10), CanalPedido.WEB, EstadoPedidoV3.SENADO,
                new BigDecimal("10000.00"), new BigDecimal("0.00"), new BigDecimal("10000.00"),
                new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                false, false, false
        );

        when(usuarioRepository.findByEmail("empleado@mz.com")).thenReturn(Optional.of(empleado));
        when(pedidoRepository.findByIdForUpdate(604)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        // ACT
        TallerPedidoDetalleResponse response = tallerService.cancelarPedido(
                604, new CancelarPedidoTallerRequest(null), "empleado@mz.com");

        // ASSERT
        assertEquals(EstadoPedidoV3.CANCELADO, response.estadoV3());
        assertEquals("cancelado", pedido.getEstado());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
    }

    @ParameterizedTest(name = "CA-05: Cancelación rechazada en estado {0} con 409 CONFLICT")
    @EnumSource(
            value = EstadoPedidoV3.class,
            names = {"TERMINADO", "ENTREGADO", "PAGADO_DISPONIBLE", "CANCELADO"}
    )
    @DisplayName("CA-05: Prohíbe cancelar pedidos TERMINADO, ENTREGADO, PAGADO_DISPONIBLE o ya CANCELADO")
    void shouldRejectCancellationWithConflict_whenOrderIsInNonCancellableState(EstadoPedidoV3 estadoProhibido) {
        // ARRANGE
        Usuario admin = crearUsuario(1L, "Admin", "admin@mz.com", Rol.ADMIN);
        Pedido pedido = crearPedido(
                605, "MZ-2026-605", crearCliente(10), CanalPedido.WEB, estadoProhibido,
                new BigDecimal("15000.00"), new BigDecimal("8000.00"), new BigDecimal("7000.00"),
                new BigDecimal("15000.00"), new BigDecimal("0.00"),
                true, false, true
        );

        when(usuarioRepository.findByEmail("admin@mz.com")).thenReturn(Optional.of(admin));
        when(pedidoRepository.findByIdForUpdate(605)).thenReturn(Optional.of(pedido));

        // ACT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> tallerService.cancelarPedido(605, new CancelarPedidoTallerRequest("Error"), "admin@mz.com")
        );

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("No se puede cancelar un pedido terminado, entregado, digital pagado o ya cancelado", ex.getReason());
        verifyNoInteractions(insumoBaseRepository, movimientoStockRepository);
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

    private InsumoBase crearInsumoBase(Long id, String nombre, int stockActual) {
        InsumoBase i = new InsumoBase();
        i.setId(id);
        i.setNombre(nombre);
        i.setCategoria(CategoriaInsumo.TEXTIL_SUBLIMACION);
        i.setStockActual(stockActual);
        i.setStockMinimo(2);
        return i;
    }

    private Pedido crearPedido(
            int id,
            String codigo,
            Cliente cliente,
            CanalPedido canal,
            EstadoPedidoV3 estadoV3,
            BigDecimal total,
            BigDecimal costoTotal,
            BigDecimal gananciaEstimada,
            BigDecimal montoPagado,
            BigDecimal saldoPendiente,
            boolean pagado,
            boolean requiereReposicion,
            boolean stockDescontado
    ) {
        Pedido p = new Pedido();
        p.setId(id);
        p.setCodigo(codigo);
        p.setCliente(cliente);
        p.setCanal(canal);
        p.setEstadoV3(estadoV3);
        p.setEstado(estadoV3.name().toLowerCase());
        p.setEstadoFinanciero(pagado ? Pedido.FINANCIERO_PAGADO : Pedido.FINANCIERO_SENIADO);
        p.setTotalDecimal(total);
        p.setCostoTotal(costoTotal);
        p.setGananciaEstimada(gananciaEstimada);
        p.setMontoPagado(montoPagado);
        p.setSaldoPendiente(saldoPendiente);
        p.setMonto(total.doubleValue());
        p.setSaldoRestante(saldoPendiente.doubleValue());
        p.setPagado(pagado);
        p.setRequiereReposicion(requiereReposicion);
        p.setStockDescontado(stockDescontado);
        p.setFormaEntrega("retiro");
        p.setFechaCreacion(LocalDateTime.of(2026, 11, 19, 9, 0));
        return p;
    }

    private PedidoItem crearItem(
            int itemId,
            Pedido pedido,
            int productoId,
            Long insumoBaseId,
            int cantidad,
            BigDecimal precioUnitario,
            BigDecimal costoUnitario
    ) {
        PedidoItem item = new PedidoItem();
        item.setId(itemId);
        item.setPedido(pedido);
        item.setProductoId(productoId);
        item.setNombreProducto("Producto " + productoId);
        item.setInsumoBaseId(insumoBaseId);
        item.setTecnicaAplicada(TecnicaEstampado.SUBLIMACION);
        item.setTalle("M");
        item.setColor("Blanco");
        item.setCantidad(cantidad);
        item.setPrecioUnitario(precioUnitario.doubleValue());
        item.setPrecioUnitarioAplicado(precioUnitario);
        item.setCostoUnitarioAplicado(costoUnitario);
        item.setSubtotalDecimal(precioUnitario.multiply(BigDecimal.valueOf(cantidad)));
        return item;
    }

    private DetallePedidoArchivo crearArchivo(
            Long id,
            PedidoItem item,
            CaraDiseno cara,
            String storageKey,
            String nombreOriginal
    ) {
        DetallePedidoArchivo a = new DetallePedidoArchivo();
        a.setId(id);
        a.setPedidoItem(item);
        a.setCara(cara);
        a.setStorageKey(storageKey);
        a.setNombreOriginal(nombreOriginal);
        a.setContentType("image/png");
        a.setTamanoBytes(120000L);
        return a;
    }
}
