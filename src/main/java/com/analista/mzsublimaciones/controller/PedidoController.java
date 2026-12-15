package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.dto.request.ActualizarFechaEntregaRequest;
import com.analista.mzsublimaciones.dto.request.CambiarEstadoPedidoRequest;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.service.PedidoService;
import com.analista.mzsublimaciones.service.DisenoService;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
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

    @PutMapping("/{id}/estado")
    public Pedido cambiarEstadoPedido(
            @PathVariable Integer id,
            @RequestBody(required = false) CambiarEstadoPedidoRequest request
    ) {
        return pedidoService.cambiarEstado(id, request != null ? request.estado() : null);
    }

    @PutMapping("/{id}/fecha-entrega")
    public Pedido actualizarFechaEntrega(
            @PathVariable Integer id,
            @RequestBody(required = false) ActualizarFechaEntregaRequest request
    ) {
        return pedidoService.actualizarFechaEntrega(id, request != null ? request.fechaEntrega() : null);
    }

    @GetMapping("/{pedidoId}/items/{itemId}/disenos/{disenoId}")
    public ResponseEntity<byte[]> obtenerDiseno(
            @PathVariable int pedidoId,
            @PathVariable int itemId,
            @PathVariable int disenoId,
            @RequestParam(name = "download", defaultValue = "false") boolean download
    ) {
        DisenoService.ArchivoAlmacenado archivo = disenoService.leerDiseno(pedidoId, itemId, disenoId);
        return construirRespuestaArchivoDiseno(archivo, download);
    }

    @GetMapping("/{pedidoId}/items/{itemId}/disenos/{disenoId}/preview")
    public ResponseEntity<byte[]> obtenerPreviewDiseno(
            @PathVariable int pedidoId,
            @PathVariable int itemId,
            @PathVariable int disenoId,
            @RequestParam(name = "download", defaultValue = "false") boolean download
    ) {
        DisenoService.ArchivoAlmacenado archivo = disenoService.leerPreviewDiseno(pedidoId, itemId, disenoId);
        return construirRespuestaArchivoDiseno(archivo, download);
    }

    private ResponseEntity<byte[]> construirRespuestaArchivoDiseno(
            DisenoService.ArchivoAlmacenado archivo,
            boolean download
    ) {
        MediaType mediaType = archivo.tipoContenido() != null && !archivo.tipoContenido().isBlank()
                ? MediaType.parseMediaType(archivo.tipoContenido())
                : MediaType.APPLICATION_OCTET_STREAM;
        String safeFilename = sanitizarNombreDescarga(archivo.nombreArchivo(), mediaType);
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(safeFilename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(archivo.contenido());
    }

    private String sanitizarNombreDescarga(String rawFilename, MediaType mediaType) {
        if (rawFilename != null) {
            String normalized = rawFilename.replace('\\', '/');
            int slash = normalized.lastIndexOf('/');
            if (slash >= 0) {
                normalized = normalized.substring(slash + 1);
            }
            normalized = normalized
                    .replaceAll("[\\r\\n\\u0000]", "")
                    .replaceAll("[^A-Za-z0-9._ -]", "_");
            while (normalized.contains("..")) {
                normalized = normalized.replace("..", "_");
            }
            normalized = normalized.replaceAll("^[.\\s]+|[.\\s]+$", "");
            if (normalized.length() > 120) {
                normalized = normalized.substring(0, 120);
            }
            if (!normalized.isBlank()) {
                return normalized;
            }
        }
        if (MediaType.IMAGE_PNG.isCompatibleWith(mediaType)) return "diseno.png";
        if (MediaType.IMAGE_JPEG.isCompatibleWith(mediaType)) return "diseno.jpg";
        if (MediaType.APPLICATION_PDF.isCompatibleWith(mediaType)) return "diseno.pdf";
        return "diseno";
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