package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Model.PedidoItem;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;
import com.analista.mzsublimaciones.Service.PedidoService;
import com.analista.mzsublimaciones.Service.DisenoService;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/pedidos")
@CrossOrigin(origins = "*")
public class PedidoController {

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;
    private final PedidoService pedidoService;
    private final DisenoService disenoService;

    public PedidoController(
            PedidoRepository pedidoRepository,
            ClienteRepository clienteRepository,
            ProductoRepository productoRepository,
            PedidoService pedidoService,
            DisenoService disenoService
    ) {
        this.pedidoRepository = pedidoRepository;
        this.clienteRepository = clienteRepository;
        this.productoRepository = productoRepository;
        this.pedidoService = pedidoService;
        this.disenoService = disenoService;
    }

    // Listar todos los pedidos
    @GetMapping
    public List<Pedido> listarPedidos() {
        return pedidoRepository.findAll();
    }

    // Obtener un pedido por ID
    @GetMapping("/{id}")
    public Optional<Pedido> obtenerPedido(@PathVariable Integer id) {
        return pedidoRepository.findById(id);
    }

    @PostMapping("/{id}/confirmar")
    public Pedido confirmarPedido(@PathVariable Integer id) {
        return pedidoService.confirmar(id);
    }

    @PostMapping("/{id}/cancelar")
    public Pedido cancelarPedido(@PathVariable Integer id) {
        return pedidoService.cancelar(id);
    }

    @PostMapping("/{id}/terminar")
    public Pedido terminarPedido(@PathVariable Integer id) {
        return pedidoService.marcarTerminado(id);
    }

    @PostMapping("/{id}/entregar")
    public Pedido entregarPedido(@PathVariable Integer id) {
        return pedidoService.marcarEntregado(id);
    }

    @GetMapping("/{pedidoId}/items/{itemId}/disenos/{disenoId}")
    public ResponseEntity<byte[]> obtenerDiseno(
            @PathVariable int pedidoId,
            @PathVariable int itemId,
            @PathVariable int disenoId
    ) {
        DisenoService.ArchivoAlmacenado archivo = disenoService.leerDiseno(pedidoId, itemId, disenoId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoContenido()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + archivo.nombreArchivo() + "\"")
                .body(archivo.contenido());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> manejarErrorDePedido(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", exception.getReason() == null
                        ? "No se pudo actualizar el pedido."
                        : exception.getReason()));
    }

    // Crear un pedido
    @PostMapping
    public Pedido guardarPedido(@RequestBody Pedido pedido) {
        vincularClienteYProducto(pedido);
        pedido.setEstado("pendiente");
        pedido.setFotoDiseno(null);
        if (pedido.isPagado()) {
            pedido.setSaldoRestante(0.0);
            pedido.setEstadoFinanciero(Pedido.FINANCIERO_PAGADO);
        } else {
            if (pedido.getSaldoRestante() <= 0.0 && pedido.getMonto() > 0) {
                pedido.setSaldoRestante(pedido.getMonto());
            }
            if (pedido.getSaldoRestante() < pedido.getMonto()) {
                pedido.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);
            } else {
                pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
            }
        }

        if (pedido.getProducto() != null && (pedido.getItems() == null || pedido.getItems().isEmpty())) {
            PedidoItem item = new PedidoItem();
            item.setPedido(pedido);
            item.setProductoId(pedido.getProducto().getId());
            item.setNombreProducto(pedido.getProducto().getNombre());
            int cant = pedido.getCantidad() > 0 ? pedido.getCantidad() : 1;
            item.setPrecioUnitario(pedido.getProducto().getPrecioEfectivo(cant));
            item.setCantidad(cant);
            item.setNotas(pedido.getDetalle());
            pedido.getItems().add(item);
        }
        return pedidoRepository.save(pedido);
    }

    // Actualizar un pedido
    @PutMapping("/{id}")
    public Pedido actualizarPedido(
            @PathVariable Integer id,
            @RequestBody Pedido pedidoActualizado) {

        vincularClienteYProducto(pedidoActualizado);
        return pedidoService.actualizarDatos(
                id,
                pedidoActualizado,
                pedidoActualizado.getCliente(),
                pedidoActualizado.getProducto()
        );
    }

    // Eliminar un pedido
    @DeleteMapping("/{id}")
    public String eliminarPedido(@PathVariable Integer id) {
        pedidoService.eliminar(id);
        return "Pedido eliminado correctamente";
    }

    // Vaciar todos los pedidos
    @DeleteMapping
    public String vaciarPedidos() {
        pedidoService.eliminarTodos();
        return "Todos los pedidos fueron eliminados";
    }

    // Vincular Cliente e Insumo (producto del catálogo) reales a partir de sus IDs
    private void vincularClienteYProducto(Pedido pedido) {

        if (pedido.getCliente() != null
                && pedido.getCliente().getId() != 0) {

            Cliente cliente = clienteRepository
                    .findById(pedido.getCliente().getId())
                    .orElseThrow(() ->
                            new RuntimeException("Cliente no encontrado"));

            pedido.setCliente(cliente);

        } else {
            pedido.setCliente(null);
        }

        if (pedido.getProducto() != null
                && pedido.getProducto().getId() != 0) {

            Producto prod = productoRepository
                    .findById(pedido.getProducto().getId())
                    .orElseThrow(() ->
                            new RuntimeException("Producto no encontrado"));

            pedido.setProducto(prod);

        } else {
            pedido.setProducto(null);
        }
    }
}