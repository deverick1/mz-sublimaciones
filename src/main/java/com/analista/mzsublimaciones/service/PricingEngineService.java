package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.CotizacionCarritoInterna;
import com.analista.mzsublimaciones.dto.response.CotizacionCarritoPublicaResponse;
import com.analista.mzsublimaciones.dto.request.CotizacionCarritoRequest;
import com.analista.mzsublimaciones.dto.response.CotizacionItemInterno;
import com.analista.mzsublimaciones.dto.response.CotizacionItemPublicoDto;
import com.analista.mzsublimaciones.dto.request.CotizacionItemRequest;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.model.TramoSublimacion;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.repository.TarifaEstampadoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Motor oficial de precios en {@link BigDecimal} (escala 2, {@link RoundingMode#HALF_UP}).
 * Modelo componible: Precio Base del Producto (minorista o mayorista individual cuando las unidades
 * acumuladas de ese producto en el carrito alcanzan su {@link Producto#getCantidadMinimaMayorista()})
 * + Adicional fijo de estampa ({@link TarifaEstampado#getPrecioTramo1()})
 * + Bajada de plancha global para textiles personalizados (1× en 1 cara, 1,5× en Frente + espalda).
 * Productos distintos no acumulan entre sí y los {@link TipoProducto#DIGITAL_PACK} nunca suman
 * al conteo físico ni reciben descuento mayorista.
 */
@Service
public class PricingEngineService {

    public static final int DEFAULT_MINIMO_MAYORISTA = 10;
    public static final BigDecimal FACTOR_BAJADA_DOBLE_CARA = new BigDecimal("1.50");

    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final ProductoRepository productoRepository;
    private final TarifaEstampadoRepository tarifaRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final TarifaEstampadoService tarifaEstampadoService;

    public PricingEngineService(
            ProductoRepository productoRepository,
            TarifaEstampadoRepository tarifaRepository,
            InsumoBaseRepository insumoBaseRepository
    ) {
        this(productoRepository, tarifaRepository, insumoBaseRepository, null);
    }

    @Autowired
    public PricingEngineService(
            ProductoRepository productoRepository,
            TarifaEstampadoRepository tarifaRepository,
            InsumoBaseRepository insumoBaseRepository,
            TarifaEstampadoService tarifaEstampadoService
    ) {
        this.productoRepository = productoRepository;
        this.tarifaRepository = tarifaRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.tarifaEstampadoService = tarifaEstampadoService;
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

        // Pasada 1: validar entidades y acumular unidades por producto (sin mezclar productos distintos)
        List<ItemPreparado> preparados = new ArrayList<>(request.items().size());
        Map<Integer, Integer> cantidadPorProducto = new HashMap<>();
        int cantidadTotalUnidades = 0;
        int cantidadFisicosTotal = 0;

        for (CotizacionItemRequest itemReq : request.items()) {
            ItemPreparado preparado = prepararItem(itemReq);
            preparados.add(preparado);
            cantidadTotalUnidades += preparado.cantidad();
            if (preparado.esFisico()) {
                cantidadFisicosTotal += preparado.cantidad();
            }
            cantidadPorProducto.merge(preparado.producto().getId(), preparado.cantidad(), Integer::sum);
        }

        // Pasada 2: calcular precios (prenda base minorista/mayorista individual + adicional fijo de estampa)
        List<CotizacionItemPublicoDto> itemsPublicos = new ArrayList<>(preparados.size());
        List<CotizacionItemInterno> itemsInternos = new ArrayList<>(preparados.size());
        BigDecimal total = ZERO;
        BigDecimal costoTotal = ZERO;
        BigDecimal ahorroTotal = ZERO;
        boolean algunoMayoristaAplicado = false;
        int minFaltan = Integer.MAX_VALUE;

        for (ItemPreparado item : preparados) {
            int cantidadProducto = cantidadPorProducto.getOrDefault(item.producto().getId(), item.cantidad());
            LineaCalculada linea = calcularLinea(item, cantidadProducto);
            itemsPublicos.add(linea.publico());
            itemsInternos.add(linea.interno());
            total = scale(total.add(linea.publico().subtotal()));
            costoTotal = scale(costoTotal.add(linea.interno().costoSubtotal()));
            ahorroTotal = scale(ahorroTotal.add(linea.publico().ahorroLinea()));
            if (linea.publico().mayoristaAplicado()) {
                algunoMayoristaAplicado = true;
            } else if (linea.publico().faltanParaMayorista() > 0) {
                minFaltan = Math.min(minFaltan, linea.publico().faltanParaMayorista());
            }
        }

        int faltan = minFaltan == Integer.MAX_VALUE ? 0 : minFaltan;
        TramoSublimacion tramo = resolverTramoFisico(cantidadFisicosTotal, algunoMayoristaAplicado);
        TramoSublimacion siguienteTramo = faltan > 0
                ? TramoSublimacion.TRAMO_3_MAYORISTA
                : null;
        String mensajeProgreso = construirMensajeEstado(cantidadFisicosTotal, algunoMayoristaAplicado);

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

        boolean esVentaLisaDeBasico = req.tecnica() == TecnicaEstampado.NONE
                && req.tarifaEstampadoId() == null
                && producto.isBasico();
        boolean esFisico = producto.getTipo() != TipoProducto.DIGITAL_PACK;
        boolean esProductoPersonalizado = producto.getTipo() == TipoProducto.FISICO_PERSONALIZADO
                && (producto.getCategoriaComercial() == CategoriaProducto.TEXTIL
                    || producto.getCategoriaComercial() == CategoriaProducto.TAZA)
                && !esVentaLisaDeBasico;
        boolean esTaza = producto.isTaza() || producto.getCategoriaComercial() == CategoriaProducto.TAZA;
        if (esTaza && (req.tecnica() == TecnicaEstampado.DTF
                || (esProductoPersonalizado && !esVentaLisaDeBasico
                    && req.tecnica() != TecnicaEstampado.SUBLIMACION))) {
            throw error(HttpStatus.BAD_REQUEST, "Las tazas solo admiten la técnica Sublimación");
        }

        InsumoBase insumo = resolverInsumoBase(req, producto);

        if (esProductoPersonalizado) {
            if (req.tarifaEstampadoId() == null) {
                throw error(HttpStatus.BAD_REQUEST, "Los productos personalizados requieren seleccionar una tarifa válida");
            }
            TarifaEstampado tarifa = tarifaRepository.findById(req.tarifaEstampadoId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tarifa de estampado no encontrada"));
            if (!tarifa.isActivo()) {
                throw error(HttpStatus.CONFLICT, "La tarifa de estampado seleccionada no está activa");
            }
            if (tarifa.getCategoriaProducto() != producto.getCategoriaComercial()) {
                throw error(HttpStatus.BAD_REQUEST, "La categoría de la tarifa no coincide con la del producto seleccionado");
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

    private LineaCalculada calcularLinea(ItemPreparado item, int cantidadAcumuladaProducto) {
        BigDecimal precioBaseLista = scale(item.precioBase());
        BigDecimal precioBaseMayorista = resolverPrecioMayoristaProducto(item.producto());

        boolean tieneMayoristaConfigurado = item.esFisico()
                && precioBaseMayorista != null
                && precioBaseMayorista.compareTo(precioBaseLista) < 0;
        Integer minimoMayorista = tieneMayoristaConfigurado
                ? resolverMinimoMayoristaProducto(item.producto())
                : null;
        boolean mayoristaAplicado = tieneMayoristaConfigurado
                && minimoMayorista != null
                && cantidadAcumuladaProducto >= minimoMayorista;
        int faltanParaMayorista = (tieneMayoristaConfigurado && !mayoristaAplicado)
                ? Math.max(0, minimoMayorista - cantidadAcumuladaProducto)
                : 0;
        BigDecimal precioBaseAplicado = mayoristaAplicado ? precioBaseMayorista : precioBaseLista;
        BigDecimal precioMayoristaBase = tieneMayoristaConfigurado ? precioBaseMayorista : null;

        BigDecimal adicionalEstampa = ZERO;
        BigDecimal costoEstampa = ZERO;
        boolean requiereDosCaras = false;

        if (item.tarifa() != null) {
            TarifaEstampado tarifa = item.tarifa();
            adicionalEstampa = scale(tarifa.getPrecioTramo1());
            costoEstampa = scale(tarifa.getCostoInsumoTotal());
            requiereDosCaras = esEstampaDobleCara(tarifa.getNombreEstampa());
        }

        BigDecimal bajadaPlancha = calcularBajadaPlancha(item, requiereDosCaras);
        BigDecimal precioLista = scale(precioBaseLista.add(adicionalEstampa).add(bajadaPlancha));
        BigDecimal precioAplicado = scale(precioBaseAplicado.add(adicionalEstampa).add(bajadaPlancha));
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
                disponibleBajoProduccion,
                mayoristaAplicado,
                minimoMayorista,
                cantidadAcumuladaProducto,
                faltanParaMayorista,
                precioMayoristaBase,
                bajadaPlancha
        );

        CotizacionItemInterno interno = new CotizacionItemInterno(publico, costoUnitario, costoSubtotal);
        return new LineaCalculada(publico, interno);
    }

    private TramoSublimacion resolverTramoFisico(int cantidadFisicos, boolean algunoMayoristaAplicado) {
        if (cantidadFisicos <= 0) {
            return TramoSublimacion.NINGUNO;
        }
        return algunoMayoristaAplicado
                ? TramoSublimacion.TRAMO_3_MAYORISTA
                : TramoSublimacion.TRAMO_1_MINORISTA;
    }

    private String construirMensajeEstado(int cantidadFisicos, boolean algunoMayoristaAplicado) {
        if (cantidadFisicos <= 0) {
            return "";
        }
        return algunoMayoristaAplicado
                ? "Precio mayorista aplicado en productos que alcanzaron su mínimo."
                : "";
    }

    private Integer resolverMinimoMayoristaProducto(Producto producto) {
        Integer configurado = producto.getCantidadMinimaMayorista();
        return (configurado != null && configurado >= 1) ? configurado : DEFAULT_MINIMO_MAYORISTA;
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

    private BigDecimal calcularBajadaPlancha(ItemPreparado item, boolean requiereDosCaras) {
        if (!aplicaBajadaPlancha(item) || tarifaEstampadoService == null) {
            return ZERO;
        }
        BigDecimal valorGlobal = scale(tarifaEstampadoService.obtenerValorPrecioBajadaPlancha());
        if (valorGlobal.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }
        return requiereDosCaras ? scale(valorGlobal.multiply(FACTOR_BAJADA_DOBLE_CARA)) : valorGlobal;
    }

    private boolean aplicaBajadaPlancha(ItemPreparado item) {
        return item.tarifa() != null
                && item.producto().getCategoriaComercial() == CategoriaProducto.TEXTIL
                && (item.tecnicaAplicada() == TecnicaEstampado.SUBLIMACION
                    || item.tecnicaAplicada() == TecnicaEstampado.DTF);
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
