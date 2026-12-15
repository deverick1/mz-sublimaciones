package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.CalculadoraConfigDto;
import com.analista.mzsublimaciones.dto.request.CalculadoraConfigRequest;
import com.analista.mzsublimaciones.dto.response.CalculadoraDimensionDto;
import com.analista.mzsublimaciones.dto.response.CalculadoraDtfEstampaLineaDto;
import com.analista.mzsublimaciones.dto.request.CalculadoraDtfPresupuestoRequest;
import com.analista.mzsublimaciones.dto.response.CalculadoraDtfPresupuestoResponse;
import com.analista.mzsublimaciones.dto.response.CalculadoraEstadoResponse;
import com.analista.mzsublimaciones.dto.response.CalculadoraPresupuestoLineaDto;
import com.analista.mzsublimaciones.dto.request.CalculadoraPresupuestoRequest;
import com.analista.mzsublimaciones.dto.response.CalculadoraPresupuestoResponse;
import com.analista.mzsublimaciones.dto.response.CalculadoraSimulacionItemDto;
import com.analista.mzsublimaciones.dto.response.CalculadoraSimulacionResponse;
import com.analista.mzsublimaciones.dto.response.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.model.CalculadoraCostosConfig;
import com.analista.mzsublimaciones.model.CalculadoraDimensionPrecio;
import com.analista.mzsublimaciones.model.ConfiguracionTarifaEstampado;
import com.analista.mzsublimaciones.model.TarifaEstampado;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TramoSublimacion;
import com.analista.mzsublimaciones.repository.CalculadoraCostosConfigRepository;
import com.analista.mzsublimaciones.repository.CalculadoraDimensionPrecioRepository;
import com.analista.mzsublimaciones.repository.ConfiguracionTarifaEstampadoRepository;
import com.analista.mzsublimaciones.repository.TarifaEstampadoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Servicio interno exclusivo ADMIN para costos y presupuestos solo-diseño (DTF y Sublimación).
 * Opera íntegramente en {@link BigDecimal} y no modifica precios ni tarifas de prendas con remera.
 */
@Service
public class CalculadoraCostosAdminService {

    public static final long CONFIG_ID = 1L;
    public static final BigDecimal COSTO_BAJADA_DTF = new BigDecimal("2500.00");
    private static final BigDecimal MAX_COSTO_METRO_DTF = new BigDecimal("10000000.00");
    private static final Pattern MEDIDA_XY_PATTERN = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*[x×X]\\s*(\\d+(?:[.,]\\d+)?)");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal MAX_MERMA = new BigDecimal("90.00");

    private final CalculadoraCostosConfigRepository configRepository;
    private final CalculadoraDimensionPrecioRepository dimensionRepository;
    private final TarifaEstampadoRepository tarifaEstampadoRepository;
    private final ConfiguracionTarifaEstampadoRepository configTarifaRepository;

    public CalculadoraCostosAdminService(
            CalculadoraCostosConfigRepository configRepository,
            CalculadoraDimensionPrecioRepository dimensionRepository,
            TarifaEstampadoRepository tarifaEstampadoRepository
    ) {
        this(configRepository, dimensionRepository, tarifaEstampadoRepository, null);
    }

    @Autowired
    public CalculadoraCostosAdminService(
            CalculadoraCostosConfigRepository configRepository,
            CalculadoraDimensionPrecioRepository dimensionRepository,
            TarifaEstampadoRepository tarifaEstampadoRepository,
            ConfiguracionTarifaEstampadoRepository configTarifaRepository
    ) {
        this.configRepository = configRepository;
        this.dimensionRepository = dimensionRepository;
        this.tarifaEstampadoRepository = tarifaEstampadoRepository;
        this.configTarifaRepository = configTarifaRepository;
    }

    private BigDecimal obtenerPrecioBajadaPlanchaGlobal() {
        if (configTarifaRepository == null) {
            return COSTO_BAJADA_DTF;
        }
        return configTarifaRepository.findById(ConfiguracionTarifaEstampado.CONFIG_ID)
                .map(ConfiguracionTarifaEstampado::getPrecioBajadaPlancha)
                .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) >= 0)
                .map(this::scale)
                .orElse(COSTO_BAJADA_DTF);
    }

    @Transactional(readOnly = true)
    public CalculadoraEstadoResponse obtenerEstado() {
        CalculadoraConfigDto cfg = toConfigDto(obtenerConfigEntidad());
        List<CalculadoraDimensionDto> dims = dimensionRepository.findByActivoTrueOrderByTecnicaAscIdAsc()
                .stream()
                .map(this::toDimensionDto)
                .toList();
        List<TarifaEstampadoAdminDto> tarifasDtf = tarifaEstampadoRepository
                .findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado.DTF)
                .stream()
                .map(this::toTarifaAdminDto)
                .toList();
        return new CalculadoraEstadoResponse(cfg, dims, tarifasDtf);
    }

    @Transactional(readOnly = true)
    public CalculadoraSimulacionResponse simular(CalculadoraConfigRequest request) {
        CalculadoraConfigDto cfgSimulada = validarYNormalizarConfig(request);
        List<CalculadoraDimensionPrecio> dims = dimensionRepository.findByActivoTrueOrderByTecnicaAscIdAsc();
        List<CalculadoraSimulacionItemDto> items = dims.stream()
                .map(dim -> calcularSimulacionItem(dim, cfgSimulada))
                .toList();
        return new CalculadoraSimulacionResponse(cfgSimulada, items);
    }

    @Transactional
    public CalculadoraEstadoResponse aplicar(CalculadoraConfigRequest request) {
        CalculadoraConfigDto cfgNueva = validarYNormalizarConfig(request);
        CalculadoraCostosConfig entidadCfg = configRepository.findById(CONFIG_ID).orElseGet(() -> {
            CalculadoraCostosConfig nueva = new CalculadoraCostosConfig();
            nueva.setId(CONFIG_ID);
            return nueva;
        });

        entidadCfg.setCostoMetroDtf(cfgNueva.costoMetroDtf());
        entidadCfg.setMargenDtfPct(cfgNueva.margenDtfPct());
        entidadCfg.setMermaDtfPct(cfgNueva.mermaDtfPct());
        entidadCfg.setRedondeoDtf(cfgNueva.redondeoDtf());
        entidadCfg.setCostoHojaA4Sublimacion(cfgNueva.costoHojaA4Sublimacion());
        entidadCfg.setCostoBajadaPlancha(cfgNueva.costoBajadaPlancha());
        entidadCfg.setMargenSubTramo1Pct(cfgNueva.margenSubTramo1Pct());
        entidadCfg.setMargenSubTramo2Pct(cfgNueva.margenSubTramo2Pct());
        entidadCfg.setMargenSubTramo3Pct(cfgNueva.margenSubTramo3Pct());
        entidadCfg.setRedondeoSublimacion(cfgNueva.redondeoSublimacion());
        entidadCfg.setActualizadoEn(LocalDateTime.now());
        configRepository.save(entidadCfg);

        List<CalculadoraDimensionPrecio> dims = dimensionRepository.findByActivoTrueOrderByTecnicaAscIdAsc();
        for (CalculadoraDimensionPrecio dim : dims) {
            CalculoDimension calc = recalcularDimension(dim, cfgNueva);
            dim.setCostoUnitario(calc.costoUnitario());
            dim.setPrecioTramo1(calc.precioTramo1());
            dim.setPrecioTramo2(calc.precioTramo2());
            dim.setPrecioTramo3(calc.precioTramo3());
        }
        dimensionRepository.saveAll(dims);

        return obtenerEstado();
    }

    @Transactional(readOnly = true)
    public CalculadoraPresupuestoResponse presupuestar(CalculadoraPresupuestoRequest request) {
        if (request == null || request.tecnica() == null || request.tecnica() == TecnicaEstampado.NONE) {
            throw badRequest("La técnica debe ser DTF o SUBLIMACION");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw badRequest("Agregá al menos una dimensión con cantidad para presupuestar");
        }

        Map<Long, CalculadoraDimensionPrecio> porId = dimensionRepository.findByActivoTrueOrderByTecnicaAscIdAsc()
                .stream()
                .collect(Collectors.toMap(CalculadoraDimensionPrecio::getId, Function.identity()));

        int cantidadTotal = 0;
        List<LineaPreparada> preparadas = new ArrayList<>(request.items().size());
        for (CalculadoraPresupuestoRequest.Item reqItem : request.items()) {
            if (reqItem == null || reqItem.dimensionId() == null) {
                throw badRequest("Cada línea debe seleccionar una dimensión válida");
            }
            if (reqItem.cantidad() == null || reqItem.cantidad() < 1 || reqItem.cantidad() > 10000) {
                throw badRequest("La cantidad por línea debe estar entre 1 y 10000 unidades");
            }
            CalculadoraDimensionPrecio dim = porId.get(reqItem.dimensionId());
            if (dim == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Dimensión no encontrada");
            }
            if (dim.getTecnica() != request.tecnica()) {
                throw badRequest("Todas las dimensiones del presupuesto deben corresponder a " + request.tecnica());
            }
            cantidadTotal += reqItem.cantidad();
            preparadas.add(new LineaPreparada(dim, reqItem.cantidad()));
        }

        TramoSublimacion tramoSub = resolverTramoSublimacion(cantidadTotal);
        String tramoAplicado = request.tecnica() == TecnicaEstampado.DTF ? "PRECIO_UNICO_DTF" : tramoSub.name();

        BigDecimal metrosDtfTotales = ZERO;
        BigDecimal hojasA4Totales = ZERO;
        int bajadasPlanchaTotales = 0;
        BigDecimal costoTotal = ZERO;
        BigDecimal precioTotal = ZERO;
        List<CalculadoraPresupuestoLineaDto> lineas = new ArrayList<>(preparadas.size());

        StringBuilder whatsappLines = new StringBuilder();
        whatsappLines.append("*Presupuesto Solo Diseño (")
                .append(request.tecnica() == TecnicaEstampado.DTF ? "DTF" : "Sublimación")
                .append(")*\n");

        for (LineaPreparada lp : preparadas) {
            CalculadoraDimensionPrecio dim = lp.dim();
            int qty = lp.cantidad();
            BigDecimal qtyBd = BigDecimal.valueOf(qty);
            BigDecimal precioUnit = resolverPrecioUnitario(dim, request.tecnica(), tramoSub);
            BigDecimal costoUnit = scale(dim.getCostoUnitario());
            BigDecimal costoSub = scale(costoUnit.multiply(qtyBd));
            BigDecimal precioSub = scale(precioUnit.multiply(qtyBd));

            BigDecimal consumoParcial;
            if (request.tecnica() == TecnicaEstampado.DTF) {
                int entran = dim.getEntranPorMetro() != null && dim.getEntranPorMetro() > 0 ? dim.getEntranPorMetro() : 1;
                consumoParcial = qtyBd.divide(BigDecimal.valueOf(entran), 2, RoundingMode.HALF_UP);
                metrosDtfTotales = scale(metrosDtfTotales.add(consumoParcial));
            } else {
                BigDecimal factor = dim.getFactorHojaA4() != null ? dim.getFactorHojaA4() : BigDecimal.ONE;
                int bajadas = dim.getBajadasPlancha() != null ? dim.getBajadasPlancha() : 1;
                consumoParcial = scale(factor.multiply(qtyBd));
                hojasA4Totales = scale(hojasA4Totales.add(consumoParcial));
                bajadasPlanchaTotales += bajadas * qty;
            }

            costoTotal = scale(costoTotal.add(costoSub));
            precioTotal = scale(precioTotal.add(precioSub));

            lineas.add(new CalculadoraPresupuestoLineaDto(
                    dim.getId(),
                    dim.getNombre(),
                    dim.getMedidaCm(),
                    qty,
                    consumoParcial,
                    costoUnit,
                    precioUnit,
                    costoSub,
                    precioSub
            ));

            whatsappLines.append("• ")
                    .append(qty)
                    .append("× ")
                    .append(dim.getNombre())
                    .append(" (")
                    .append(dim.getMedidaCm())
                    .append(" cm): $")
                    .append(precioSub.toPlainString())
                    .append("\n");
        }

        BigDecimal gananciaNeta = scale(precioTotal.subtract(costoTotal));
        BigDecimal margenRealPct = precioTotal.compareTo(BigDecimal.ZERO) > 0
                ? scale(gananciaNeta.multiply(HUNDRED).divide(precioTotal, 4, RoundingMode.HALF_UP))
                : ZERO;
        BigDecimal montoSena50 = scale(precioTotal.multiply(HALF));

        whatsappLines.append("Total estimado solo diseño: $").append(precioTotal.toPlainString())
                .append(" (Seña 50%: $").append(montoSena50.toPlainString()).append(")");

        return new CalculadoraPresupuestoResponse(
                request.tecnica(),
                tramoAplicado,
                cantidadTotal,
                metrosDtfTotales,
                hojasA4Totales,
                bajadasPlanchaTotales,
                costoTotal,
                precioTotal,
                gananciaNeta,
                margenRealPct,
                montoSena50,
                lineas,
                whatsappLines.toString()
        );
    }

    /**
     * Calcula el presupuesto DTF por prendas, bajadas de plancha ($2.500 c/u),
     * compra mínima opcional (1 metro DTF) y estampas Frente/Espalda basadas en tarifas activas.
     */
    @Transactional(readOnly = true)
    public CalculadoraDtfPresupuestoResponse presupuestarDtf(CalculadoraDtfPresupuestoRequest request) {
        if (request == null) {
            throw badRequest("Los datos del presupuesto DTF son obligatorios");
        }
        BigDecimal costoMetro = requirePositive(request.costoMetroDtf(), "El costo del metro DTF debe ser mayor a cero");
        if (costoMetro.compareTo(MAX_COSTO_METRO_DTF) > 0) {
            throw badRequest("El costo del metro DTF no puede superar $10.000.000");
        }
        if (request.cantidadPrendas() == null || request.cantidadPrendas() < 1 || request.cantidadPrendas() > 10000) {
            throw badRequest("La cantidad de prendas debe estar entre 1 y 10000");
        }
        if (request.cantidadBajadas() == null || request.cantidadBajadas() < 0 || request.cantidadBajadas() > 20) {
            throw badRequest("La cantidad de bajadas debe estar entre 0 y 20");
        }
        if (request.estampas() == null || request.estampas().isEmpty() || request.estampas().size() > 2) {
            throw badRequest("Seleccioná entre 1 y 2 estampas (Frente y/o Espalda)");
        }

        Map<Long, TarifaEstampado> tarifasDtfPorId = tarifaEstampadoRepository
                .findByActivoTrueAndTecnicaOrderByIdAsc(TecnicaEstampado.DTF)
                .stream()
                .collect(Collectors.toMap(TarifaEstampado::getId, Function.identity()));

        Map<String, TarifaEstampado> seleccionadasPorLado = new LinkedHashMap<>();
        for (CalculadoraDtfPresupuestoRequest.EstampaItem item : request.estampas()) {
            if (item == null || item.lado() == null) {
                throw badRequest("Cada estampa debe indicar el lado (FRENTE o ESPALDA)");
            }
            String ladoNorm = item.lado().trim().toUpperCase(Locale.ROOT);
            if (!"FRENTE".equals(ladoNorm) && !"ESPALDA".equals(ladoNorm)) {
                throw badRequest("El lado de estampa debe ser FRENTE o ESPALDA");
            }
            if (seleccionadasPorLado.containsKey(ladoNorm)) {
                throw badRequest("No se puede repetir el lado " + ladoNorm + " en el mismo presupuesto");
            }
            if (item.tarifaEstampadoId() == null) {
                throw badRequest("Debés elegir un tamaño prediseñado para " + ("FRENTE".equals(ladoNorm) ? "Frente" : "Espalda"));
            }

            TarifaEstampado tarifa = tarifasDtfPorId.get(item.tarifaEstampadoId());
            if (tarifa == null) {
                TarifaEstampado existente = tarifaEstampadoRepository.findById(item.tarifaEstampadoId()).orElse(null);
                if (existente != null) {
                    throw badRequest("La tarifa seleccionada no corresponde a una tarifa DTF activa");
                }
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarifa de estampado DTF no encontrada");
            }
            seleccionadasPorLado.put(ladoNorm, tarifa);
        }

        int cantidadPrendas = request.cantidadPrendas();
        int cantidadBajadas = request.cantidadBajadas();
        BigDecimal prendasBd = BigDecimal.valueOf(cantidadPrendas);

        BigDecimal subtotalEstampasPorPrenda = ZERO;
        BigDecimal subtotalEstampasTotal = ZERO;
        BigDecimal metrosDtfTotales = ZERO;
        List<CalculadoraDtfEstampaLineaDto> lineas = new ArrayList<>(seleccionadasPorLado.size());

        StringBuilder whatsappLines = new StringBuilder();
        whatsappLines.append("*Presupuesto DTF*\n")
                .append("Prendas: ").append(cantidadPrendas).append("\n");

        for (Map.Entry<String, TarifaEstampado> entry : seleccionadasPorLado.entrySet()) {
            String lado = entry.getKey();
            TarifaEstampado tarifa = entry.getValue();
            BigDecimal precioUnit = scale(tarifa.getPrecioTramo1());
            BigDecimal subtotal = scale(precioUnit.multiply(prendasBd));
            int entran = tarifa.getEntranPorMetro() != null && tarifa.getEntranPorMetro() > 0 ? tarifa.getEntranPorMetro() : 1;
            BigDecimal metrosParcial = prendasBd.divide(BigDecimal.valueOf(entran), 2, RoundingMode.HALF_UP);
            DimensionCm dimCm = parsearMedidaCm(tarifa.getMedidaCm());

            subtotalEstampasPorPrenda = scale(subtotalEstampasPorPrenda.add(precioUnit));
            subtotalEstampasTotal = scale(subtotalEstampasTotal.add(subtotal));
            metrosDtfTotales = scale(metrosDtfTotales.add(metrosParcial));

            lineas.add(new CalculadoraDtfEstampaLineaDto(
                    lado,
                    tarifa.getId(),
                    tarifa.getNombreEstampa(),
                    tarifa.getMedidaCm(),
                    dimCm.anchoCm(),
                    dimCm.largoCm(),
                    cantidadPrendas,
                    metrosParcial,
                    precioUnit,
                    subtotal
            ));

            String ladoLabel = "FRENTE".equals(lado) ? "Frente" : "Espalda";
            whatsappLines.append("• ")
                    .append(ladoLabel)
                    .append(" (")
                    .append(tarifa.getNombreEstampa())
                    .append(" · ")
                    .append(dimCm.anchoCm()).append("×").append(dimCm.largoCm()).append(" cm ×")
                    .append(cantidadPrendas)
                    .append("): $")
                    .append(subtotal.toPlainString())
                    .append(" ($")
                    .append(precioUnit.toPlainString())
                    .append(" c/u)\n");
        }

        BigDecimal precioBajadaPlancha = obtenerPrecioBajadaPlanchaGlobal();
        BigDecimal subtotalBajadasPorPrenda = scale(precioBajadaPlancha.multiply(BigDecimal.valueOf(cantidadBajadas)));
        BigDecimal subtotalBajadasTotal = scale(subtotalBajadasPorPrenda.multiply(prendasBd));
        if (cantidadBajadas > 0) {
            whatsappLines.append("• Bajadas de plancha (")
                    .append(cantidadBajadas)
                    .append(" × $")
                    .append(precioBajadaPlancha.toPlainString())
                    .append(" × ")
                    .append(cantidadPrendas)
                    .append("): $")
                    .append(subtotalBajadasTotal.toPlainString())
                    .append("\n");
        }

        boolean incluirCompraMinima = Boolean.TRUE.equals(request.incluirCompraMinima());
        BigDecimal montoCompraMinima = incluirCompraMinima ? costoMetro : ZERO;
        if (incluirCompraMinima) {
            whatsappLines.append("• Compra mínima (1 m DTF): $")
                    .append(montoCompraMinima.toPlainString())
                    .append("\n");
        }

        BigDecimal totalGeneral = scale(subtotalEstampasTotal.add(subtotalBajadasTotal).add(montoCompraMinima));
        BigDecimal precioPorPrenda = scale(totalGeneral.divide(prendasBd, 4, RoundingMode.HALF_UP));
        BigDecimal costoInsumoDtf = scale(metrosDtfTotales.multiply(costoMetro));
        BigDecimal montoSena50 = scale(totalGeneral.multiply(HALF));

        whatsappLines.append("Precio por prenda: $").append(precioPorPrenda.toPlainString()).append("\n")
                .append("Total estimado: $").append(totalGeneral.toPlainString())
                .append(" (Seña 50%: $").append(montoSena50.toPlainString()).append(")");

        return new CalculadoraDtfPresupuestoResponse(
                costoMetro,
                cantidadPrendas,
                cantidadBajadas,
                precioBajadaPlancha,
                incluirCompraMinima,
                montoCompraMinima,
                subtotalEstampasPorPrenda,
                subtotalEstampasTotal,
                subtotalBajadasPorPrenda,
                subtotalBajadasTotal,
                precioPorPrenda,
                totalGeneral,
                metrosDtfTotales,
                costoInsumoDtf,
                montoSena50,
                lineas,
                whatsappLines.toString()
        );
    }

    private CalculadoraConfigDto validarYNormalizarConfig(CalculadoraConfigRequest req) {
        if (req == null) {
            throw badRequest("La configuración de calculadora es obligatoria");
        }
        BigDecimal costoMetro = requirePositive(req.costoMetroDtf(), "El costo del metro DTF debe ser mayor a cero");
        BigDecimal margenDtf = requireNonNegative(req.margenDtfPct(), "El margen DTF no puede ser negativo");
        BigDecimal mermaDtf = requireNonNegative(req.mermaDtfPct(), "La merma DTF no puede ser negativa");
        if (mermaDtf.compareTo(MAX_MERMA) >= 0) {
            throw badRequest("La merma DTF debe ser menor al 90%");
        }
        int redondeoDtf = requireValidRedondeo(req.redondeoDtf(), "Redondeo DTF inválido");

        BigDecimal costoHoja = requirePositive(req.costoHojaA4Sublimacion(), "El costo por hoja A4 de Sublimación debe ser mayor a cero");
        BigDecimal costoPlancha = requireNonNegative(req.costoBajadaPlancha(), "El costo de bajada de plancha no puede ser negativo");
        BigDecimal m1 = requireNonNegative(req.margenSubTramo1Pct(), "Margen Sublimación tramo 1 inválido");
        BigDecimal m2 = requireNonNegative(req.margenSubTramo2Pct(), "Margen Sublimación tramo 2 inválido");
        BigDecimal m3 = requireNonNegative(req.margenSubTramo3Pct(), "Margen Sublimación tramo 3 inválido");
        if (m1.compareTo(m2) < 0 || m2.compareTo(m3) < 0) {
            throw badRequest("En Sublimación los márgenes deben cumplir Tramo 1 >= Tramo 2 >= Tramo 3");
        }
        int redondeoSub = requireValidRedondeo(req.redondeoSublimacion(), "Redondeo Sublimación inválido");

        return new CalculadoraConfigDto(
                costoMetro,
                margenDtf,
                mermaDtf,
                redondeoDtf,
                costoHoja,
                costoPlancha,
                m1,
                m2,
                m3,
                redondeoSub
        );
    }

    private CalculadoraSimulacionItemDto calcularSimulacionItem(CalculadoraDimensionPrecio dim, CalculadoraConfigDto cfg) {
        CalculoDimension calc = recalcularDimension(dim, cfg);
        BigDecimal gananciaNueva = scale(calc.precioTramo1().subtract(calc.costoUnitario()));
        return new CalculadoraSimulacionItemDto(
                dim.getId(),
                dim.getTecnica(),
                dim.getNombre(),
                dim.getMedidaCm(),
                dim.getEntranPorMetro(),
                scale(dim.getCostoUnitario()),
                calc.costoUnitario(),
                scale(dim.getPrecioTramo1()),
                calc.precioTramo1(),
                dim.getPrecioTramo2() != null ? scale(dim.getPrecioTramo2()) : null,
                calc.precioTramo2(),
                dim.getPrecioTramo3() != null ? scale(dim.getPrecioTramo3()) : null,
                calc.precioTramo3(),
                gananciaNueva
        );
    }

    private CalculoDimension recalcularDimension(CalculadoraDimensionPrecio dim, CalculadoraConfigDto cfg) {
        if (dim.getTecnica() == TecnicaEstampado.DTF) {
            int entran = dim.getEntranPorMetro() != null && dim.getEntranPorMetro() > 0 ? dim.getEntranPorMetro() : 1;
            BigDecimal divisorMerma = BigDecimal.ONE.subtract(cfg.mermaDtfPct().divide(HUNDRED, 6, RoundingMode.HALF_UP));
            BigDecimal costoEfectivoMetro = cfg.costoMetroDtf().divide(divisorMerma, 6, RoundingMode.HALF_UP);
            BigDecimal costoUnit = scale(costoEfectivoMetro.divide(BigDecimal.valueOf(entran), 6, RoundingMode.HALF_UP));
            BigDecimal mult = BigDecimal.ONE.add(cfg.margenDtfPct().divide(HUNDRED, 6, RoundingMode.HALF_UP));
            BigDecimal precioDtf = roundUpCommercial(costoUnit.multiply(mult), cfg.redondeoDtf());
            return new CalculoDimension(costoUnit, precioDtf, null, null);
        }

        BigDecimal factor = dim.getFactorHojaA4() != null ? dim.getFactorHojaA4() : BigDecimal.ONE;
        int bajadas = dim.getBajadasPlancha() != null ? dim.getBajadasPlancha() : 1;
        BigDecimal costoImpresion = cfg.costoHojaA4Sublimacion().multiply(factor);
        BigDecimal costoPlanchado = cfg.costoBajadaPlancha().multiply(BigDecimal.valueOf(bajadas));
        BigDecimal costoUnit = scale(costoImpresion.add(costoPlanchado));

        BigDecimal p1 = applyMarginAndRound(costoUnit, cfg.margenSubTramo1Pct(), cfg.redondeoSublimacion());
        BigDecimal p2 = applyMarginAndRound(costoUnit, cfg.margenSubTramo2Pct(), cfg.redondeoSublimacion());
        BigDecimal p3 = applyMarginAndRound(costoUnit, cfg.margenSubTramo3Pct(), cfg.redondeoSublimacion());
        return new CalculoDimension(costoUnit, p1, p2, p3);
    }

    private BigDecimal applyMarginAndRound(BigDecimal costo, BigDecimal margenPct, int redondeoStep) {
        BigDecimal mult = BigDecimal.ONE.add(margenPct.divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return roundUpCommercial(costo.multiply(mult), redondeoStep);
    }

    private BigDecimal roundUpCommercial(BigDecimal raw, int stepInt) {
        if (stepInt <= 1) {
            return scale(raw);
        }
        BigDecimal step = BigDecimal.valueOf(stepInt);
        BigDecimal quotient = raw.divide(step, 0, RoundingMode.CEILING);
        return scale(quotient.multiply(step));
    }

    private BigDecimal resolverPrecioUnitario(
            CalculadoraDimensionPrecio dim,
            TecnicaEstampado tecnica,
            TramoSublimacion tramo
    ) {
        if (tecnica == TecnicaEstampado.DTF) {
            return scale(dim.getPrecioTramo1());
        }
        return switch (tramo) {
            case TRAMO_3_MAYORISTA -> scale(dim.getPrecioTramo3() != null ? dim.getPrecioTramo3() : dim.getPrecioTramo1());
            case TRAMO_2_SEMI_MAYORISTA -> scale(dim.getPrecioTramo2() != null ? dim.getPrecioTramo2() : dim.getPrecioTramo1());
            default -> scale(dim.getPrecioTramo1());
        };
    }

    private TramoSublimacion resolverTramoSublimacion(int cantidadTotal) {
        if (cantidadTotal >= 10) return TramoSublimacion.TRAMO_3_MAYORISTA;
        if (cantidadTotal >= 5) return TramoSublimacion.TRAMO_2_SEMI_MAYORISTA;
        return TramoSublimacion.TRAMO_1_MINORISTA;
    }

    private CalculadoraCostosConfig obtenerConfigEntidad() {
        return configRepository.findById(CONFIG_ID).orElseGet(() -> {
            CalculadoraCostosConfig def = new CalculadoraCostosConfig();
            def.setId(CONFIG_ID);
            def.setCostoMetroDtf(new BigDecimal("23000.00"));
            def.setMargenDtfPct(new BigDecimal("50.00"));
            def.setMermaDtfPct(ZERO);
            def.setRedondeoDtf(100);
            def.setCostoHojaA4Sublimacion(new BigDecimal("420.00"));
            def.setCostoBajadaPlancha(new BigDecimal("500.00"));
            def.setMargenSubTramo1Pct(new BigDecimal("120.00"));
            def.setMargenSubTramo2Pct(new BigDecimal("90.00"));
            def.setMargenSubTramo3Pct(new BigDecimal("75.00"));
            def.setRedondeoSublimacion(100);
            return def;
        });
    }

    private CalculadoraConfigDto toConfigDto(CalculadoraCostosConfig c) {
        return new CalculadoraConfigDto(
                scale(c.getCostoMetroDtf()),
                scale(c.getMargenDtfPct()),
                scale(c.getMermaDtfPct()),
                c.getRedondeoDtf(),
                scale(c.getCostoHojaA4Sublimacion()),
                scale(c.getCostoBajadaPlancha()),
                scale(c.getMargenSubTramo1Pct()),
                scale(c.getMargenSubTramo2Pct()),
                scale(c.getMargenSubTramo3Pct()),
                c.getRedondeoSublimacion()
        );
    }

    private CalculadoraDimensionDto toDimensionDto(CalculadoraDimensionPrecio d) {
        return new CalculadoraDimensionDto(
                d.getId(),
                d.getTecnica(),
                d.getNombre(),
                d.getMedidaCm(),
                d.getEntranPorMetro(),
                d.getFactorHojaA4(),
                d.getBajadasPlancha(),
                scale(d.getCostoUnitario()),
                scale(d.getPrecioTramo1()),
                d.getPrecioTramo2() != null ? scale(d.getPrecioTramo2()) : null,
                d.getPrecioTramo3() != null ? scale(d.getPrecioTramo3()) : null
        );
    }

    private TarifaEstampadoAdminDto toTarifaAdminDto(TarifaEstampado t) {
        return new TarifaEstampadoAdminDto(
                t.getId(),
                t.getTecnica(),
                t.getCategoriaProducto(),
                t.getNombreEstampa(),
                t.getMedidaCm(),
                t.getEntranPorMetro(),
                scale(t.getCostoInsumoTotal()),
                scale(t.getPrecioTramo1()),
                t.getPrecioTramo2() != null ? scale(t.getPrecioTramo2()) : null,
                t.getPrecioTramo3() != null ? scale(t.getPrecioTramo3()) : null,
                t.isActivo()
        );
    }

    private DimensionCm parsearMedidaCm(String medidaCm) {
        String raw = medidaCm == null ? "" : medidaCm.trim();
        if (raw.isEmpty()) {
            return new DimensionCm("—", "—");
        }
        Matcher matcher = MEDIDA_XY_PATTERN.matcher(raw);
        if (matcher.find()) {
            return new DimensionCm(normalizarNumeroCm(matcher.group(1)), normalizarNumeroCm(matcher.group(2)));
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("1m") || lower.contains("metro")) {
            return new DimensionCm("58", "100");
        }
        return new DimensionCm(raw, "—");
    }

    private String normalizarNumeroCm(String val) {
        String cleaned = val.replace(',', '.').trim();
        if (cleaned.endsWith(".0")) {
            return cleaned.substring(0, cleaned.length() - 2);
        }
        return cleaned;
    }

    private BigDecimal requirePositive(BigDecimal val, String msg) {
        if (val == null || val.compareTo(BigDecimal.ZERO) <= 0) {
            throw badRequest(msg);
        }
        return scale(val);
    }

    private BigDecimal requireNonNegative(BigDecimal val, String msg) {
        if (val == null || val.compareTo(BigDecimal.ZERO) < 0) {
            throw badRequest(msg);
        }
        return scale(val);
    }

    private int requireValidRedondeo(Integer step, String msg) {
        if (step == null || (step != 1 && step != 10 && step != 50 && step != 100 && step != 500 && step != 1000)) {
            throw badRequest(msg);
        }
        return step;
    }

    private BigDecimal scale(BigDecimal val) {
        return val == null ? null : val.setScale(2, RoundingMode.HALF_UP);
    }

    private ResponseStatusException badRequest(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    private record CalculoDimension(
            BigDecimal costoUnitario,
            BigDecimal precioTramo1,
            BigDecimal precioTramo2,
            BigDecimal precioTramo3
    ) {
    }

    private record LineaPreparada(CalculadoraDimensionPrecio dim, int cantidad) {
    }

    private record DimensionCm(String anchoCm, String largoCm) {
    }
}
