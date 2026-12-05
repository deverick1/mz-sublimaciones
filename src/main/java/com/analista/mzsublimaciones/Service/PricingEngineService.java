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
 * Modelo componible: Precio Base del Producto (minorista o mayorista si el total de unidades
 * físicas en carrito alcanza {@value #UMBRAL_MAYORISTA_FISICO}) + Adicional fijo de estampa
 * ({@link TarifaEstampado#getPrecioTramo1()}). Los {@link TipoProducto#DIGITAL_PACK} nunca suman
 * al conteo físico ni reciben descuento mayorista.
 */
@Service
public class PricingEngineService {

    public static final int UMBRAL_MAYORISTA_FISICO = 10;

    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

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

        // Pasada 1: validar entidades y sumar únicamente unidades físicas (excluye DIGITAL_PACK)
        List<ItemPreparado> preparados = new ArrayList<>(request.items().size());
        int cantidadTotalUnidades = 0;
        int cantidadFisicosTotal = 0;

        for (CotizacionItemRequest itemReq : request.items()) {
            ItemPreparado preparado = prepararItem(itemReq);
            preparados.add(preparado);
            cantidadTotalUnidades += preparado.cantidad();
            if (preparado.esFisico()) {
                cantidadFisicosTotal += preparado.cantidad();
            }
        }

        boolean aplicaMayoristaFisico = cantidadFisicosTotal >= UMBRAL_MAYORISTA_FISICO;
        TramoSublimacion tramo = resolverTramoFisico(cantidadFisicosTotal);
        TramoSublimacion siguienteTramo = tramo == TramoSublimacion.TRAMO_1_MINORISTA
                ? TramoSublimacion.TRAMO_3_MAYORISTA
                : null;
        int faltan = tramo == TramoSublimacion.TRAMO_1_MINORISTA
                ? UMBRAL_MAYORISTA_FISICO - cantidadFisicosTotal
                : 0;
        String mensajeProgreso = construirMensajeEstado(cantidadFisicosTotal, aplicaMayoristaFisico);

        // Pasada 2: calcular precios (prenda base minorista/mayorista + adicional fijo de estampa)
        List<CotizacionItemPublicoDto> itemsPublicos = new ArrayList<>(preparados.size());
        List<CotizacionItemInterno> itemsInternos = new ArrayList<>(preparados.size());
        BigDecimal total = ZERO;
        BigDecimal costoTotal = ZERO;
        BigDecimal ahorroTotal = ZERO;

        for (ItemPreparado item : preparados) {
            LineaCalculada linea = calcularLinea(item, aplicaMayoristaFisico);
            itemsPublicos.add(linea.publico());
            itemsInternos.add(linea.interno());
            total = scale(total.add(linea.publico().subtotal()));
            costoTotal = scale(costoTotal.add(linea.interno().costoSubtotal()));
            ahorroTotal = scale(ahorroTotal.add(linea.publico().ahorroLinea()));
        }

        BigDecimal gananciaEstimada = scale(total.subtract(costoTotal));
        BigDecimal montoSena50 = scale(total.multiply(HALF));
        BigDecimal saldoRestanteConSena50 = scale(total.subtract(montoSena50));

        CotizacionCarritoPublicaResponse resumenPublico = new CotizacionCarritoPublicaResponse(
                itemsPublicos,
                cantidadTotalUnidades,
                cantidadFisicosTotal,
                tramo,
                faltan,
                siguienteTramo,
                mensajeProgreso,
                ahorroTotal,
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
        boolean esFisico = producto.getTipo() != TipoProducto.DIGITAL_PACK;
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

            BigDecimal precioBase = resolverPrecioBaseProducto(producto);
            return new ItemPreparado(
                    req,
                    producto,
                    tarifa,
                    insumo,
                    tarifa.getTecnica(),
                    esFisico,
                    precioBase != null ? precioBase : ZERO
            );
        }

        if (req.tarifaEstampadoId() != null) {
            throw error(HttpStatus.BAD_REQUEST, "Este tipo de producto no admite tarifas de estampado");
        }

        BigDecimal precioFijo = resolverPrecioBaseProducto(producto);
        if (precioFijo == null || precioFijo.compareTo(BigDecimal.ZERO) <= 0) {
            throw error(HttpStatus.CONFLICT, "El producto no tiene un precio válido configurado");
        }

        return new ItemPreparado(
                req,
                producto,
                null,
                insumo,
                TecnicaEstampado.NONE,
                esFisico,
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

    private LineaCalculada calcularLinea(ItemPreparado item, boolean aplicaMayoristaFisico) {
        BigDecimal precioBaseLista = scale(item.precioBase());
        BigDecimal precioBaseMayorista = resolverPrecioMayoristaProducto(item.producto());

        BigDecimal precioBaseAplicado = (item.esFisico()
                && aplicaMayoristaFisico
                && precioBaseMayorista != null
                && precioBaseMayorista.compareTo(precioBaseLista) < 0)
                ? precioBaseMayorista
                : precioBaseLista;

        BigDecimal adicionalEstampa = ZERO;
        BigDecimal costoEstampa = ZERO;
        boolean requiereDosCaras = false;

        if (item.tarifa() != null) {
            TarifaEstampado tarifa = item.tarifa();
            adicionalEstampa = scale(tarifa.getPrecioTramo1());
            costoEstampa = scale(tarifa.getCostoInsumoTotal());
            requiereDosCaras = esEstampaDobleCara(tarifa.getNombreEstampa());
        }

        BigDecimal precioLista = scale(precioBaseLista.add(adicionalEstampa));
        BigDecimal precioAplicado = scale(precioBaseAplicado.add(adicionalEstampa));
        BigDecimal costoBase = resolverCostoFijoProducto(item.producto(), item.insumo());
        BigDecimal costoUnitario = scale(costoBase.add(costoEstampa));

        int cantidad = item.cantidad();
        BigDecimal qty = BigDecimal.valueOf(cantidad);
        BigDecimal subtotal = scale(precioAplicado.multiply(qty));
        BigDecimal costoSubtotal = scale(costoUnitario.multiply(qty));
        BigDecimal ahorroLinea = scale(precioLista.subtract(precioAplicado).max(ZERO).multiply(qty));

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
                item.esFisico(),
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

    private TramoSublimacion resolverTramoFisico(int cantidadFisicos) {
        if (cantidadFisicos <= 0) {
            return TramoSublimacion.NINGUNO;
        }
        return cantidadFisicos >= UMBRAL_MAYORISTA_FISICO
                ? TramoSublimacion.TRAMO_3_MAYORISTA
                : TramoSublimacion.TRAMO_1_MINORISTA;
    }

    private String construirMensajeEstado(int cantidadFisicos, boolean aplicaMayoristaFisico) {
        if (cantidadFisicos <= 0) {
            return "";
        }
        return aplicaMayoristaFisico
                ? "Precio mayorista aplicado en prendas y productos físicos."
                : "";
    }

    private BigDecimal resolverPrecioBaseProducto(Producto producto) {
        if (producto.getPrecioFijo() != null && producto.getPrecioFijo().compareTo(BigDecimal.ZERO) > 0) {
            return scale(producto.getPrecioFijo());
        }
        if (producto.getPrecio() > 0) {
            return scale(BigDecimal.valueOf(producto.getPrecio()));
        }
        return null;
    }

    private BigDecimal resolverPrecioMayoristaProducto(Producto producto) {
        if (producto.getPrecioMayorista() != null && producto.getPrecioMayorista() > 0) {
            return scale(BigDecimal.valueOf(producto.getPrecioMayorista()));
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
            boolean esFisico,
            BigDecimal precioBase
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
