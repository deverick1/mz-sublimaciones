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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
    // CAMINOS FELICES (HAPPY PATHS)
    // =========================================================================

    @Test
    @DisplayName("Registro exitoso de la seña del 50% en efectivo en el taller")
    void registrarSenia50PorcientoEfectivoTaller() {
        // Dado que existe un pedido con identificador 101 ("PED-101")
        Pedido pedido = crearPedidoBase(101, 10000.00, 10000.00, Pedido.FINANCIERO_PENDIENTE, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(Collections.emptyList());
        when(pagoRepository.save(any(Pago.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Cuando el cajero registra el pago del 50% en efectivo
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Efectivo");
        request.setCanalRecepcion("Taller");
        request.setFecha(LocalDate.now());

        Pago resultado = pagoService.registrarPago(request);

        // Entonces el sistema debe registrar el pago exitosamente
        assertNotNull(resultado);
        assertEquals(5000.00, resultado.getMonto());
        assertEquals("Efectivo", resultado.getMetodo());
        assertEquals("Taller", resultado.getCanalRecepcion());

        // Y el saldo restante del pedido debe actualizarse a 5000.00 pesos
        assertEquals(5000.00, pedido.getSaldoRestante());

        // Y el estado financiero del pedido debe cambiar a "Señado"
        assertEquals(Pedido.FINANCIERO_SENIADO, pedido.getEstadoFinanciero());

        // Y el estado operativo del pedido debe quedar habilitado para producción
        assertTrue(pedido.isHabilitadoParaProduccion());

        // Y la bandera pagado debe mantenerse en falso
        assertFalse(pedido.isPagado());

        verify(pagoRepository).save(any(Pago.class));
        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("Cancelación total del saldo restante por transferencia informada por WhatsApp")
    void cancelacionTotalSaldoPorTransferenciaWhatsApp() {
        // Dado que el pedido 101 cuenta con un pago de seña previo y saldo restante 5000.00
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

        Pago resultado = pagoService.registrarPago(request);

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
    // REGLAS DE NEGOCIO Y CASOS DE BORDE (EDGE CASES)
    // =========================================================================

    @ParameterizedTest(name = "Rechazo seña menor a 50%: monto {0}, tipo {1}")
    @CsvSource({
            "1000.00, Efectivo",
            "2500.00, Transferencia",
            "4999.99, Efectivo"
    })
    @DisplayName("RN-01: Rechazo de pago de seña inicial inferior al 50%")
    void rechazoSeniaInicialInferiorAl50Porciento(double montoSenia, String tipoPago) {
        Pedido pedido = crearPedidoBase(101, 10000.00, 10000.00, Pedido.FINANCIERO_PENDIENTE, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(Collections.emptyList());

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoSenia);
        request.setMetodo(tipoPago);
        request.setReferenciaComprobante("REF-12345");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("La seña inicial no puede ser inferior al 50% del total del pedido", ex.getReason());
        assertEquals(10000.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_PENDIENTE, pedido.getEstadoFinanciero());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @ParameterizedTest(name = "RN-02: saldo actual {0}, monto intentado {1}, tipo {2}")
    @CsvSource({
            "10000.00, 10000.01, Efectivo",
            "5000.00, 5000.50, Transferencia",
            "5000.00, 8000.00, Efectivo"
    })
    @DisplayName("RN-02: Prevención de pagos por montos que superen el saldo restante")
    void rechazoPagoQueExcedeSaldoRestante(double saldoActual, double montoPago, String tipoPago) {
        Pedido pedido = crearPedidoBase(101, 10000.00, saldoActual,
                saldoActual == 10000.00 ? Pedido.FINANCIERO_PENDIENTE : Pedido.FINANCIERO_SENIADO, false);

        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));

        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoPago);
        request.setMetodo(tipoPago);
        request.setReferenciaComprobante("TRANSF-999");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto ingresado excede el saldo restante del pedido", ex.getReason());
        assertEquals(saldoActual, pedido.getSaldoRestante());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @ParameterizedTest(name = "RN-03: monto inválido {0}")
    @ValueSource(doubles = {0.00, -1.00, -5000.00})
    @DisplayName("RN-03: Rechazo de registros con montos menores o iguales a cero")
    void rechazoMontosMenoresOIgualesACero(double montoInvalido) {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(montoInvalido);
        request.setMetodo("Efectivo");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto del pago debe ser mayor a cero", ex.getReason());
        verify(pedidoRepository, never()).findByIdForUpdate(anyInt());
        verify(pagoRepository, never()).save(any(Pago.class));
    }

    @Test
    @DisplayName("CA-02: Validación cuando falta el pedido asociado")
    void rechazoFaltaPedidoAsociado() {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(null);
        request.setMonto(5000.00);
        request.setMetodo("Efectivo");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El pedido asociado es obligatorio", ex.getReason());
    }

    @Test
    @DisplayName("CA-02: Validación cuando falta el monto abonado")
    void rechazoFaltaMontoAbonado() {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(null);
        request.setMetodo("Efectivo");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El monto abonado es obligatorio", ex.getReason());
    }

    @Test
    @DisplayName("CA-02: Validación cuando el tipo de pago es inválido o nulo")
    void rechazoTipoPagoInvalido() {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Inexistente");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("Debe seleccionar un tipo de pago válido", ex.getReason());
    }

    @Test
    @DisplayName("RN-04: Rechazo de pago por transferencia sin número de comprobante o referencia")
    void rechazoTransferenciaSinComprobante() {
        RegistrarPagoRequest request = new RegistrarPagoRequest();
        request.setPedidoId(101);
        request.setMonto(5000.00);
        request.setMetodo("Transferencia");
        request.setReferenciaComprobante("   ");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                pagoService.registrarPago(request));

        assertEquals("El número de comprobante o referencia es obligatorio para transferencias", ex.getReason());
    }

    @Test
    @DisplayName("Reversión contable al eliminar un pago")
    void reversionContableAlEliminarPago() {
        Pedido pedido = crearPedidoBase(101, 10000.00, 0.00, Pedido.FINANCIERO_PAGADO, true);

        Pago pago1 = new Pago(1, pedido.getCliente(), pedido, 5000.00, "Efectivo", "Taller", null, LocalDate.now(), null);
        Pago pago2 = new Pago(2, pedido.getCliente(), pedido, 5000.00, "Transferencia", "WhatsApp", "TRANSF-123", LocalDate.now(), null);

        when(pagoRepository.findById(2)).thenReturn(Optional.of(pago2));
        when(pedidoRepository.findByIdForUpdate(101)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findByPedidoId(101)).thenReturn(List.of(pago1));

        pagoService.eliminarPago(2);

        verify(pagoRepository).delete(pago2);
        assertEquals(5000.00, pedido.getSaldoRestante());
        assertEquals(Pedido.FINANCIERO_SENIADO, pedido.getEstadoFinanciero());
        assertFalse(pedido.isPagado());
        verify(pedidoRepository).save(pedido);
    }
}
