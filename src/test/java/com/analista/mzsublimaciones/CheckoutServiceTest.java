package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Dto.CheckoutPedidoRequest;
import com.analista.mzsublimaciones.Dto.CheckoutPedidoResponse;
import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Model.PedidoItemDiseno;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.ProductoVariante;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.ProductoVarianteRepository;
import com.analista.mzsublimaciones.Service.CheckoutService;
import com.analista.mzsublimaciones.Service.DisenoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
        when(disenoService.validarArchivos(any())).thenReturn(List.of());
        when(disenoService.guardarDiseno(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));
        checkoutService = new CheckoutService(
                clienteRepository,
                pedidoRepository,
                productoRepository,
                productoVarianteRepository,
                disenoService
        );

        when(clienteRepository.findByEmailIgnoreCase("cliente@example.com"))
                .thenReturn(Optional.empty());
        when(clienteRepository.findFirstByTelefonoOrderByIdAsc("3624000000"))
                .thenReturn(Optional.empty());
        when(clienteRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(42);
            return pedido;
        });
        when(productoRepository.findById(7))
                .thenReturn(Optional.of(productoPublicado()));
    }

    @Test
    void registraPedidoConPreciosDelCatalogoYVariasUnidades() {
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "Avisar antes de retirar",
                List.of(new CheckoutPedidoRequest.Item(7, 3, "Un diseño distinto por taza"))
        );

        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        assertEquals(42, response.pedidoId());
        assertEquals("pendiente_pago", response.estado());
        assertEquals(1, response.cantidadItems());
        assertEquals(15000.0, response.total());

        var captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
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
    void rechazaPedidoQueSuperaElStockSinGuardarlo() {
        CheckoutPedidoRequest request = new CheckoutPedidoRequest(
                "Ana Pérez",
                "3624000000",
                "cliente@example.com",
                "retiro",
                "",
                "",
                List.of(new CheckoutPedidoRequest.Item(7, 21, ""))
        );

        assertThrows(ResponseStatusException.class,
                () -> checkoutService.registrarPedido(request));

        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void guardaElDisenoYLasNotasAsociadasACadaUnidad() {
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

        checkoutService.registrarPedido(request);

        var captor = org.mockito.ArgumentCaptor.forClass(PedidoItemDiseno.class);
        verify(disenoService, org.mockito.Mockito.times(2)).guardarDiseno(captor.capture(), any());
        assertEquals(1, captor.getAllValues().get(0).getNumeroUnidad());
        assertEquals("Diseño frente", captor.getAllValues().get(0).getNotas());
        assertEquals(2, captor.getAllValues().get(1).getNumeroUnidad());
        assertEquals("Diseño dorso", captor.getAllValues().get(1).getNumeroUnidad() == 2 ? captor.getAllValues().get(1).getNotas() : "");
    }

    @Test
    void registraPedidoGuardandoVariantesTalleYColorEnPedidoItem() {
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

        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);

        assertEquals(42, response.pedidoId());
        var captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        PedidoItem item = captor.getValue().getItems().get(0);
        assertEquals("XL", item.getTalle());
        assertEquals("NEGRO", item.getColor());
    }

    @Test
    void cancelaPedidosPreviosEnPendientePagoAlIniciarNuevoPedido() {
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

        checkoutService.registrarPedido(request);

        verify(disenoService).eliminarDisenosDelPedido(99);
        assertEquals("cancelado", pedidoAbandonado.getEstado());
        verify(pedidoRepository).save(pedidoAbandonado);
    }

    @Test
    void deberiaRegistrarPedidoConVarianteYDetalles() {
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

        CheckoutPedidoResponse response = checkoutService.registrarPedido(request);
        assertEquals(42, response.pedidoId());

        var captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals(1, guardado.getItems().size());
        PedidoItem item = guardado.getItems().get(0);
        assertEquals("Negro", item.getColor());
        assertEquals("L", item.getTalle());
        assertEquals("Oversize", item.getModelo());
        assertEquals(variante, item.getVariante());
    }

    @Test
    void aplicaPrecioMayoristaCuandoCantidadSuperaLimite() {
        Producto producto = productoPublicado();
        producto.setStock(50);
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(4000.0);
        producto.setCantidadMinimaMayorista(10);
        when(productoRepository.findById(7)).thenReturn(Optional.of(producto));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(55);
            return pedido;
        });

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
                        10,
                        "",
                        List.of()
                ))
        );

        checkoutService.registrarPedido(request);

        var captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals(40000.0, guardado.getMonto());
        assertEquals(4000.0, guardado.getItems().get(0).getPrecioUnitario());
    }

    @Test
    void mantienePrecioMinoristaCuandoCantidadNoAlcanzaLimite() {
        Producto producto = productoPublicado();
        producto.setStock(50);
        producto.setPrecio(5000.0);
        producto.setPrecioMayorista(4000.0);
        producto.setCantidadMinimaMayorista(10);
        when(productoRepository.findById(7)).thenReturn(Optional.of(producto));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(56);
            return pedido;
        });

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
                        5,
                        "",
                        List.of()
                ))
        );

        checkoutService.registrarPedido(request);

        var captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals(25000.0, guardado.getMonto());
        assertEquals(5000.0, guardado.getItems().get(0).getPrecioUnitario());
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
