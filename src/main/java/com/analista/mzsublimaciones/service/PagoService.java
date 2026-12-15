package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.request.RegistrarPagoRequest;
import com.analista.mzsublimaciones.model.Cliente;
import com.analista.mzsublimaciones.model.EstadoPedidoV3;
import com.analista.mzsublimaciones.model.Pago;
import com.analista.mzsublimaciones.model.Pedido;
import com.analista.mzsublimaciones.repository.ClienteRepository;
import com.analista.mzsublimaciones.repository.PagoRepository;
import com.analista.mzsublimaciones.repository.PedidoRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PagoService {

    private final PagoRepository pagoRepository;
    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;

    public PagoService(
            PagoRepository pagoRepository,
            PedidoRepository pedidoRepository,
            ClienteRepository clienteRepository
    ) {
        this(pagoRepository, pedidoRepository, clienteRepository, null);
    }

    @Autowired
    public PagoService(
            PagoRepository pagoRepository,
            PedidoRepository pedidoRepository,
            ClienteRepository clienteRepository,
            ProductoRepository productoRepository
    ) {
        this.pagoRepository = pagoRepository;
        this.pedidoRepository = pedidoRepository;
        this.clienteRepository = clienteRepository;
        this.productoRepository = productoRepository;
    }

    public List<Pago> listarPagos() {
        return pagoRepository.findAll();
    }

    public Optional<Pago> obtenerPago(Integer id) {
        return pagoRepository.findById(id);
    }

    public List<Pago> listarPagosPorPedido(Integer pedidoId) {
        return pagoRepository.findByPedidoId(pedidoId);
    }

    @Transactional
    public Pago registrarPago(RegistrarPagoRequest request) {
        validarCamposObligatorios(request);

        Integer pedidoId = request.obtenerPedidoId();
        Double monto = request.getMonto();
        String metodoNormalizado = normalizarMetodo(request.obtenerMetodo());

        if (monto <= 0.0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto del pago debe ser mayor a cero");
        }

        if ("Transferencia".equalsIgnoreCase(metodoNormalizado)) {
            String referencia = request.obtenerReferencia();
            if (referencia == null || referencia.isBlank()) {
                throw error(HttpStatus.BAD_REQUEST, "El número de comprobante o referencia es obligatorio para transferencias");
            }
        }

        Pedido pedido = pedidoRepository.findByIdForUpdate(pedidoId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pedido no encontrado"));

        BigDecimal montoPago = BigDecimal.valueOf(monto).setScale(2, RoundingMode.HALF_UP);
        BigDecimal saldoActual = BigDecimal.valueOf(pedido.getSaldoRestante()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal montoTotal = BigDecimal.valueOf(pedido.getMonto()).setScale(2, RoundingMode.HALF_UP);

        if (montoPago.compareTo(saldoActual) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "El monto ingresado excede el saldo restante del pedido");
        }

        List<Pago> pagosPrevios = pagoRepository.findByPedidoId(pedidoId);
        boolean esPrimerPago = pagosPrevios.isEmpty() || saldoActual.compareTo(montoTotal) == 0;

        if (esPrimerPago) {
            BigDecimal seniaMinima = montoTotal.multiply(BigDecimal.valueOf(0.5)).setScale(2, RoundingMode.HALF_UP);
            if (montoPago.compareTo(seniaMinima) < 0) {
                throw error(HttpStatus.BAD_REQUEST, "La seña inicial no puede ser inferior al 50% del total del pedido");
            }
        }

        BigDecimal nuevoSaldo = saldoActual.subtract(montoPago);
        pedido.setSaldoRestante(nuevoSaldo.doubleValue());

        if (nuevoSaldo.compareTo(BigDecimal.ZERO) == 0) {
            pedido.setEstadoFinanciero(Pedido.FINANCIERO_PAGADO);
            pedido.setPagado(true);
            actualizarDescargasDigitalesSiCorresponde(pedido, true);
        } else {
            pedido.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);
            pedido.setPagado(false);
            actualizarDescargasDigitalesSiCorresponde(pedido, false);
        }

        Cliente cliente = resolverCliente(request.obtenerClienteId(), pedido.getCliente());

        Pago pago = new Pago();
        pago.setPedido(pedido);
        pago.setCliente(cliente);
        pago.setMonto(montoPago.doubleValue());
        pago.setMetodo(metodoNormalizado);
        pago.setCanalRecepcion(request.obtenerCanal());
        pago.setReferenciaComprobante(request.obtenerReferencia());
        pago.setFecha(request.getFecha() != null ? request.getFecha() : LocalDate.now());
        pago.setComprobante(request.getComprobante());

        Pago guardado = pagoRepository.save(pago);
        pedidoRepository.save(pedido);

        return guardado;
    }

    @Transactional
    public void eliminarPago(Integer id) {
        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Pago no encontrado"));

        Pedido pedido = pago.getPedido();
        pagoRepository.delete(pago);

        if (pedido != null) {
            Pedido pedidoBloqueado = pedidoRepository.findByIdForUpdate(pedido.getId())
                    .orElse(null);

            if (pedidoBloqueado != null) {
                List<Pago> restantes = pagoRepository.findByPedidoId(pedidoBloqueado.getId());
                BigDecimal totalPagado = restantes.stream()
                        .map(p -> BigDecimal.valueOf(p.getMonto()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2, RoundingMode.HALF_UP);

                BigDecimal montoTotal = BigDecimal.valueOf(pedidoBloqueado.getMonto()).setScale(2, RoundingMode.HALF_UP);
                BigDecimal saldoRecalculado = montoTotal.subtract(totalPagado);
                if (saldoRecalculado.compareTo(BigDecimal.ZERO) < 0) {
                    saldoRecalculado = BigDecimal.ZERO;
                }

                pedidoBloqueado.setSaldoRestante(saldoRecalculado.doubleValue());

                if (totalPagado.compareTo(BigDecimal.ZERO) == 0) {
                    pedidoBloqueado.setEstadoFinanciero(Pedido.FINANCIERO_PENDIENTE);
                    pedidoBloqueado.setPagado(false);
                    actualizarDescargasDigitalesSiCorresponde(pedidoBloqueado, false);
                } else if (saldoRecalculado.compareTo(BigDecimal.ZERO) == 0) {
                    pedidoBloqueado.setEstadoFinanciero(Pedido.FINANCIERO_PAGADO);
                    pedidoBloqueado.setPagado(true);
                    actualizarDescargasDigitalesSiCorresponde(pedidoBloqueado, true);
                } else {
                    pedidoBloqueado.setEstadoFinanciero(Pedido.FINANCIERO_SENIADO);
                    pedidoBloqueado.setPagado(false);
                    actualizarDescargasDigitalesSiCorresponde(pedidoBloqueado, false);
                }

                pedidoRepository.save(pedidoBloqueado);
            }
        }
    }

    @Transactional
    public void vaciarPagos() {
        List<Pago> todos = pagoRepository.findAll();
        for (Pago pago : todos) {
            eliminarPago(pago.getId());
        }
    }

    private void actualizarDescargasDigitalesSiCorresponde(Pedido pedido, boolean saldado) {
        if (productoRepository == null || pedido == null || pedido.getItems() == null || pedido.getItems().isEmpty()) {
            return;
        }
        PedidoAcreditacionSupport.ClasificacionItems clasificacion =
                PedidoAcreditacionSupport.clasificarItems(pedido.getItems(), productoRepository);
        if (!clasificacion.tieneDigital()) {
            return;
        }
        PedidoAcreditacionSupport.habilitarDescargasDigitales(
                pedido.getItems(),
                clasificacion.productosPorId(),
                saldado
        );
        if (!clasificacion.tieneFisico()) {
            if (saldado) {
                pedido.setEstadoV3(EstadoPedidoV3.PAGADO_DISPONIBLE);
                pedido.setEstado("entregado");
            } else {
                pedido.setEstadoV3(EstadoPedidoV3.PENDIENTE_PAGO);
                if ("entregado".equalsIgnoreCase(pedido.getEstado())) {
                    pedido.setEstado("pendiente");
                }
            }
        }
    }

    private void validarCamposObligatorios(RegistrarPagoRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "La solicitud de pago es requerida");
        }

        if (request.obtenerPedidoId() == null || request.obtenerPedidoId() <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El pedido asociado es obligatorio");
        }

        if (request.getMonto() == null) {
            throw error(HttpStatus.BAD_REQUEST, "El monto abonado es obligatorio");
        }

        String metodo = request.obtenerMetodo();
        if (metodo == null || metodo.isBlank() || normalizarMetodo(metodo) == null) {
            throw error(HttpStatus.BAD_REQUEST, "Debe seleccionar un tipo de pago válido");
        }
    }

    private String normalizarMetodo(String metodo) {
        if (metodo == null || metodo.isBlank()) {
            return null;
        }
        String clean = metodo.trim().toLowerCase(Locale.ROOT);
        if (clean.equals("efectivo")) {
            return "Efectivo";
        }
        if (clean.equals("transferencia")) {
            return "Transferencia";
        }
        if (clean.contains("debito") || clean.contains("débito")) {
            return "Tarjeta débito";
        }
        if (clean.contains("credito") || clean.contains("crédito")) {
            return "Tarjeta crédito";
        }
        return null;
    }

    private Cliente resolverCliente(Integer clienteId, Cliente clientePedido) {
        if (clienteId != null && clienteId > 0) {
            return clienteRepository.findById(clienteId).orElse(clientePedido);
        }
        return clientePedido;
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
