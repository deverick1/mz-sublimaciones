package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.CheckoutArchivoRequest;
import com.analista.mzsublimaciones.dto.request.CheckoutProItemRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.response.CotizacionItemInterno;
import com.analista.mzsublimaciones.dto.response.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.dto.request.CotizacionItemRequest;
import com.analista.mzsublimaciones.dto.response.PedidoEstadoCambiadoEvent;
import com.analista.mzsublimaciones.dto.response.PedidoNotificacionEvent;
import com.analista.mzsublimaciones.model.CanalPedido;
import com.analista.mzsublimaciones.model.CaraDiseno;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.MovimientoStock;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.model.PedidoItem;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TipoMovimientoStock;
import com.analista.mzsublimaciones.model.TipoNotificacionEmail;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Utilidades compartidas de acreditación contable ({@link BigDecimal}), transición de estados v3.1,
 * descuento de inventario "A Producir" y validación de diseños privados para Checkout Web,
 * Mostrador Presencial y Caja de Saldos.
 */
final class PedidoAcreditacionSupport {

    static final String PRIVATE_DISENOS_PREFIX = "private/disenos-clientes/";
    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private PedidoAcreditacionSupport() {
    }

    static BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal scaleNullable(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal resolverTotal(Pedido pedido) {
        if (pedido.getTotalDecimal() != null) {
            return scale(pedido.getTotalDecimal());
        }
        return scale(BigDecimal.valueOf(Math.max(0.0, pedido.getMonto())));
    }

    static BigDecimal resolverMontoPagado(Pedido pedido) {
        if (pedido.getMontoPagado() != null) {
            return scale(pedido.getMontoPagado().max(BigDecimal.ZERO));
        }
        BigDecimal total = resolverTotal(pedido);
        BigDecimal saldo = resolverSaldoPendiente(pedido);
        return scale(total.subtract(saldo).max(BigDecimal.ZERO));
    }

    static BigDecimal resolverSaldoPendiente(Pedido pedido) {
        if (pedido.getSaldoPendiente() != null) {
            return scale(pedido.getSaldoPendiente().max(BigDecimal.ZERO));
        }
        return scale(BigDecimal.valueOf(Math.max(0.0, pedido.getSaldoRestante())));
    }

    static List<CotizacionItemRequest> toCotizacionItemRequests(List<CheckoutProItemRequest> items) {
        return items.stream()
                .map(it -> new CotizacionItemRequest(
                        it.productoId(),
                        it.tarifaEstampadoId(),
                        it.insumoBaseId(),
                        it.tecnica(),
                        it.cantidad(),
                        it.talle(),
                        it.color()
                ))
                .toList();
    }

    static void validarClaveArchivoPrivado(String storageKey, String errorMessage) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
        }
        String clean = storageKey.trim();
        if (!clean.startsWith(PRIVATE_DISENOS_PREFIX)
                || clean.length() <= PRIVATE_DISENOS_PREFIX.length()
                || clean.contains("..")
                || clean.contains("\\")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
        }
    }

    static void validarClavePreviewOpcional(String previewStorageKey, String errorMessage) {
        if (previewStorageKey == null || previewStorageKey.isBlank()) {
            return;
        }
        validarClaveArchivoPrivado(previewStorageKey, errorMessage);
    }

    static void validarGeometriaArchivo(CheckoutArchivoRequest req) {
        if (req == null) {
            return;
        }
        BigDecimal maxPct = new BigDecimal("100");
        BigDecimal minAng = new BigDecimal("-180");
        BigDecimal maxAng = new BigDecimal("180");
        BigDecimal maxCm = new BigDecimal("200");

        if (req.posXPct() != null && (req.posXPct().compareTo(BigDecimal.ZERO) < 0 || req.posXPct().compareTo(maxPct) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La posición horizontal de la estampa (posXPct) debe estar entre 0 y 100");
        }
        if (req.posYPct() != null && (req.posYPct().compareTo(BigDecimal.ZERO) < 0 || req.posYPct().compareTo(maxPct) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La posición vertical de la estampa (posYPct) debe estar entre 0 y 100");
        }
        if (req.anguloGrados() != null && (req.anguloGrados().compareTo(minAng) < 0 || req.anguloGrados().compareTo(maxAng) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El ángulo de rotación de la estampa (anguloGrados) debe estar entre -180 y 180");
        }
        if ((req.anchoCm() != null && (req.anchoCm().compareTo(BigDecimal.ZERO) <= 0 || req.anchoCm().compareTo(maxCm) > 0))
                || (req.altoCm() != null && (req.altoCm().compareTo(BigDecimal.ZERO) <= 0 || req.altoCm().compareTo(maxCm) > 0))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Las dimensiones físicas de la estampa (anchoCm / altoCm) deben ser mayores a cero");
        }
        if (req.dpiCalculado() != null && (req.dpiCalculado() < 0 || req.dpiCalculado() > 10000)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El valor dpiCalculado no puede ser negativo");
        }
    }

    static void validarArchivosDobleCara(
            List<CheckoutProItemRequest> reqItems,
            List<CotizacionItemInterno> cotizados
    ) {
        for (int i = 0; i < cotizados.size(); i++) {
            CotizacionItemPublicoDto pub = cotizados.get(i).publico();
            if (!pub.requiereDosCaras()) {
                continue;
            }
            CheckoutProItemRequest reqItem = reqItems.get(i);
            Set<CaraDiseno> caras = EnumSet.noneOf(CaraDiseno.class);
            if (reqItem.archivos() != null) {
                for (CheckoutArchivoRequest arch : reqItem.archivos()) {
                    if (arch != null && arch.cara() != null) {
                        caras.add(arch.cara());
                    }
                }
            }
            if (!caras.contains(CaraDiseno.FRENTE) || !caras.contains(CaraDiseno.ESPALDA)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La estampa Frente + espalda requiere archivos FRENTE y ESPALDA completos"
                );
            }
        }
    }

    static PedidoItem construirPedidoItem(
            Pedido pedido,
            CotizacionItemInterno itemCot,
            CheckoutProItemRequest itemReq
    ) {
        CotizacionItemPublicoDto pub = itemCot.publico();
        PedidoItem item = new PedidoItem();
        item.setPedido(pedido);
        item.setProductoId(pub.productoId());
        item.setNombreProducto(pub.nombreProducto());
        item.setTarifaEstampadoId(pub.tarifaEstampadoId());
        item.setInsumoBaseId(pub.insumoBaseId());
        item.setTecnicaAplicada(pub.tecnicaAplicada());
        item.setCantidad(pub.cantidad());
        item.setTalle(pub.talle());
        item.setColor(pub.color());
        item.setNotas(itemReq.notasDiseno());
        item.setPrecioUnitarioAplicado(scale(pub.precioUnitarioAplicado()));
        item.setCostoUnitarioAplicado(scale(itemCot.costoUnitarioAplicado()));
        item.setSubtotalDecimal(scale(pub.subtotal()));
        item.setPrecioUnitario(scale(pub.precioUnitarioAplicado()).doubleValue());
        item.setDescargaHabilitada(false);
        return item;
    }

    static DetallePedidoArchivo toDetalleArchivoEntity(PedidoItem item, CheckoutArchivoRequest req) {
        DetallePedidoArchivo archivo = new DetallePedidoArchivo();
        archivo.setPedidoItem(item);
        archivo.setCara(req.cara() != null ? req.cara() : CaraDiseno.UNICA);
        archivo.setStorageKey(req.storageKey().trim());
        archivo.setNombreOriginal(req.nombreOriginal() != null && !req.nombreOriginal().isBlank()
                ? req.nombreOriginal().trim()
                : extraerNombreDesdeClave(req.storageKey()));
        archivo.setContentType(req.contentType());
        archivo.setTamanoBytes(req.tamanoBytes());
        archivo.setPosXPct(scaleNullable(req.posXPct()));
        archivo.setPosYPct(scaleNullable(req.posYPct()));
        archivo.setAnguloGrados(scaleNullable(req.anguloGrados()));
        archivo.setAnchoCm(scaleNullable(req.anchoCm()));
        archivo.setAltoCm(scaleNullable(req.altoCm()));
        archivo.setDpiCalculado(req.dpiCalculado());
        archivo.setPreviewStorageKey(req.previewStorageKey() != null && !req.previewStorageKey().isBlank()
                ? req.previewStorageKey().trim()
                : null);
        return archivo;
    }

    static String construirDetalleResumen(CotizacionCarritoInterna cotizacion) {
        List<CotizacionItemInterno> items = cotizacion.items();
        if (items.isEmpty()) {
            return "Pedido";
        }
        String primero = items.get(0).publico().nombreProducto();
        if (items.size() == 1) {
            return primero + " x" + items.get(0).publico().cantidad();
        }
        return primero + " (+" + (items.size() - 1) + " ítem/s)";
    }

    static ResultadoAcreditacion aplicarAcreditacionPago(
            Pedido pedido,
            BigDecimal nuevoPagado,
            BigDecimal totalPedido,
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            Usuario operador,
            String prefijoMotivoStock
    ) {
        BigDecimal nuevoSaldo = totalPedido.compareTo(BigDecimal.ZERO) > 0
                ? scale(totalPedido.subtract(nuevoPagado).max(BigDecimal.ZERO))
                : ZERO;
        boolean saldado = totalPedido.compareTo(BigDecimal.ZERO) > 0 && nuevoSaldo.compareTo(BigDecimal.ZERO) == 0;

        pedido.setMontoPagado(scale(nuevoPagado));
        pedido.setSaldoPendiente(nuevoSaldo);
        pedido.setSaldoRestante(nuevoSaldo.doubleValue());
        pedido.setPagado(saldado);
        pedido.setEstadoFinanciero(saldado ? Pedido.FINANCIERO_PAGADO : Pedido.FINANCIERO_SENIADO);

        ClasificacionItems clasificacion = clasificarItems(pedido.getItems(), productoRepository);

        if (!clasificacion.tieneFisico() && clasificacion.tieneDigital()) {
            if (saldado) {
                pedido.setEstadoV3(EstadoPedidoV3.PAGADO_DISPONIBLE);
                pedido.setEstado("pagado_disponible");
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), true);
            } else {
                pedido.setEstadoV3(EstadoPedidoV3.SENADO);
                pedido.setEstado("senado");
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), false);
            }
        } else {
            if (pedido.getEstadoV3() == null
                    || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_SENA
                    || pedido.getEstadoV3() == EstadoPedidoV3.PENDIENTE_PAGO) {
                pedido.setEstadoV3(EstadoPedidoV3.CONFIRMADO);
                pedido.setEstado("confirmado");
            }
            if (!pedido.isStockDescontado()) {
                descontarStockAProducir(
                        pedido,
                        clasificacion.productosPorId(),
                        insumoBaseRepository,
                        movimientoStockRepository,
                        operador,
                        prefijoMotivoStock
                );
            }
            if (clasificacion.tieneDigital() && saldado) {
                habilitarDescargasDigitales(pedido.getItems(), clasificacion.productosPorId(), true);
            }
        }

        boolean descargasHabilitadas = clasificacion.tieneDigital() && saldado;
        return new ResultadoAcreditacion(saldado, descargasHabilitadas, clasificacion.tieneDigital(), clasificacion.tieneFisico());
    }

    static ClasificacionItems clasificarItems(List<PedidoItem> items, ProductoRepository productoRepository) {
        boolean tieneFisico = false;
        boolean tieneDigital = false;
        Map<Integer, Producto> productosPorId = new HashMap<>();

        if (items != null) {
            for (PedidoItem item : items) {
                Producto producto = productosPorId.computeIfAbsent(
                        item.getProductoId(),
                        id -> productoRepository.findById(id).orElse(null)
                );
                if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                    tieneDigital = true;
                } else {
                    tieneFisico = true;
                }
            }
        }
        return new ClasificacionItems(tieneFisico, tieneDigital, productosPorId);
    }

    static void habilitarDescargasDigitales(
            List<PedidoItem> items,
            Map<Integer, Producto> productosPorId,
            boolean habilitar
    ) {
        if (items == null) {
            return;
        }
        for (PedidoItem item : items) {
            Producto producto = productosPorId.get(item.getProductoId());
            if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                item.setDescargaHabilitada(habilitar);
            }
        }
    }

    static void descontarStockAProducir(
            Pedido pedido,
            Map<Integer, Producto> productosPorId,
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            Usuario operador,
            String prefijoMotivo
    ) {
        if (pedido.getItems() != null) {
            for (PedidoItem item : pedido.getItems()) {
                Producto producto = productosPorId.get(item.getProductoId());
                if (producto != null && producto.getTipo() == TipoProducto.DIGITAL_PACK) {
                    continue;
                }
                if (item.getInsumoBaseId() == null) {
                    continue;
                }

                InsumoBase insumo = insumoBaseRepository.findByIdForUpdate(item.getInsumoBaseId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Insumo base vinculado no encontrado"));

                int cantidad = Math.max(0, item.getCantidad());
                int nuevoStock = insumo.getStockActual() - cantidad;
                insumo.setStockActual(nuevoStock);
                insumoBaseRepository.save(insumo);

                if (nuevoStock < 0) {
                    pedido.setRequiereReposicion(true);
                }

                MovimientoStock movimiento = new MovimientoStock();
                movimiento.setInsumoBase(insumo);
                movimiento.setTipo(TipoMovimientoStock.VENTA);
                movimiento.setCantidadDelta(-cantidad);
                movimiento.setStockResultante(nuevoStock);
                movimiento.setPedidoId(pedido.getId());
                movimiento.setUsuario(operador);
                movimiento.setMotivo(prefijoMotivo + " " + (pedido.getCodigo() != null ? pedido.getCodigo() : "#" + pedido.getId()));
                movimientoStockRepository.save(movimiento);
            }
        }
        pedido.setStockDescontado(true);
    }

    private static String extraerNombreDesdeClave(String storageKey) {
        int slash = storageKey.lastIndexOf('/');
        return slash >= 0 && slash + 1 < storageKey.length() ? storageKey.substring(slash + 1) : "diseno";
    }

    static String normalizarEstadoLegacyPedido(EstadoPedidoV3 estadoV3) {
        if (estadoV3 == null) {
            return "pendiente";
        }
        return estadoV3.name().toLowerCase(Locale.ROOT);
    }

    static void publicarNotificacionSiAplica(
            ApplicationEventPublisher publisher,
            Pedido pedido,
            TipoNotificacionEmail tipo
    ) {
        if (publisher != null && pedido != null && tipo != null) {
            publisher.publishEvent(new PedidoNotificacionEvent(pedido.getId(), tipo));
        }
    }

    static void publicarCambioEstadoSiAplica(
            ApplicationEventPublisher publisher,
            Pedido pedido,
            EstadoPedidoV3 estadoAnterior,
            EstadoPedidoV3 estadoNuevo
    ) {
        if (publisher == null || pedido == null || pedido.getId() <= 0 || estadoNuevo == null) {
            return;
        }
        if (estadoAnterior != null && estadoAnterior == estadoNuevo) {
            return;
        }
        publisher.publishEvent(new PedidoEstadoCambiadoEvent(pedido.getId(), estadoAnterior, estadoNuevo));
    }

    static EstadoPedidoV3 resolverEstadoV3Actual(Pedido pedido) {
        if (pedido == null) {
            return null;
        }
        if (pedido.getEstadoV3() != null) {
            return pedido.getEstadoV3();
        }
        String legacy = pedido.getEstado() == null ? "" : pedido.getEstado().trim().toLowerCase(Locale.ROOT);
        return switch (legacy) {
            case "pendiente_pago" -> EstadoPedidoV3.PENDIENTE_PAGO;
            case "pendiente", "pendiente_sena" -> EstadoPedidoV3.PENDIENTE_SENA;
            case "senado" -> EstadoPedidoV3.SENADO;
            case "confirmado" -> EstadoPedidoV3.CONFIRMADO;
            case "produccion", "en_produccion" -> EstadoPedidoV3.EN_PRODUCCION;
            case "terminado" -> EstadoPedidoV3.TERMINADO;
            case "entregado" -> EstadoPedidoV3.ENTREGADO;
            case "pagado_disponible" -> EstadoPedidoV3.PAGADO_DISPONIBLE;
            case "cancelado" -> EstadoPedidoV3.CANCELADO;
            default -> null;
        };
    }

    static String resolverClienteNombre(Pedido pedido) {
        Cliente cliente = pedido.getCliente();
        if (cliente == null) {
            return pedido.getCanal() == CanalPedido.PRESENCIAL ? "Mostrador" : "Cliente";
        }
        String nombre = cliente.getNombre() != null ? cliente.getNombre().trim() : "";
        String apellido = cliente.getApellido() != null ? cliente.getApellido().trim() : "";
        String completo = (nombre + " " + apellido).trim();
        if (!completo.isBlank()) {
            return completo;
        }
        return pedido.getCanal() == CanalPedido.PRESENCIAL ? "Mostrador" : "Cliente";
    }

    record ClasificacionItems(
            boolean tieneFisico,
            boolean tieneDigital,
            Map<Integer, Producto> productosPorId
    ) {
    }

    record ResultadoAcreditacion(
            boolean saldado,
            boolean descargasHabilitadas,
            boolean tieneDigital,
            boolean tieneFisico
    ) {
    }
}
