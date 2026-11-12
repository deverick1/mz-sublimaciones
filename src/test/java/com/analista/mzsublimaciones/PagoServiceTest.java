package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.RegistrarPagoRequest;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.PagoService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Suite de pruebas unitarias para {@link PagoService} bajo metodología ATDD y patrón AAA.
 * Cubre los Criterios de Aceptación CA-01 a CA-04 y Reglas de Negocio RN-01 a RN-05 de [FIN-01].
 */
class PagoServiceTest {

    private PagoRepository pagoRepository;
    private PedidoRepository pedidoRepository;
    private ClienteRepository clienteRepository;
    private PagoService pagoService;

    @BeforeEach
    void setUp() {
        pagoRepository = mock(PagoRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        pagoService = new PagoService(pagoRepository, pedidoRepository, clienteRepository);
    }

    private Pedido crearPedidoBase(int id, double monto, double saldo, String estadoFinanciero, boolean pagado) {
        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setMonto(monto);
        pedido.setSaldoRestante(saldo);
        pedido.setEstadoFinanciero(estadoFinanciero);
        pedido.setEstado("pendiente");
        pedido.setPagado(pagado);

        Cliente cliente = new Cliente();
        cliente.setId(1);
        cliente.setNombre("Juan");
        cliente.setApellido("Pérez");
        pedido.setCliente(cliente);

        return pedido;
    }

    // =========================================================================
    // CAMINOS FELICES (HAPPY PATHS) - CA-01, CA-02, CA-03, CA-04
    // =========================================================================

    @Test
    @DisplayName("CA-03/RN-01: Registro exitoso de la seña del 50% en efectivo en el taller")
    void shouldRegisterFiftyPercentDeposit_whenCashInWorkshop() {
        // ARRANGE
        Pedido pedido = crearPedidoBase(101, 10000.00, 10000.00, Pedido.FINANCIERO_PENDIENTE, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(Collections.emptyList());
        when(pagoRepository.save(any(Pago.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Efectivo");
        request.setCanalRecepcion("Taller");
        request.setFecha(LocalDate.now());

        // ACT
        Pago resultado = pagoService.registrarPago(request);

        // ASSERT
        assertNotNull(resultado);
        assertEquals(5000.00, resultado.getMonto());
        assertEquals("Efectivo", resultado.getMetodo());
        assertEquals("Taller", resultado.getCanalRecepcion());
        assertEquals(5000.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_SENIADO, pedido.getEstadoFinanciero());
        assertTrue(pedido.isHabilitadoParaProduccion());
        assertFalse(pedido.isPagado());

        verify(pagoRepository).save(any(Pago.class));
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("CA-03/CA-04: Cancelación total del saldo restante por transferencia vía WhatsApp con referencia")
    void shouldPayFullBalance_whenTransferViaWhatsAppWithReference() {
        // ARRANGE
        Pedido pedido = crearPedidoBase(101, 10000.00, 5000.00, Pedido.FINANCIERO_SENIADO, false);

        Pago pagoPrevio = new Pago();
        pagoPrevio.setId(1);
        pagoPrevio.setMonto(5000.00);
        pagoPrevio.setPedido(pedido);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(List.of(pagoPrevio));
        when(pagoRepository.save(any(Pago.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Transferencia");
        request.setCanalRecepcion("WhatsApp");
        request.setReferenciaComprobante("TRANSF-89472190");
        request.setFecha(LocalDate.now());

        // ACT
        Pago resultado = pagoService.registrarPago(request);

        // ASSERT
        assertNotNull(resultado);
        assertEquals("TRANSF-89472190", resultado.getReferenciaComprobante());
        assertEquals(0.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_PAGADO, pedido.getEstadoFinanciero());
        assertTrue(pedido.isPagado());
        assertTrue(pedido.isHabilitadoParaProduccion());

        verify(pagoRepository).save(any(Pago.class));
        verify(pedidoRepository).save(pedido);
    }

    // =========================================================================
    // REGLAS DE NEGOCIO Y CASOS DE BORDE (EDGE CASES) - RN-01 a RN-05
    // =========================================================================

    @ParameterizedTest(name = "RN-01: Rechazo de seña inferior al 50%: monto {0}, tipo {1}")
    @CsvSource({
            "1000.00, Efectivo",
            "2500.00, Transferencia",
            "4999.99, Efectivo"
    })
    @DisplayName("RN-01: Rechazo de pago de seña inicial inferior al 50%")
    void shouldRejectDeposit_whenAmountIsLessThanFiftyPercent(double montoSenia, String tipoPago) {
        // ARRANGE
        Pedido pedido = crearPedidoBase(101, 10000.00, 10000.00, Pedido.FINANCIERO_PENDIENTE, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(Collections.emptyList());

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoSenia);
        request.setMetodo(tipoPago);
        request.setReferenciaComprobante("REF-12345");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("La seña inicial no puede ser inferior al 50% del total del pedido", ex.getReason());
        assertEquals(10000.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_PENDIENTE, pedido.getEstadoFinanciero());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @ParameterizedTest(name = "RN-02: Rechazo sobrepago: saldo actual {0}, monto intentado {1}, tipo {2}")
    @CsvSource({
            "10000.00, 10000.01, Efectivo",
            "5000.00, 5000.50, Transferencia",
            "5000.00, 8000.00, Efectivo"
    })
    @DisplayName("RN-02: Prevención de pagos por montos que superen el saldo restante")
    void shouldRejectPayment_whenAmountExceedsRemainingBalance(double saldoActual, double montoPago, String tipoPago) {
        // ARRANGE
        Pedido pedido = crearPedidoBase(101, 10000.00, saldoActual,
                saldoActual == 10000.00 ? Pedido.FINANCIERO_PENDIENTE : Pedido.FINANCIERO_SENIADO, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoPago);
        request.setMetodo(tipoPago);
        request.setReferenciaComprobante("TRANSF-999");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto ingresado excede el saldo restante del pedido", ex.getReason());
        assertEquals(saldoActual, pedido.getSaldoRestante());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @ParameterizedTest(name = "RN-03: Rechazo de monto inválido {0}")
    @ValueSource(doubles = {0.00, -1.00, -5000.00})
    @DisplayName("RN-03: Rechazo de registros con montos menores o iguales a cero")
    void shouldRejectPayment_whenAmountIsZeroOrNegative(double montoInvalido) {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoInvalido);
        request.setMetodo("Efectivo");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto del pago debe ser mayor a cero", ex.getReason());
        verify(pedidoRepository, never()).findByIdForUpdate(anyInt());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @Test
    @DisplayName("CA-02: Rechazo cuando falta el pedido asociado")
    void shouldRejectPayment_whenPedidoIdIsMissing() {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(null);
        request.setMonto(5000.00);
        request.setMetodo("Efectivo");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El pedido asociado es obligatorio", ex.getReason());
    }

    @Test
    @DisplayName("CA-02: Rechazo cuando falta el monto abonado")
    void shouldRejectPayment_whenMontoIsMissing() {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(null);
        request.setMetodo("Efectivo");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto abonado es obligatorio", ex.getReason());
    }

    @Test
    @DisplayName("CA-02: Rechazo cuando el tipo de pago es inválido o nulo")
    void shouldRejectPayment_whenPaymentMethodIsInvalid() {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Inexistente");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("Debe seleccionar un tipo de pago válido", ex.getReason());
    }

    @Test
    @DisplayName("RN-04: Rechazo de pago por transferencia sin número de comprobante o referencia")
    void shouldRejectTransferPayment_whenReferenceIsBlank() {
        // ARRANGE
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Transferencia");
        request.setReferenciaComprobante("   ");

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El número de comprobante o referencia es obligatorio para transferencias", ex.getReason());
    }

    @Test
    @DisplayName("RN-05: Reversión contable y estado financiero al eliminar un pago")
    void shouldRevertBalanceAndStatus_whenPaymentIsDeleted() {
        // ARRANGE
        Pedido pedido = crearPedidoBase(101, 10000.00, 0.00, Pedido.FINANCIERO_PAGADO, true);

        Pago pago1 = new Pago(1, pedido.getCliente(), pedido, 5000.00, "Efectivo", "Taller", null, LocalDate.now(), null);
        Pago pago2 = new Pago(2, pedido.getCliente(), pedido, 5000.00, "Transferencia", "WhatsApp", "TRANSF-123", LocalDate.now(), null);

        when(pagoRepository.findById(2)).thenReturn(Optional.of(pago2));
        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(List.of(pago1));

        // ACT
        pagoService.eliminarPago(2);

        // ASSERT
        verify(pagoRepository).delete(pago2);
        assertEquals(5000.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_SENIADO, pedido.getEstadoFinanciero());
        assertFalse(pedido.isPagado());
        verify(pedidoRepository).save(pedido);
    }
}
