package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.dto.response.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.PedidoItemDiseno;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.ProductoVariante;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.ProductoVarianteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test suite for {@link CheckoutService} following ATDD and AAA pattern.
 * Covers Acceptance Criterion CA-01 and Business Rules RN-01 to RN-04 of [WEB-04].
 */
class CheckoutServiceTest {

    private ClienteRepository clienteRepository;
    private PedidoRepository pedidoRepository;
    private ProductoRepository productoRepository;
    private ProductoVarianteRepository productoVarianteRepository;
    private DisenoService disenoService;
    private CheckoutService checkoutService;

    @BeforeEach
    void setUp() {
        clienteRepository = mock(ClienteRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        productoRepository = mock(ProductoRepository.class);
        productoVarianteRepository = mock(ProductoVarianteRepository.class);
        disenoService = mock(DisenoService.class);
        checkoutService = new CheckoutService(
                clienteRepository,
                pedidoRepository,
                productoRepository,
                productoVarianteRepository,
                disenoService
        );
    }

    @Test
    @DisplayName("CA-01: Registra el pedido con precios de catálogo y múltiples unidades sin descontar stock")
    void shouldRegisterOrderWithCatalogPrices_whenMultipleUnitsAreRequested() {
        // ARRANGE
        stubBasePersistence("cliente@example.com", "3624000000", 42, productoPublicado());
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "Avisar antes de retirar",
                List.of(new CheckoutPedidoRequest.Item(7, 3, "Un diseño distinto por taza"))
        );

        // ACT
        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        // ASSERT
        assertEquals(42, response.pedidoId());
        assertEquals("pendiente_pago", response.estado());
        assertEquals(1, response.cantidadItems());
        assertEquals(15000.0, response.total());

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido pedido = captor.getValue();
        assertEquals(3, pedido.getCantidad());
        assertEquals("pendiente_pago", pedido.getEstado());
        assertEquals(1, pedido.getItems().size());
        PedidoItem item = pedido.getItems().get(0);
        assertEquals(7, item.getProductoId());
        assertEquals("Taza", item.getNombreProducto());
        assertEquals(3, item.getCantidad());
        assertEquals("Un diseño distinto por taza", item.getNotas());
        assertEquals("Avisar antes de retirar", pedido.getNotas());
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("RN-01: Rechaza el pedido con HTTP 409 Conflict cuando la cantidad solicitada supera el stock")
    void shouldRejectOrderWithConflict_whenRequestedQuantityExceedsAvailableStock() {
        // ARRANGE
        when(productoRepository.findById(7)).thenReturn(Optional.of(productoPublicado()));
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(7, 21, ""))
        );

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> checkoutService.registrarPedido(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("No hay stock suficiente de Taza. Disponible: 20.", ex.getReason());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("RN-04: Rechaza el pedido con HTTP 400 Bad Request cuando la entrega es envío y falta dirección")
    void shouldRejectOrderWithBadRequest_whenDeliveryIsShippingAndAddressIsBlank() {
        // ARRANGE
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "envio",
                "   ",
                "",
                List.of(new CheckoutPedidoRequest.Item(7, 1, ""))
        );

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> checkoutService.registrarPedido(request));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("La dirección es obligatoria para el envío.", ex.getReason());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("CA-01: Guarda los archivos de diseño y notas asociadas a cada unidad del ítem")
    void shouldSaveDesignAndNotesPerUnit_whenOrderContainsUnitDesigns() {
        // ARRANGE
        stubBasePersistence("cliente@example.com", "3624000000", 42, productoPublicado());
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(
                        7,
                        2,
                        "",
                        List.of(
                                new CheckoutPedidoRequest.Unidad("clave1.jpg", "uno.jpg", "Diseño frente"),
                                new CheckoutPedidoRequest.Unidad("clave2.jpg", "dos.jpg", "Diseño dorso")
                        )
                ))
        );

        // ACT
        checkoutService.registrarPedido(request);

        // ASSERT
        ArgumentCaptor<PedidoItemDiseno> captor = ArgumentCaptor.forClass(PedidoItemDiseno.class);
        verify(disenoService, times(2)).guardarDiseno(captor.capture(), any());
        assertEquals(1, captor.getAllValues().get(0).getNumeroUnidad());
        assertEquals("Diseño frente", captor.getAllValues().get(0).getNotas());
        assertEquals(2, captor.getAllValues().get(1).getNumeroUnidad());
        assertEquals("Diseño dorso", captor.getAllValues().get(1).getNotas());
    }

    @Test
    @DisplayName("CA-01: Guarda los atributos de variante talle y color en el ítem del pedido")
    void shouldSaveSizeAndColorInOrderItem_whenVariantAttributesAreProvided() {
        // ARRANGE
        stubBasePersistence("carlos@example.com", "3624111222", 42, productoPublicado());
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Carlos Gómez",
                "3624111222",
                "carlos@example.com",
                "retiro",
                "",
                "Pedido con variante personalizada",
                List.of(new CheckoutPedidoRequest.Item(
                        7,
                        2,
                        "XL",
                        "NEGRO",
                        "Logo centrado",
                        List.of()
                ))
        );

        // ACT
        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        // ASSERT
        assertEquals(42, response.pedidoId());
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        PedidoItem item = captor.getValue().getItems().get(0);
        assertEquals("XL", item.getTalle());
        assertEquals("NEGRO", item.getColor());
    }

    @Test
    @DisplayName("RN-02: Cancela pedidos previos abandonados en pendiente_pago y elimina sus diseños")
    void shouldCancelPreviousPendingPaymentOrders_whenExistingCustomerStartsNewOrder() {
        // ARRANGE
        stubBasePersistence("cliente@example.com", "3624000000", 42, productoPublicado());
        Cliente clienteExistente = new Cliente();
        clienteExistente.setId(10);
        clienteExistente.setEmail("cliente@example.com");
        when(clienteRepository.findByEmailIgnoreCase("cliente@example.com"))
                .thenReturn(Optional.of(clienteExistente));

        Pedido pedidoAbandonado = new Pedido();
        pedidoAbandonado.setId(99);
        pedidoAbandonado.setEstado("pendiente_pago");
        when(pedidoRepository.findByClienteIdAndEstado(10, "pendiente_pago"))
                .thenReturn(List.of(pedidoAbandonado));

        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(7, 1, ""))
        );

        // ACT
        checkoutService.registrarPedido(request);

        // ASSERT
        verify(disenoService).eliminarDisenosDelPedido(99);
        assertEquals("cancelado", pedidoAbandonado.getEstado());
        verify(pedidoRepository).save(pedidoAbandonado);
    }

    @Test
    @DisplayName("CA-01: Asocia la entidad ProductoVariante y sus detalles cuando existe varianteId")
    void shouldAssociateProductVariantEntity_whenVarianteIdExists() {
        // ARRANGE
        stubBasePersistence("cliente@example.com", "3624000000", 42, productoPublicado());
        ProductoVariante variante = new ProductoVariante();
        variante.setId(10L);
        variante.setColor("Negro");
        variante.setTalle("L");
        variante.setModelo("Oversize");
        when(productoVarianteRepository.findById(10L)).thenReturn(Optional.of(variante));

        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(
                        7,
                        10L,
                        "Negro",
                        "L",
                        "Oversize",
                        2,
                        "Estampa central",
                        List.of()
                ))
        );

        // ACT
        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        // ASSERT
        assertEquals(42, response.pedidoId());
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals(1, guardado.getItems().size());
        PedidoItem item = guardado.getItems().get(0);
        assertEquals("Negro", item.getColor());
        assertEquals("L", item.getTalle());
        assertEquals("Oversize", item.getModelo());
        assertEquals(variante, item.getVariante());
    }

    @ParameterizedTest(name = "RN-03: Cantidad {0} -> Precio unitario {1} y Total {2}")
    @CsvSource({
            "5, 5000.0, 25000.0",
            "10, 4000.0, 40000.0"
    })
    @DisplayName("RN-03: Aplica precio mayorista al alcanzar el mínimo o mantiene minorista debajo del umbral")
    void shouldApplyExpectedUnitPriceAndTotal_whenQuantityIsEvaluatedAgainstWholesaleThreshold(
            int quantity,
            double expectedUnitPrice,
            double expectedTotal
    ) {
        // ARRANGE
        Producto producto = productoPublicado();
        producto.setStock(50);
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(4000.0);
        producto.setCantidadMinimaMayorista(10);
        stubBasePersistence("cliente@example.com", "3624000000", 55, producto);

        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Cliente Test",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(
                        7,
                        null,
                        "",
                        "",
                        "",
                        quantity,
                        "",
                        List.of()
                ))
        );

        // ACT
        checkoutService.registrarPedido(request);

        // ASSERT
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertNotNull(guardado);
        assertEquals(expectedTotal, guardado.getMonto());
        assertEquals(expectedUnitPrice, guardado.getItems().get(0).getPrecioUnitario());
    }

    @ParameterizedTest(name = "Pack PDF digital por transferencia acepta formaEntrega=\"{0}\" sin exigir stock físico")
    @CsvSource(value = {
            "digital",
            "''",
            "null"
    }, nullValues = "null")
    @DisplayName("Registra pedido de pack PDF por transferencia sin forma de entrega física ni stock")
    void shouldRegisterDigitalPackTransferOrderWithoutPhysicalDeliveryOrStock(String formaEntregaInput) {
        // ARRANGE
        Producto packDigital = productoPackDigitalPublicado();
        stubBasePersistence("cliente@example.com", "3624000000", 88, packDigital);

        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                formaEntregaInput,
                "",
                "",
                "transferencia",
                "total",
                List.of(new CheckoutPedidoRequest.Item(30, 1, "Pack Digital"))
        );

        // ACT
        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        // ASSERT
        assertEquals(88, response.pedidoId());
        assertEquals("pendiente", response.estado());
        assertEquals(12500.0, response.total());

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals("digital", guardado.getFormaEntrega());
        assertNull(guardado.getDireccionEntrega());
        assertEquals(EstadoPedidoV3.PENDIENTE_PAGO, guardado.getEstadoV3());
    }

    @Test
    @DisplayName("Carrito mixto (físico + pack PDF) exige forma de entrega física y rechaza formaEntrega=digital")
    void shouldRejectDigitalDelivery_whenCartContainsPhysicalAndDigitalItems() {
        // ARRANGE
        Producto fisico = productoPublicado();
        Producto packDigital = productoPackDigitalPublicado();
        when(productoRepository.findById(7)).thenReturn(Optional.of(fisico));
        when(productoRepository.findById(30)).thenReturn(Optional.of(packDigital));

        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "digital",
                "",
                "",
                "transferencia",
                "total",
                List.of(
                        new CheckoutPedidoRequest.Item(7, 1, ""),
                        new CheckoutPedidoRequest.Item(30, 1, "Pack Digital")
                )
        );

        // ACT & ASSERT
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> checkoutService.registrarPedido(request)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Elegí una forma de entrega válida.", ex.getReason());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    private Producto productoPackDigitalPublicado() {
        Producto pack = new Producto();
        pack.setId(30);
        pack.setNombre("Pack PDF Diseños Sublimación");
        pack.setTipo(TipoProducto.DIGITAL_PACK);
        pack.setPrecio(12500.0);
        pack.setStock(0);
        pack.setPublicado(true);
        return pack;
    }

    private void stubBasePersistence(String email, String telefono, int savedPedidoId, Producto producto) {
        when(disenoService.validarArchivos(any())).thenReturn(List.of());
        when(disenoService.guardarDiseno(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(clienteRepository.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());
        when(clienteRepository.findFirstByTelefonoOrderByIdAsc(telefono)).thenReturn(Optional.empty());
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(savedPedidoId);
            return pedido;
        });
        when(productoRepository.findById(producto.getId())).thenReturn(Optional.of(producto));
    }

    private Producto productoPublicado() {
        Producto producto = new Producto();
        producto.setId(7);
        producto.setNombre("Taza");
        producto.setPrecio(5000);
        producto.setStock(20);
        producto.setPublicado(true);
        return producto;
    }
}
