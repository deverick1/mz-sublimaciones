
package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final PagoRepository pagoRepository;
    private final DisenoService disenoService;
    private final ApplicationEventPublisher eventPublisher;

    public PedidoService(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            PagoRepository pagoRepository,
            DisenoService disenoService
    ) {
        this(pedidoRepository, productoRepository, pagoRepository, disenoService, null);
    }

    @Autowired
    public PedidoService(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            PagoRepository pagoRepository,
            DisenoService disenoService,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher
    ) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.pagoRepository = pagoRepository;
        this.disenoService = disenoService;
        this.eventPublisher = eventPublisher;
    }
    
@Transactional
public Pedido confirmarPagoMercadoPago(
        int pedidoId,
        String orderId,
        java.math.BigDecimal importePagado
) {
    Pedido pedido = obtenerPedidoBloqueado(pedidoId);

    // Si Mercado Pago reenvía una notificación ya procesada,
    // no volver a descontar stock.
    if (pedido.isPagado()
            && ("produccion".equals(pedido.getEstado())
                || "terminado".equals(pedido.getEstado())
                || "entregado".equals(pedido.getEstado()))) {
        return pedido;
    }

    if (orderId == null
            || orderId.isBlank()
            || !orderId.equals(pedido.getMercadoPagoOrderId())) {
        throw error(
                HttpStatus.CONFLICT,
                "La orden de Mercado Pago no corresponde a este pedido."
        );
    }

    if (pedido.getFormaEntrega() == null) {
        throw error(
                HttpStatus.CONFLICT,
                "El pedido no está identificado como pedido web."
        );
    }

    if (!"pendiente_pago".equals(pedido.getEstado()) && !"pendiente".equals(pedido.getEstado())) {
        throw error(
                HttpStatus.CONFLICT,
                "El pedido no está pendiente de pago y no puede confirmarse."
        );
    }

    if (importePagado == null || importePagado.signum() <= 0) {
        throw error(
                HttpStatus.CONFLICT,
                "El importe pagado no es válido."
        );
    }

    java.math.BigDecimal importeEsperadoTotal =
            java.math.BigDecimal.valueOf(pedido.getMonto())
                    .setScale(2, java.math.RoundingMode.HALF_UP);
    java.math.BigDecimal importeEsperadoSenia =
            java.math.BigDecimal.valueOf(Math.round(pedido.getMonto() * 50.0) / 100.0)
                    .setScale(2, java.math.RoundingMode.HALF_UP);

    java.math.BigDecimal importeRecibido =
            importePagado.setScale(2, java.math.RoundingMode.HALF_UP);

    if (importeEsperadoTotal.compareTo(importeRecibido) != 0 && importeEsperadoSenia.compareTo(importeRecibido) != 0) {
        throw error(
                HttpStatus.CONFLICT,
                "El importe pagado no coincide con el total ni con la seña del 50% del pedido."
        );
    }

    Map<Integer, Integer> cantidades = cantidadesPorProducto(pedido);

    if (cantidades.isEmpty()) {
        throw error(
                HttpStatus.CONFLICT,
                "El pedido web no contiene productos para validar el stock."
        );
    }

    Map<Integer, Producto> productos = bloquearProductos(cantidades);

    // Primero se verifica todo el stock; todavía no se modifica.
    for (Map.Entry<Integer, Integer> entry : cantidades.entrySet()) {
        Producto actual = productos.get(entry.getKey());

        if (actual.getStock() < entry.getValue()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "No hay stock suficiente de " + actual.getNombre()
                            + ". Disponible: " + actual.getStock() + "."
            );
        }
    }

    // El pago y el descuento de stock se guardan en una transacción.
    for (Map.Entry<Integer, Integer> entry : cantidades.entrySet()) {
        Producto actual = productos.get(entry.getKey());
        actual.setStock(actual.getStock() - entry.getValue());
        productoRepository.save(actual);
    }

    double montoCobrado = importeRecibido.doubleValue();
    double nuevoSaldo = Math.max(0.0, Math.round((pedido.getMonto() - montoCobrado) * 100.0) / 100.0);
    boolean saldado = nuevoSaldo == 0.0;

    EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
    pedido.setPagado(saldado);
    pedido.setSaldoRestante(nuevoSaldo);
    pedido.setEstadoFinanciero(saldado ? Pedido.FINANCIERO_PAGADO : Pedido.FINANCIERO_SENIADO);
    iniciarProduccion(pedido);

    // [WEB-04] Registrar el movimiento en PagoRepository
    Pago pago = new Pago();
    pago.setPedido(pedido);
    pago.setCliente(pedido.getCliente());
    pago.setMonto(montoCobrado);
    pago.setMetodo("Mercado Pago");
    pago.setCanalRecepcion("Web");
    pago.setFecha(LocalDate.now());
    pago.setReferenciaComprobante("MP-ORD-" + orderId);
    pagoRepository.save(pago);

    Pedido guardado = pedidoRepository.save(pedido);
    PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
            eventPublisher,
            guardado,
            estadoAnterior,
            EstadoPedidoV3.EN_PRODUCCION
    );
    return guardado;
}

    @Transactional
    public Pedido confirmar(int pedidoId) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);

        if ("confirmado".equals(pedido.getEstado())) {
            iniciarProduccion(pedido);
            Pedido guardado = pedidoRepository.save(pedido);
            PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                    eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.EN_PRODUCCION);
            return guardado;
        }

        if (!"pendiente".equals(pedido.getEstado())) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Solo se pueden confirmar pedidos pendientes."
            );
        }

        // [PED-02] Los pedidos web requieren un pago total o seña verificada previamente.
        boolean tienePagoVerificado = pedido.isPagado()
                || Pedido.FINANCIERO_SENIADO.equals(pedido.getEstadoFinanciero())
                || pedido.getSaldoRestante() < pedido.getMonto();
        if (pedido.getFormaEntrega() != null && !tienePagoVerificado) {
            throw error(
                    HttpStatus.CONFLICT,
                    "No se puede confirmar el pedido web sin un pago o seña verificado."
            );
        }

        Map<Integer, Integer> cantidades = cantidadesPorProducto(pedido);

        if (cantidades.isEmpty()) {
            if (pedido.getFormaEntrega() != null) {
                throw error(
                        HttpStatus.CONFLICT,
                        "Este pedido web no tiene artículos del catálogo para validar el stock."
                );
            }

            iniciarProduccion(pedido);
            Pedido guardado = pedidoRepository.save(pedido);
            PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                    eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.EN_PRODUCCION);
            return guardado;
        }

        Map<Integer, Producto> productos = bloquearProductos(cantidades);

        for (Map.Entry<Integer, Integer> entry : cantidades.entrySet()) {
            Producto actual = productos.get(entry.getKey());
            if (actual.getStock() < entry.getValue()) {
                throw error(
                        HttpStatus.CONFLICT,
                        "No hay stock suficiente de " + actual.getNombre()
                                + ". Disponible: " + actual.getStock() + "."
                );
            }
        }

        for (Map.Entry<Integer, Integer> entry : cantidades.entrySet()) {
            Producto actual = productos.get(entry.getKey());
            actual.setStock(actual.getStock() - entry.getValue());
            productoRepository.save(actual);
        }

        iniciarProduccion(pedido);

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.EN_PRODUCCION);
        return guardado;
    }

    @Transactional
    public Pedido cancelar(int pedidoId) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        String estado = pedido.getEstado();
        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);

        if ("pendiente".equals(estado) || "pendiente_pago".equals(estado) || "pendiente_sena".equals(estado)) {
            disenoService.eliminarDisenosDelPedido(pedidoId);
            pedido.setEstado("cancelado");
            if (pedido.getEstadoV3() != null) {
                pedido.setEstadoV3(EstadoPedidoV3.CANCELADO);
            }
            Pedido guardado = pedidoRepository.save(pedido);
            PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                    eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.CANCELADO);
            return guardado;
        }

        if ("confirmado".equals(estado) || "senado".equals(estado)) {
            pedido.setEstado("cancelado");
            if (pedido.getEstadoV3() != null) {
                pedido.setEstadoV3(EstadoPedidoV3.CANCELADO);
            }
            Pedido guardado = pedidoRepository.save(pedido);
            PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                    eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.CANCELADO);
            return guardado;
        }

        if (!"produccion".equals(estado) && !"en_produccion".equals(estado)) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Solo se pueden cancelar pedidos pendientes o en producción."
            );
        }

        Map<Integer, Integer> cantidades = cantidadesPorProducto(pedido);
        Map<Integer, Producto> productos = bloquearProductos(cantidades);

        for (Map.Entry<Integer, Integer> entry : cantidades.entrySet()) {
            Producto actual = productos.get(entry.getKey());
            try {
                actual.setStock(
                        Math.addExact(actual.getStock(), entry.getValue())
                );
            } catch (ArithmeticException exception) {
                throw error(
                        HttpStatus.CONFLICT,
                        "No se pudo reponer el stock de " + actual.getNombre()
                                + " porque supera el máximo permitido."
                );
            }

            productoRepository.save(actual);
        }

        pedido.setEstado("cancelado");
        if (pedido.getEstadoV3() != null) {
            pedido.setEstadoV3(EstadoPedidoV3.CANCELADO);
        }

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.CANCELADO);
        return guardado;
    }

    @Transactional
    public Pedido marcarTerminado(int pedidoId) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);

        if (!"produccion".equals(pedido.getEstado()) && !"en_produccion".equals(pedido.getEstado())) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Solo se pueden terminar pedidos en producción."
            );
        }

        pedido.setEstado("terminado");
        if (pedido.getEstadoV3() != null) {
            pedido.setEstadoV3(EstadoPedidoV3.TERMINADO);
        }

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.TERMINADO);
        PedidoAcreditacionSupport.publicarNotificacionSiAplica(
                eventPublisher,
                guardado,
                TipoNotificacionEmail.PEDIDO_TERMINADO
        );
        return guardado;
    }

    @Transactional
    public Pedido marcarEntregado(int pedidoId) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        EstadoPedidoV3 estadoAnterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);

        if (!"terminado".equals(pedido.getEstado())) {
            throw error(
                    HttpStatus.CONFLICT,
                    "Solo se pueden entregar pedidos terminados."
            );
        }

        pedido.setEstado("entregado");
        if (pedido.getEstadoV3() != null) {
            pedido.setEstadoV3(EstadoPedidoV3.ENTREGADO);
        }

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher, guardado, estadoAnterior, EstadoPedidoV3.ENTREGADO);
        return guardado;
    }

    @Transactional
    public Pedido cambiarEstado(int pedidoId, String nuevoEstadoRaw) {
        String raw = nuevoEstadoRaw == null ? "" : nuevoEstadoRaw.trim().toLowerCase(Locale.ROOT);
        String estadoNormalizado;
        EstadoPedidoV3 estadoV3Destino;
        switch (raw) {
            case "pendiente" -> {
                estadoNormalizado = "pendiente";
                estadoV3Destino = EstadoPedidoV3.PENDIENTE_SENA;
            }
            case "confirmado" -> {
                estadoNormalizado = "confirmado";
                estadoV3Destino = EstadoPedidoV3.CONFIRMADO;
            }
            case "produccion", "en_produccion" -> {
                estadoNormalizado = "produccion";
                estadoV3Destino = EstadoPedidoV3.EN_PRODUCCION;
            }
            case "terminado" -> {
                estadoNormalizado = "terminado";
                estadoV3Destino = EstadoPedidoV3.TERMINADO;
            }
            case "entregado" -> {
                estadoNormalizado = "entregado";
                estadoV3Destino = EstadoPedidoV3.ENTREGADO;
            }
            case "cancelado" -> {
                estadoNormalizado = "cancelado";
                estadoV3Destino = EstadoPedidoV3.CANCELADO;
            }
            default -> throw error(
                    HttpStatus.BAD_REQUEST,
                    "Estado de pedido inválido. Estados permitidos: pendiente, confirmado, produccion, terminado, entregado, cancelado."
            );
        }

        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        EstadoPedidoV3 estadoV3Anterior = PedidoAcreditacionSupport.resolverEstadoV3Actual(pedido);
        String estadoAnterior = pedido.getEstado() == null
                ? ""
                : pedido.getEstado().trim().toLowerCase(Locale.ROOT);

        pedido.setEstado(estadoNormalizado);
        if (pedido.getEstadoV3() != null || estadoV3Destino != EstadoPedidoV3.PENDIENTE_SENA) {
            pedido.setEstadoV3(estadoV3Destino);
        }

        if ("produccion".equals(estadoNormalizado) && pedido.getFechaInicioProduccion() == null) {
            LocalDateTime inicio = LocalDateTime.now();
            pedido.setFechaInicioProduccion(inicio);
            pedido.getItems().forEach(item ->
                    item.getDisenos().forEach(diseno -> {
                        if (diseno.getFechaExpiracion() == null) {
                            diseno.setFechaExpiracion(inicio.plusDays(7));
                        }
                    })
            );
        }

        Pedido guardado = pedidoRepository.save(pedido);
        PedidoAcreditacionSupport.publicarCambioEstadoSiAplica(
                eventPublisher,
                guardado,
                estadoV3Anterior,
                estadoV3Destino
        );
        if ("terminado".equals(estadoNormalizado) && !"terminado".equals(estadoAnterior)) {
            PedidoAcreditacionSupport.publicarNotificacionSiAplica(
                    eventPublisher,
                    guardado,
                    TipoNotificacionEmail.PEDIDO_TERMINADO
            );
        }
        return guardado;
    }

    @Transactional
    public Pedido actualizarFechaEntrega(int pedidoId, String fechaEntregaRaw) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);
        if (fechaEntregaRaw == null || fechaEntregaRaw.isBlank()) {
            pedido.setFechaEntrega(null);
            return pedidoRepository.save(pedido);
        }

        try {
            LocalDate fecha = LocalDate.parse(fechaEntregaRaw.trim());
            pedido.setFechaEntrega(fecha);
            return pedidoRepository.save(pedido);
        } catch (DateTimeParseException exception) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "La fecha de entrega debe tener el formato AAAA-MM-DD."
            );
        }
    }

    @Transactional
    public Pedido actualizarDatos(int pedidoId, Pedido datos, Cliente cliente, Producto producto) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);

        if (!"pendiente".equals(pedido.getEstado()) && !"pendiente_pago".equals(pedido.getEstado())) {
            if (cambiaronDatosComerciales(pedido, datos, cliente, producto)) {
                throw error(
                        HttpStatus.CONFLICT,
                        "No se pueden modificar productos, cantidades ni importes después de confirmar el pedido."
                );
            }
        } else {
            pedido.setCliente(cliente);
            pedido.setProducto(producto);
            pedido.setDetalle(datos.getDetalle());
            pedido.setCantidad(datos.getCantidad());
            pedido.setMonto(datos.getMonto());
            if (producto != null && (pedido.getItems() == null || pedido.getItems().size() <= 1)) {
                if (pedido.getItems().isEmpty()) {
                    PedidoItem item = new PedidoItem();
                    item.setPedido(pedido);
                    pedido.getItems().add(item);
                }
                PedidoItem item = pedido.getItems().get(0);
                item.setProductoId(producto.getId());
                item.setNombreProducto(producto.getNombre());
                item.setPrecioUnitario(producto.getPrecio());
                item.setCantidad(datos.getCantidad() > 0 ? datos.getCantidad() : 1);
                item.setNotas(datos.getDetalle());
            }
        }

        pedido.setFechaEntrega(datos.getFechaEntrega());

        // Los pedidos web solo pueden cambiar su estado de pago
        // mediante el flujo de confirmación verificada de Mercado Pago.
        if (pedido.getFormaEntrega() != null) {
            if (datos.isPagado() != pedido.isPagado()) {
                throw error(
                        HttpStatus.CONFLICT,
                        "El estado de pago de los pedidos web debe actualizarse mediante la confirmación verificada de Mercado Pago."
                );
            }
        } else {
            pedido.setPagado(datos.isPagado());
        }

        if (pedido.isPagado()) {
            pedido.setSaldoRestante(0.0);
            pedido.setEstadoFinanciero(Pedido.FINANCIERO_PAGADO);
        } else {
            List<Pago> pagos = pagoRepository.findByPedidoId(pedidoId);
            double totalPagado = pagos.stream().mapToDouble(Pago::getMonto).sum();
            double nuevoSaldo = Math.max(0.0, pedido.getMonto() - totalPagado);
            pedido.setSaldoRestante(nuevoSaldo);
            if (nuevoSaldo == 0.0 && pedido.getMonto() > 0) {
                pedido.setEstadoFinanciero(Pedido.FINANCIERO_PAGADO);
                pedido.setPagado(true);
            } else if (totalPagado > 0) {
                pedido.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);
            } else {
                pedido.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
            }
        }

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public void eliminar(int pedidoId) {
        Pedido pedido = obtenerPedidoBloqueado(pedidoId);

        validarPuedeEliminar(pedido);
        desvincularPagos(pedidoId);
        disenoService.eliminarDisenosDelPedido(pedidoId);

        pedidoRepository.delete(pedido);
    }

    @Transactional
    public void eliminarTodos() {
        var pedidos = pedidoRepository.findAllForUpdate();

        pedidos.forEach(this::validarPuedeEliminar);

        pedidos.forEach(
                pedido -> disenoService.eliminarDisenosDelPedido(pedido.getId())
        );

        pagoRepository.findAll().stream()
                .filter(pago -> pago.getPedido() != null)
                .forEach(pago -> {
                    pago.setPedido(null);
                    pagoRepository.save(pago);
                });

        pedidoRepository.deleteAll(pedidos);
    }

    private boolean cambiaronDatosComerciales(Pedido actual, Pedido nuevos, Cliente cliente, Producto producto) {
        return !mismoId(actual.getCliente(), cliente)
                || !mismoId(actual.getProducto(), producto)
                || !java.util.Objects.equals(actual.getDetalle(), nuevos.getDetalle())
                || actual.getCantidad() != nuevos.getCantidad()
                || Double.compare(
                        actual.getMonto(),
                        nuevos.getMonto()
                ) != 0;
    }

    private boolean mismoId(Object actual, Object nuevo) {
        if (actual == null || nuevo == null) {
            return actual == nuevo;
        }

        if (actual instanceof Cliente actualCliente
                && nuevo instanceof Cliente nuevoCliente) {
            return actualCliente.getId() == nuevoCliente.getId();
        }

        if (actual instanceof Producto actualProducto && nuevo instanceof Producto nuevoProducto) {
            return actualProducto.getId() == nuevoProducto.getId();
        }

        return false;
    }

    private void validarPuedeEliminar(Pedido pedido) {
        if ("produccion".equals(pedido.getEstado())
                || "terminado".equals(pedido.getEstado())
                || "entregado".equals(pedido.getEstado())) {
            throw error(
                    HttpStatus.CONFLICT,
                    "No se puede eliminar un pedido que ya descontó stock. "
                            + "Cancelalo antes si todavía está en producción."
            );
        }
    }

    private void desvincularPagos(int pedidoId) {
        for (Pago pago : pagoRepository.findByPedidoId(pedidoId)) {
            pago.setPedido(null);
            pagoRepository.save(pago);
        }
    }

    private void iniciarProduccion(Pedido pedido) {
        LocalDateTime inicio = pedido.getFechaInicioProduccion() != null
                ? pedido.getFechaInicioProduccion()
                : LocalDateTime.now();

        pedido.setEstado("produccion");
        if (pedido.getEstadoV3() != null) {
            pedido.setEstadoV3(EstadoPedidoV3.EN_PRODUCCION);
        }
        pedido.setFechaInicioProduccion(inicio);

        pedido.getItems().forEach(item ->
                item.getDisenos().forEach(diseno ->
                        diseno.setFechaExpiracion(inicio.plusDays(7))
                )
        );
    }

    private Pedido obtenerPedidoBloqueado(int pedidoId) {
        return pedidoRepository.findByIdForUpdate(pedidoId)
                .orElseThrow(() ->
                        error(HttpStatus.NOT_FOUND, "Pedido no encontrado.")
                );
    }

    private Map<Integer, Integer> cantidadesPorProducto(Pedido pedido) {
        Map<Integer, Integer> cantidades = new TreeMap<>();
        if (pedido.getItems() != null && !pedido.getItems().isEmpty()) {
            for (PedidoItem item : pedido.getItems()) {
                if (item.getProductoId() <= 0 || item.getCantidad() <= 0) {
                    throw error(HttpStatus.CONFLICT, "El pedido contiene un artículo inválido.");
                }
                try {
                    cantidades.merge(item.getProductoId(), item.getCantidad(), Math::addExact);
                } catch (ArithmeticException exception) {
                    throw error(HttpStatus.CONFLICT, "La cantidad total del pedido es inválida.");
                }
            }
        } else if (pedido.getProducto() != null && pedido.getCantidad() > 0) {
            cantidades.put(pedido.getProducto().getId(), pedido.getCantidad());
        }

        return cantidades;
    }

    private Map<Integer, Producto> bloquearProductos(Map<Integer, Integer> cantidades) {
        Map<Integer, Producto> productos = new TreeMap<>();
        for (Integer id : cantidades.keySet()) {
            Producto actual = productoRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> error(HttpStatus.CONFLICT,
                            "Uno de los productos del pedido ya no existe."));
            productos.put(id, actual);
        }

        return productos;
    }

    private ResponseStatusException error(
            HttpStatus status,
            String message
    ) {
        return new ResponseStatusException(status, message);
    }
}
