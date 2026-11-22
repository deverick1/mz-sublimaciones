package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.Dto.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.Dto.CotizacionItemInterno;
import com.analista.mzsublimaciones.Dto.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.Dto.CotizacionItemRequest;
import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.InsumoBase;
import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;
import com.analista.mzsublimaciones.Model.TramoSublimacion;
import com.analista.mzsublimaciones.Repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Repository.TarifaEstampadoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Motor oficial de precios en {@link BigDecimal} (escala 2, {@link RoundingMode#HALF_UP}).
 * Acumula {@code Q_sub} únicamente sobre prendas TEXTIL con técnica SUBLIMACION y calcula
 * cotizaciones públicas (sin costos) e internas (con costos y ganancia estimada).
 */
@Service
public class PricingEngineService {

    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final int UMBRAL_SEMI_MAYORISTA = 5;
    private static final int UMBRAL_MAYORISTA = 10;

    private final ProductoRepository productoRepository;
    private final TarifaEstampadoRepository tarifaRepository;
    private final InsumoBaseRepository insumoBaseRepository;

    public PricingEngineService(
            ProductoRepository productoRepository,
            TarifaEstampadoRepository tarifaRepository,
            InsumoBaseRepository insumoBaseRepository
    ) {
        this.productoRepository = productoRepository;
        this.tarifaRepository = tarifaRepository;
        this.insumoBaseRepository = insumoBaseRepository;
    }

    @Transactional(readOnly = true)
    public CotizacionCarritoPublicaResponse cotizarPublico(CotizacionCarritoRequest request) {
        return cotizarInterno(request).resumenPublico();
    }

    @Transactional(readOnly = true)
    public CotizacionCarritoInterna cotizarInterno(CotizacionCarritoRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El carrito debe contener al menos un ítem para cotizar");
        }

        // Pasada 1: validar entidades y acumular Q_sub exclusivo de TEXTIL_SUBLIMACION
        List<ItemPreparado> preparados = new ArrayList<>(request.items().size());
        int cantidadTotalUnidades = 0;
        int cantidadSublimacionTotal = 0;

        for (CotizacionItemRequest itemReq : request.items()) {
            ItemPreparado preparado = prepararItem(itemReq);
            preparados.add(preparado);
            cantidadTotalUnidades += preparado.cantidad();
            if (preparado.acumulaSublimacion()) {
                cantidadSublimacionTotal += preparado.cantidad();
            }
        }

        TramoSublimacion tramo = resolverTramoSublimacion(cantidadSublimacionTotal);
        TramoSublimacion siguienteTramo = resolverSiguienteTramo(tramo);
        int faltan = calcularFaltanParaSiguienteTramo(cantidadSublimacionTotal, tramo);
        String mensajeProgreso = construirMensajeProgreso(cantidadSublimacionTotal, tramo, faltan);

        // Pasada 2: calcular precios, costos, ahorros y señas en BigDecimal HALF_UP
        List<CotizacionItemPublicoDto> itemsPublicos = new ArrayList<>(preparados.size());
        List<CotizacionItemInterno> itemsInternos = new ArrayList<>(preparados.size());
        BigDecimal total = ZERO;
        BigDecimal costoTotal = ZERO;
        BigDecimal ahorroTotalSublimacion = ZERO;

        for (ItemPreparado item : preparados) {
            LineaCalculada linea = calcularLinea(item, tramo);
            itemsPublicos.add(linea.publico());
            itemsInternos.add(linea.interno());
            total = scale(total.add(linea.publico().subtotal()));
            costoTotal = scale(costoTotal.add(linea.interno().costoSubtotal()));
            if (item.acumulaSublimacion()) {
                ahorroTotalSublimacion = scale(ahorroTotalSublimacion.add(linea.publico().ahorroLinea()));
            }
        }

        BigDecimal gananciaEstimada = scale(total.subtract(costoTotal));
        BigDecimal montoSena50 = scale(total.multiply(HALF));
        BigDecimal saldoRestanteConSena50 = scale(total.subtract(montoSena50));

        CotizacionCarritoPublicaResponse resumenPublico = new CotizacionCarritoPublicaResponse(
                itemsPublicos,
                cantidadTotalUnidades,
                cantidadSublimacionTotal,
                tramo,
                faltan,
                siguienteTramo,
                mensajeProgreso,
                ahorroTotalSublimacion,
                total,
                montoSena50,
                saldoRestanteConSena50
        );

        return new CotizacionCarritoInterna(
                itemsInternos,
                resumenPublico,
                total,
                costoTotal,
                gananciaEstimada,
                montoSena50,
                saldoRestanteConSena50
        );
    }

    private ItemPreparado prepararItem(CotizacionItemRequest req) {
        if (req == null || req.productoId() == null) {
            throw error(HttpStatus.BAD_REQUEST, "El identificador de producto es obligatorio");
        }
        if (req.cantidad() == null || req.cantidad() < 1) {
            throw error(HttpStatus.BAD_REQUEST, "La cantidad de cada ítem debe ser mayor o igual a 1");
        }

        Producto producto = productoRepository.findById(req.productoId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Producto no encontrado"));
        if (!producto.isActivo()) {
            throw error(HttpStatus.CONFLICT, "El producto seleccionado no se encuentra disponible");
        }

        InsumoBase insumo = resolverInsumoBase(req, producto);
        boolean esVentaLisaDeBasico = req.tecnica() == TecnicaEstampado.NONE
                && req.tarifaEstampadoId() == null
                && producto.isBasico();
        boolean esTextilPersonalizado = producto.getTipo() == TipoProducto.FISICO_PERSONALIZADO
                && producto.getCategoriaComercial() == CategoriaProducto.TEXTIL
                && !esVentaLisaDeBasico;

        if (esTextilPersonalizado) {
            if (req.tarifaEstampadoId() == null) {
                throw error(HttpStatus.BAD_REQUEST, "Los productos textiles personalizados requieren seleccionar una tarifa válida");
            }
            TarifaEstampado tarifa = tarifaRepository.findById(req.tarifaEstampadoId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tarifa de estampado no encontrada"));
            if (!tarifa.isActivo()) {
                throw error(HttpStatus.CONFLICT, "La tarifa de estampado seleccionada no está activa");
            }
            if (req.tecnica() != null && (req.tecnica() == TecnicaEstampado.NONE || req.tecnica() != tarifa.getTecnica())) {
                throw error(HttpStatus.BAD_REQUEST, "La técnica seleccionada no coincide con la tarifa de estampado elegida");
            }

            boolean acumula = tarifa.getTecnica() == TecnicaEstampado.SUBLIMACION;
            return new ItemPreparado(
                    req,
                    producto,
                    tarifa,
                    insumo,
                    tarifa.getTecnica(),
                    acumula,
                    null
            );
        }

        if (req.tarifaEstampadoId() != null) {
            throw error(HttpStatus.BAD_REQUEST, "Este tipo de producto no admite tarifas de estampado");
        }

        BigDecimal precioFijo = resolverPrecioFijoProducto(producto);
        if (precioFijo == null || precioFijo.compareTo(BigDecimal.ZERO) <= 0) {
            throw error(HttpStatus.CONFLICT, "El producto no tiene un precio válido configurado");
        }

        return new ItemPreparado(
                req,
                producto,
                null,
                insumo,
                TecnicaEstampado.NONE,
                false,
                precioFijo
        );
    }

    private InsumoBase resolverInsumoBase(CotizacionItemRequest req, Producto producto) {
        if (req.insumoBaseId() != null) {
            InsumoBase insumo = insumoBaseRepository.findById(req.insumoBaseId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base seleccionado no encontrado"));
            if (!insumo.isActivo() || insumo.isEsConsumible()) {
                throw error(HttpStatus.CONFLICT, "El insumo base seleccionado no es una variante válida para venta");
            }
            return insumo;
        }
        return producto.getInsumoBase();
    }

    private LineaCalculada calcularLinea(ItemPreparado item, TramoSublimacion tramo) {
        BigDecimal precioLista;
        BigDecimal precioAplicado;
        BigDecimal costoUnitario;
        boolean requiereDosCaras = false;

        if (item.tarifa() != null) {
            TarifaEstampado tarifa = item.tarifa();
            precioLista = scale(tarifa.getPrecioTramo1());
            costoUnitario = scale(tarifa.getCostoInsumoTotal());
            if (item.acumulaSublimacion()) {
                precioAplicado = resolverPrecioSublimacionPorTramo(tarifa, tramo);
                requiereDosCaras = esEstampaDobleCara(tarifa.getNombreEstampa());
            } else {
                precioAplicado = precioLista;
            }
        } else {
            precioLista = item.precioFijo();
            precioAplicado = precioLista;
            costoUnitario = resolverCostoFijoProducto(item.producto(), item.insumo());
        }

        int cantidad = item.cantidad();
        BigDecimal qty = BigDecimal.valueOf(cantidad);
        BigDecimal subtotal = scale(precioAplicado.multiply(qty));
        BigDecimal costoSubtotal = scale(costoUnitario.multiply(qty));
        BigDecimal ahorroLinea = item.acumulaSublimacion()
                ? scale(precioLista.subtract(precioAplicado).multiply(qty))
                : ZERO;

        boolean disponibleBajoProduccion = item.producto().getTipo() != TipoProducto.DIGITAL_PACK
                && obtenerStockDisponible(item.producto(), item.insumo()) < cantidad;

        String talle = firstNonBlank(item.req().talle(), item.insumo() != null ? item.insumo().getTalle() : null);
        String color = firstNonBlank(item.req().color(), item.insumo() != null ? item.insumo().getColor() : null);

        CotizacionItemPublicoDto publico = new CotizacionItemPublicoDto(
                item.producto().getId(),
                item.producto().getNombre(),
                item.producto().getTipo(),
                item.producto().getCategoriaComercial(),
                item.tecnicaAplicada(),
                item.tarifa() != null ? item.tarifa().getId() : null,
                item.tarifa() != null ? item.tarifa().getNombreEstampa() : null,
                item.tarifa() != null ? item.tarifa().getMedidaCm() : null,
                item.insumo() != null ? item.insumo().getId() : null,
                talle,
                color,
                cantidad,
                item.acumulaSublimacion(),
                requiereDosCaras,
                precioLista,
                precioAplicado,
                ahorroLinea,
                subtotal,
                disponibleBajoProduccion
        );

        CotizacionItemInterno interno = new CotizacionItemInterno(publico, costoUnitario, costoSubtotal);
        return new LineaCalculada(publico, interno);
    }

    private BigDecimal resolverPrecioSublimacionPorTramo(TarifaEstampado tarifa, TramoSublimacion tramo) {
        return switch (tramo) {
            case TRAMO_2_SEMI_MAYORISTA -> scale(tarifa.getPrecioTramo2() != null ? tarifa.getPrecioTramo2() : tarifa.getPrecioTramo1());
            case TRAMO_3_MAYORISTA -> scale(tarifa.getPrecioTramo3() != null
                    ? tarifa.getPrecioTramo3()
                    : (tarifa.getPrecioTramo2() != null ? tarifa.getPrecioTramo2() : tarifa.getPrecioTramo1()));
            case TRAMO_1_MINORISTA, NINGUNO -> scale(tarifa.getPrecioTramo1());
        };
    }

    private TramoSublimacion resolverTramoSublimacion(int qSub) {
        if (qSub <= 0) {
            return TramoSublimacion.NINGUNO;
        }
        if (qSub < UMBRAL_SEMI_MAYORISTA) {
            return TramoSublimacion.TRAMO_1_MINORISTA;
        }
        if (qSub < UMBRAL_MAYORISTA) {
            return TramoSublimacion.TRAMO_2_SEMI_MAYORISTA;
        }
        return TramoSublimacion.TRAMO_3_MAYORISTA;
    }

    private TramoSublimacion resolverSiguienteTramo(TramoSublimacion actual) {
        return switch (actual) {
            case TRAMO_1_MINORISTA -> TramoSublimacion.TRAMO_2_SEMI_MAYORISTA;
            case TRAMO_2_SEMI_MAYORISTA -> TramoSublimacion.TRAMO_3_MAYORISTA;
            case TRAMO_3_MAYORISTA, NINGUNO -> null;
        };
    }

    private int calcularFaltanParaSiguienteTramo(int qSub, TramoSublimacion tramo) {
        return switch (tramo) {
            case TRAMO_1_MINORISTA -> UMBRAL_SEMI_MAYORISTA - qSub;
            case TRAMO_2_SEMI_MAYORISTA -> UMBRAL_MAYORISTA - qSub;
            case TRAMO_3_MAYORISTA, NINGUNO -> 0;
        };
    }

    private String construirMensajeProgreso(int qSub, TramoSublimacion tramo, int faltan) {
        return switch (tramo) {
            case NINGUNO -> "Agregá prendas de Sublimación para sumar descuentos por cantidad (5+ y 10+ u.).";
            case TRAMO_1_MINORISTA -> "Tenés " + qSub + " prenda(s) de Sublimación. Agregá "
                    + faltan + " más para bajar al Precio Semi-mayorista (5-9 u.).";
            case TRAMO_2_SEMI_MAYORISTA -> "¡Tramo Semi-mayorista activado! Agregá "
                    + faltan + " prenda(s) de Sublimación más para acceder al Precio Mayorista (10+ u.).";
            case TRAMO_3_MAYORISTA -> "¡Tramo Mayorista máximo activado (" + qSub + " prendas de Sublimación)!";
        };
    }

    private BigDecimal resolverPrecioFijoProducto(Producto producto) {
        if (producto.getPrecioFijo() != null) {
            return scale(producto.getPrecioFijo());
        }
        if (producto.getPrecio() > 0) {
            return scale(BigDecimal.valueOf(producto.getPrecio()));
        }
        return null;
    }

    private BigDecimal resolverCostoFijoProducto(Producto producto, InsumoBase insumo) {
        if (producto.getCostoFijo() != null) {
            return scale(producto.getCostoFijo());
        }
        if (producto.getTipo() != TipoProducto.DIGITAL_PACK && insumo != null && insumo.getCostoUnitario() != null) {
            return scale(insumo.getCostoUnitario());
        }
        return ZERO;
    }

    private int obtenerStockDisponible(Producto producto, InsumoBase insumo) {
        return insumo != null ? insumo.getStockActual() : producto.getStock();
    }

    private boolean esEstampaDobleCara(String nombreEstampa) {
        if (nombreEstampa == null) {
            return false;
        }
        String norm = nombreEstampa.toLowerCase(Locale.ROOT);
        return norm.contains("frente") && norm.contains("espalda");
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.trim().isEmpty()) {
            return primary.trim();
        }
        if (fallback != null && !fallback.trim().isEmpty()) {
            return fallback.trim();
        }
        return null;
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    private record ItemPreparado(
            CotizacionItemRequest req,
            Producto producto,
            TarifaEstampado tarifa,
            InsumoBase insumo,
            TecnicaEstampado tecnicaAplicada,
            boolean acumulaSublimacion,
            BigDecimal precioFijo
    ) {
        int cantidad() {
            return req.cantidad();
        }
    }

    private record LineaCalculada(
            CotizacionItemPublicoDto publico,
            CotizacionItemInterno interno
    ) {
    }
}
