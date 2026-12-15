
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class CheckoutService {

    private static final int MAX_ITEMS = 50;
    private static final int MAX_QUANTITY_PER_ITEM = 1000;

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ProductoVarianteRepository productoVarianteRepository;
    private final DisenoService disenoService;

    public CheckoutService(
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            DisenoService disenoService
    ) {
        this(clienteRepository, pedidoRepository, productoRepository, null, disenoService);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CheckoutService(
            ClienteRepository clienteRepository,
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            ProductoVarianteRepository productoVarianteRepository,
            DisenoService disenoService
    ) {
        this.clienteRepository = clienteRepository;
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.productoVarianteRepository = productoVarianteRepository;
        this.disenoService = disenoService;
    }

    @Transactional
    public CheckoutPedidoResponse registrarPedido(CheckoutPedidoRequest request) {
        validarSolicitud(request);

        String nombre = request.nombre().trim();
        String telefono = normalizarTelefono(request.telefono());
        String email = normalizarEmail(request.email());
        String formaEntregaSolicitada = textoOpcional(request.formaEntrega()).toLowerCase(Locale.ROOT);
        String direccion = textoOpcional(request.direccionEntrega());
        String notas = textoOpcional(request.notas());

        if (!formaEntregaSolicitada.isBlank()
                && !formaEntregaSolicitada.equals("retiro")
                && !formaEntregaSolicitada.equals("envio")
                && !formaEntregaSolicitada.equals("digital")) {
            throw error(HttpStatus.BAD_REQUEST, "Elegí una forma de entrega válida.");
        }

        if (formaEntregaSolicitada.equals("envio") && direccion.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección es obligatoria para el envío.");
        }

        if (direccion.length() > 250) {
            throw error(HttpStatus.BAD_REQUEST, "La dirección no puede superar los 250 caracteres.");
        }

        if (notas.length() > 2000) {
            throw error(HttpStatus.BAD_REQUEST, "Las notas no pueden superar los 2000 caracteres.");
        }

        List<ResolvedItem> resolvedItems = new ArrayList<>();
        Map<Integer, Integer> requestedByProduct = new HashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        int totalQuantity = 0;

        for (CheckoutPedidoRequest.Item item : request.items()) {
            if (item != null && item.productoId() != null && item.productoId() > 0 && item.cantidad() != null && item.cantidad() > 0) {
                requestedByProduct.merge(item.productoId(), item.cantidad(), Integer::sum);
            }
        }

        for (CheckoutPedidoRequest.Item item : request.items()) {
            if (item == null || item.productoId() == null || item.productoId() <= 0) {
                throw error(HttpStatus.BAD_REQUEST, "El carrito contiene un producto inválido.");
            }

            if (item.cantidad() == null
                    || item.cantidad() < 1
                    || item.cantidad() > MAX_QUANTITY_PER_ITEM) {
                throw error(
                        HttpStatus.BAD_REQUEST,
                        "La cantidad de cada producto debe estar entre 1 y 1000."
                );
            }

            String itemNotes = textoOpcional(item.notas());

            if (itemNotes.length() > 1000) {
                throw error(
                        HttpStatus.BAD_REQUEST,
                        "Las notas de un producto no pueden superar los 1000 caracteres."
                );
            }

            List<CheckoutPedidoRequest.Unidad> unidades =
                    item.unidades() == null ? List.of() : item.unidades();

            if (!unidades.isEmpty() && unidades.size() != item.cantidad()) {
                throw error(
                        HttpStatus.BAD_REQUEST,
                        "La cantidad de diseños por unidad debe coincidir con la cantidad del producto."
                );
            }

            List<ResolvedUnit> resolvedUnits = new ArrayList<>();

            for (int unitIndex = 0; unitIndex < item.cantidad(); unitIndex++) {
                CheckoutPedidoRequest.Unidad unit = unidades.isEmpty()
                        ? new CheckoutPedidoRequest.Unidad(null, null, "")
                        : unidades.get(unitIndex);

                if (unit == null) {
                    throw error(HttpStatus.BAD_REQUEST, "Una unidad del pedido es inválida.");
                }

                String unitNotes = textoOpcional(unit.notas());

                if (unitNotes.length() > 1000) {
                    throw error(
                            HttpStatus.BAD_REQUEST,
                            "Las notas de diseño no pueden superar los 1000 caracteres."
                    );
                }

                List<ResolvedDesign> resolvedDesigns = new ArrayList<>();

                List<CheckoutPedidoRequest.Diseno> disenos =
                        unit.disenos() == null ? List.of() : unit.disenos();

                // Admite varios diseños por unidad, por ejemplo:
                // frente y espalda de una remera.
                if (!disenos.isEmpty()) {
                    for (CheckoutPedidoRequest.Diseno diseno : disenos) {
                        if (diseno == null
                                || diseno.archivoClave() == null
                                || diseno.archivoClave().isBlank()) {
                            throw error(
                                    HttpStatus.BAD_REQUEST,
                                    "Uno de los diseños no tiene una clave de almacenamiento válida."
                            );
                        }

                        String clave = diseno.archivoClave().trim();
                        String nombreArchivo = textoOpcional(diseno.archivoNombre());
                        String notasDiseno = textoOpcional(diseno.notas());
                        String clavePreview = validarClavePreviewOpcional(diseno.previewStorageKey());

                        if (notasDiseno.length() > 1000) {
                            throw error(
                                    HttpStatus.BAD_REQUEST,
                                    "Las notas de diseño no pueden superar los 1000 caracteres."
                            );
                        }

                        resolvedDesigns.add(
                                new ResolvedDesign(clave, nombreArchivo, notasDiseno, clavePreview)
                        );
                    }
                } else if (unit.archivoClave() != null
                        && !unit.archivoClave().isBlank()) {

                    // Compatibilidad con el formato anterior:
                    // un único diseño por unidad.
                    resolvedDesigns.add(
                            new ResolvedDesign(
                                    unit.archivoClave().trim(),
                                    textoOpcional(unit.archivoNombre()),
                                    "",
                                    null
                            )
                    );
                }

                resolvedUnits.add(
                        new ResolvedUnit(
                                unitIndex + 1,
                                unitNotes,
                                resolvedDesigns
                        )
                );
            }

            Producto productoActual = productoRepository.findById(item.productoId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Uno de los productos ya no está disponible."));

            boolean esPackDigital = productoActual.getTipo() == TipoProducto.DIGITAL_PACK;
            if (!productoActual.isPublicado() || (!esPackDigital && productoActual.getStock() <= 0)) {
                throw error(
                        HttpStatus.CONFLICT,
                        productoActual.getNombre() + " ya no está disponible."
                );
            }

            if (!Double.isFinite(productoActual.getPrecio()) || productoActual.getPrecio() <= 0) {
                throw error(HttpStatus.CONFLICT, "No se puede pedir " + productoActual.getNombre() + " porque no tiene un precio válido.");
            }

            ProductoVariante varianteSeleccionada = null;
            if (item.varianteId() != null && productoVarianteRepository != null) {
                varianteSeleccionada = productoVarianteRepository.findById(item.varianteId()).orElse(null);
            }
            String itemColor = textoOpcional(item.color());
            String itemTalle = textoOpcional(item.talle());
            String itemModelo = textoOpcional(item.modelo());

            if (varianteSeleccionada != null) {
                if (itemColor.isBlank() && varianteSeleccionada.getColor() != null) {
                    itemColor = varianteSeleccionada.getColor();
                }
                if (itemTalle.isBlank() && varianteSeleccionada.getTalle() != null) {
                    itemTalle = varianteSeleccionada.getTalle();
                }
                if (itemModelo.isBlank() && varianteSeleccionada.getModelo() != null) {
                    itemModelo = varianteSeleccionada.getModelo();
                }
            }

            int totalQtyForProduct = requestedByProduct.getOrDefault(productoActual.getId(), item.cantidad());
            double precioUnitario = productoActual.getPrecioEfectivo(totalQtyForProduct);
            BigDecimal subtotal = BigDecimal.valueOf(precioUnitario)
                    .multiply(BigDecimal.valueOf(item.cantidad()));

            total = total.add(subtotal);
            totalQuantity += item.cantidad();
            resolvedItems.add(new ResolvedItem(
                    productoActual,
                    varianteSeleccionada,
                    itemColor,
                    itemTalle,
                    itemModelo,
                    item.cantidad(),
                    precioUnitario,
                    itemNotes,
                    resolvedUnits
            ));
        }

        // Comprobar el stock total solicitado por producto físico (los packs digitales no manejan stock físico).
        for (Map.Entry<Integer, Integer> requested : requestedByProduct.entrySet()) {
            Producto productoActual = resolvedItems.stream()
                    .map(ResolvedItem::producto)
                    .filter(producto -> producto.getId() == requested.getKey())
                    .findFirst()
                    .orElseThrow();

            if (productoActual.getTipo() == TipoProducto.DIGITAL_PACK) {
                continue;
            }

            if (requested.getValue() > productoActual.getStock()) {
                throw error(
                        HttpStatus.CONFLICT,
                        "No hay stock suficiente de " + productoActual.getNombre()
                                + ". Disponible: " + productoActual.getStock() + "."
                );
            }
        }

        boolean esDigitalPuro = resolvedItems.stream()
                .allMatch(item -> item.producto().getTipo() == TipoProducto.DIGITAL_PACK);
        String formaEntrega;
        if (esDigitalPuro) {
            formaEntrega = "digital";
        } else {
            if (formaEntregaSolicitada.isBlank()) {
                throw error(HttpStatus.BAD_REQUEST, "Elegí una forma de entrega.");
            }
            if (!formaEntregaSolicitada.equals("retiro") && !formaEntregaSolicitada.equals("envio")) {
                throw error(HttpStatus.BAD_REQUEST, "Elegí una forma de entrega válida.");
            }
            formaEntrega = formaEntregaSolicitada;
        }

        if (!Double.isFinite(total.doubleValue())) {
            throw error(
                    HttpStatus.CONFLICT,
                    "El total del pedido excede el monto permitido."
            );
        }

        // Crear o actualizar el cliente.
        Cliente cliente = obtenerOActualizarCliente(
                nombre,
                telefono,
                email,
                direccion
        );

        // Cancelar pedidos anteriores en estado pendiente_pago del cliente para evitar acumulación
        if (cliente.getId() > 0) {
            List<Pedido> pendientesPagoAnteriores = pedidoRepository.findByClienteIdAndEstado(cliente.getId(), "pendiente_pago");
            for (Pedido anterior : pendientesPagoAnteriores) {
                disenoService.eliminarDisenosDelPedido(anterior.getId());
                anterior.setEstado("cancelado");
                pedidoRepository.save(anterior);
            }
        }

        // El pedido queda en pendiente_pago (o pendiente si es transferencia) y sin pagar.
        // El stock NO se descuenta en este método.
        boolean esTransferencia = request.metodoPago() != null && "transferencia".equalsIgnoreCase(request.metodoPago().trim());
        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setCantidad(totalQuantity);
        pedido.setMonto(total.doubleValue());
        pedido.setSaldoRestante(total.doubleValue());
        pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
        pedido.setEstado(esTransferencia ? "pendiente" : "pendiente_pago");
        if (esDigitalPuro) {
            pedido.setEstadoV3(EstadoPedidoV3.PENDIENTE_PAGO);
        }
        pedido.setPagado(false);
        pedido.setFechaEntrega(null);
        pedido.setEmailContacto(email.isBlank() ? null : email);
        pedido.setFormaEntrega(formaEntrega);
        pedido.setDireccionEntrega(
                !esDigitalPuro && formaEntrega.equals("envio") ? direccion : null
        );
        pedido.setNotas(notas.isBlank() ? null : notas);
        pedido.setDetalle("Pedido web con " + resolvedItems.size() + " artículos");

        for (ResolvedItem resolved : resolvedItems) {
            PedidoItem pedidoItem = new PedidoItem();

            pedidoItem.setPedido(pedido);
            pedidoItem.setProductoId(resolved.producto().getId());
            pedidoItem.setNombreProducto(resolved.producto().getNombre());
            pedidoItem.setPrecioUnitario(resolved.precioUnitario());
            pedidoItem.setCantidad(resolved.cantidad());
            pedidoItem.setNotas(resolved.notas().isBlank() ? null : resolved.notas());
            pedidoItem.setVariante(resolved.variante());
            pedidoItem.setColor(resolved.color().isBlank() ? null : resolved.color());
            pedidoItem.setTalle(resolved.talle().isBlank() ? null : resolved.talle());
            pedidoItem.setModelo(resolved.modelo().isBlank() ? null : resolved.modelo());
            pedido.getItems().add(pedidoItem);
        }

        Pedido guardado = pedidoRepository.save(pedido);

        // Asociar los diseños ya subidos a sus unidades correspondientes.
        // No se eliminan los archivos originales si ocurre un error.
        for (int itemIndex = 0; itemIndex < resolvedItems.size(); itemIndex++) {
            PedidoItem pedidoItem = guardado.getItems().get(itemIndex);

            List<ResolvedUnit> unidades =
                    resolvedItems.get(itemIndex).unidades();

            for (ResolvedUnit unidad : unidades) {
                if (unidad.disenos().isEmpty()) {
                    if (!unidad.notas().isBlank()) {
                        PedidoItemDiseno diseno = new PedidoItemDiseno();

                        diseno.setPedidoItem(pedidoItem);
                        diseno.setNumeroUnidad(unidad.numeroUnidad());
                        diseno.setNotas(unidad.notas());

                        disenoService.guardarDiseno(diseno, null);
                    }

                    continue;
                }

                for (ResolvedDesign design : unidad.disenos()) {
                    PedidoItemDiseno diseno = new PedidoItemDiseno();

                    diseno.setPedidoItem(pedidoItem);
                    diseno.setNumeroUnidad(unidad.numeroUnidad());

                    // Se conservan las notas de la unidad y la cara del diseño.
                    String notasFinales = unidad.notas();

                    if (!design.notas().isBlank()) {
                        notasFinales = notasFinales.isBlank()
                                ? design.notas()
                                : notasFinales + " - " + design.notas();
                    }

                    diseno.setNotas(
                            notasFinales.isBlank() ? null : notasFinales
                    );

                    diseno.setNombreArchivo(
                            design.archivoNombre().isBlank()
                                    ? null
                                    : design.archivoNombre()
                    );

                    String nombreArchivo =
                            design.archivoNombre().toLowerCase(Locale.ROOT);

                    diseno.setTipoContenido(
                            nombreArchivo.endsWith(".png")
                                    ? "image/png"
                                    : "image/jpeg"
                    );

                    diseno.setClaveAlmacenamiento(design.archivoClave());
                    diseno.setClavePreview(design.previewStorageKey());
                    diseno.setDisponible(true);

                    disenoService.guardarDiseno(diseno, null);
                }
            }
        }

        return new CheckoutPedidoResponse(
                guardado.getId(),
                guardado.getEstado(),
                resolvedItems.size(),
                total.doubleValue()
        );
    }

    private Cliente obtenerOActualizarCliente(
            String nombre,
            String telefono,
            String email,
            String direccion
    ) {
        Optional<Cliente> existente = email.isBlank()
                ? Optional.empty()
                : clienteRepository.findByEmailIgnoreCase(email);

        if (existente.isEmpty()) {
            existente = clienteRepository.findFirstByTelefonoOrderByIdAsc(telefono);
        }

        Cliente cliente = existente.orElseGet(Cliente::new);

        cliente.setNombre(nombre);
        cliente.setTelefono(telefono);

        if (!email.isBlank()) {
            cliente.setEmail(email);
        }

        if (!direccion.isBlank()) {
            cliente.setDireccion(direccion);
        }

        if (cliente.getFechaAlta() == null) {
            cliente.setFechaAlta(LocalDate.now());
        }

        return clienteRepository.save(cliente);
    }

    private void validarSolicitud(CheckoutPedidoRequest request) {
        if (request == null) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "No se recibieron los datos del pedido."
            );
        }

        if (request.nombre() == null
                || request.nombre().isBlank()
                || request.nombre().trim().length() > 120) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "Ingresá un nombre válido (máximo 120 caracteres)."
            );
        }

        if (request.telefono() == null
                || !request.telefono().trim().matches("[+0-9() .-]{7,25}")) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un teléfono válido.");
        }

        int digitosTelefono =
                request.telefono().replaceAll("\\D", "").length();

        if (digitosTelefono < 7 || digitosTelefono > 15) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un teléfono válido.");
        }

        String email = normalizarEmail(request.email());

        if (!email.isBlank()
                && (email.length() > 254
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            throw error(HttpStatus.BAD_REQUEST, "Ingresá un email válido.");
        }

        if (request.items() == null
                || request.items().isEmpty()
                || request.items().size() > MAX_ITEMS) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "El pedido debe tener entre 1 y 50 productos."
            );
        }
    }

    private String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizarTelefono(String telefono) {
        return telefono.replaceAll("\\D", "");
    }

    private String validarClavePreviewOpcional(String rawPreviewKey) {
        if (rawPreviewKey == null || rawPreviewKey.isBlank()) {
            return null;
        }
        String clean = rawPreviewKey.trim();
        if (!clean.startsWith("private/disenos-clientes/")
                || clean.length() <= "private/disenos-clientes/".length()
                || clean.contains("..")
                || clean.contains("\\")) {
            throw error(HttpStatus.BAD_REQUEST, "La clave de previsualización del mockup es inválida.");
        }
        return clean;
    }

    private String textoOpcional(String value) {
        return value == null ? "" : value.trim();
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ResolvedItem(
            Producto producto,
            ProductoVariante variante,
            String color,
            String talle,
            String modelo,
            int cantidad,
            double precioUnitario,
            String notas,
            List<ResolvedUnit> unidades
    ) {
    }

    private record ResolvedUnit(
            int numeroUnidad,
            String notas,
            List<ResolvedDesign> disenos
    ) {
    }

    private record ResolvedDesign(
            String archivoClave,
            String archivoNombre,
            String notas,
            String previewStorageKey
    ) {
    }
}

