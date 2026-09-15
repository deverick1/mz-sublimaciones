package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Model.Insumo;
import com.analista.mzsublimaciones.Model.Pedido;
import com.analista.mzsublimaciones.Repository.ClienteRepository;
import com.analista.mzsublimaciones.Repository.InsumoRepository;
import com.analista.mzsublimaciones.Repository.PagoRepository;
import com.analista.mzsublimaciones.Repository.PedidoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/pedidos")
@CrossOrigin(origins = "*")
public class PedidoController {

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private InsumoRepository insumoRepository;

    @Autowired
    private PagoRepository pagoRepository;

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

    // Crear un pedido
    @PostMapping
    public Pedido guardarPedido(@RequestBody Pedido pedido) {
        vincularClienteYProducto(pedido);
        return pedidoRepository.save(pedido);
    }

    // Actualizar un pedido
    @PutMapping("/{id}")
    public Pedido actualizarPedido(
            @PathVariable Integer id,
            @RequestBody Pedido pedidoActualizado) {

        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));

        vincularClienteYProducto(pedidoActualizado);

        pedido.setCliente(pedidoActualizado.getCliente());
        pedido.setProducto(pedidoActualizado.getProducto());
        pedido.setDetalle(pedidoActualizado.getDetalle());
        pedido.setCantidad(pedidoActualizado.getCantidad());
        pedido.setFechaEntrega(pedidoActualizado.getFechaEntrega());
        pedido.setMonto(pedidoActualizado.getMonto());
        pedido.setEstado(pedidoActualizado.getEstado());
        pedido.setPagado(pedidoActualizado.isPagado());
        pedido.setFotoDiseno(pedidoActualizado.getFotoDiseno());

        return pedidoRepository.save(pedido);
    }

    // Eliminar un pedido
    @DeleteMapping("/{id}")
    public String eliminarPedido(@PathVariable Integer id) {

        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));

        pagoRepository.findByPedidoId(id).forEach(pago -> {
            pago.setPedido(null);
            pagoRepository.save(pago);
        });

        pedidoRepository.delete(pedido);

        return "Pedido eliminado correctamente";
    }

    // Vaciar todos los pedidos
    @DeleteMapping
    public String vaciarPedidos() {

        pagoRepository.findAll().forEach(pago -> {
            if (pago.getPedido() != null) {
                pago.setPedido(null);
                pagoRepository.save(pago);
            }
        });

        pedidoRepository.deleteAll();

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

            Insumo prod = insumoRepository
                    .findById(pedido.getProducto().getId())
                    .orElseThrow(() ->
                            new RuntimeException("Producto no encontrado"));

            pedido.setProducto(prod);

        } else {
            pedido.setProducto(null);
        }
    }
}