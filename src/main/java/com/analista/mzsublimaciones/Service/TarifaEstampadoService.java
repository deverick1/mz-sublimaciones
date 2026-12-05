package com.analista.mzsublimaciones.Service;

import com.analista.mzsublimaciones.Dto.TarifaBajadaPlanchaDto;
import com.analista.mzsublimaciones.Dto.TarifaBajadaPlanchaRequest;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoAdminDto;
import com.analista.mzsublimaciones.Dto.TarifaEstampadoRequest;
import com.analista.mzsublimaciones.Dto.TarifaPublicaDto;
import com.analista.mzsublimaciones.Model.ConfiguracionTarifaEstampado;
import com.analista.mzsublimaciones.Model.TarifaEstampado;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Repository.ConfiguracionTarifaEstampadoRepository;
import com.analista.mzsublimaciones.Repository.TarifaEstampadoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class TarifaEstampadoService {

    public static final BigDecimal DEFAULT_PRECIO_BAJADA_PLANCHA = new BigDecimal("2500.00");
    private static final BigDecimal MAX_PRECIO_BAJADA_PLANCHA = new BigDecimal("10000000.00");

    private final TarifaEstampadoRepository tarifaRepository;
    private final ConfiguracionTarifaEstampadoRepository configTarifaRepository;

    public TarifaEstampadoService(TarifaEstampadoRepository tarifaRepository) {
        this(tarifaRepository, null);
    }

    @Autowired
    public TarifaEstampadoService(
            TarifaEstampadoRepository tarifaRepository,
            ConfiguracionTarifaEstampadoRepository configTarifaRepository
    ) {
        this.tarifaRepository = tarifaRepository;
        this.configTarifaRepository = configTarifaRepository;
    }

    @Transactional(readOnly = true)
    public TarifaBajadaPlanchaDto obtenerPrecioBajadaPlancha() {
        return new TarifaBajadaPlanchaDto(obtenerValorPrecioBajadaPlancha());
    }

    @Transactional(readOnly = true)
    public BigDecimal obtenerValorPrecioBajadaPlancha() {
        if (configTarifaRepository == null) {
            return DEFAULT_PRECIO_BAJADA_PLANCHA;
        }
        return configTarifaRepository.findById(ConfiguracionTarifaEstampado.CONFIG_ID)
                .map(ConfiguracionTarifaEstampado::getPrecioBajadaPlancha)
                .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) >= 0)
                .map(this::scale)
                .orElse(DEFAULT_PRECIO_BAJADA_PLANCHA);
    }

    @Transactional
    public TarifaBajadaPlanchaDto actualizarPrecioBajadaPlancha(TarifaBajadaPlanchaRequest request) {
        if (request == null || request.precioBajadaPlancha() == null) {
            throw error(HttpStatus.BAD_REQUEST, "El precio de la bajada de plancha es obligatorio");
        }
        BigDecimal precio = scale(request.precioBajadaPlancha());
        if (precio.compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El precio de la bajada de plancha no puede ser negativo");
        }
        if (precio.compareTo(MAX_PRECIO_BAJADA_PLANCHA) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "El precio de la bajada de plancha no puede superar $10.000.000");
        }
        if (configTarifaRepository == null) {
            return new TarifaBajadaPlanchaDto(precio);
        }

        ConfiguracionTarifaEstampado config = configTarifaRepository.findById(ConfiguracionTarifaEstampado.CONFIG_ID)
                .orElseGet(() -> {
                    ConfiguracionTarifaEstampado nueva = new ConfiguracionTarifaEstampado();
                    nueva.setId(ConfiguracionTarifaEstampado.CONFIG_ID);
                    return nueva;
                });
        config.setPrecioBajadaPlancha(precio);
        config.setActualizadoEn(LocalDateTime.now());
        configTarifaRepository.save(config);

        return new TarifaBajadaPlanchaDto(precio);
    }

    @Transactional(readOnly = true)
    public List<TarifaEstampadoAdminDto> listarTodasAdmin() {
        return tarifaRepository.findByActivoTrueOrderByTecnicaAscIdAsc()
                .stream()
                .map(this::toAdminDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TarifaPublicaDto> listarPublicas(TecnicaEstampado tecnica) {
        List<TarifaEstampado> tarifas = (tecnica == null || tecnica == TecnicaEstampado.NONE)
                ? tarifaRepository.findByActivoTrueOrderByTecnicaAscIdAsc()
                : tarifaRepository.findByActivoTrueAndTecnicaOrderByIdAsc(tecnica);

        return tarifas.stream()
                .map(this::toPublicDto)
                .toList();
    }

    @Transactional
    public TarifaEstampadoAdminDto crear(TarifaEstampadoRequest request) {
        validarRequest(request);
        String nombre = request.nombreEstampa().trim();
        if (tarifaRepository.existsByTecnicaAndNombreEstampaIgnoreCase(request.tecnica(), nombre)) {
            throw error(HttpStatus.CONFLICT, "Ya existe una tarifa con ese nombre para la técnica seleccionada");
        }

        TarifaEstampado tarifa = new TarifaEstampado();
        aplicarCampos(tarifa, request);
        return toAdminDto(tarifaRepository.save(tarifa));
    }

    @Transactional
    public TarifaEstampadoAdminDto actualizar(Long id, TarifaEstampadoRequest request) {
        validarRequest(request);
        TarifaEstampado tarifa = tarifaRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tarifa de estampado no encontrada"));

        String nombre = request.nombreEstampa().trim();
        if (tarifaRepository.existsByTecnicaAndNombreEstampaIgnoreCaseAndIdNot(request.tecnica(), nombre, id)) {
            throw error(HttpStatus.CONFLICT, "Ya existe una tarifa con ese nombre para la técnica seleccionada");
        }

        aplicarCampos(tarifa, request);
        return toAdminDto(tarifaRepository.save(tarifa));
    }

    @Transactional
    public void desactivar(Long id) {
        TarifaEstampado tarifa = tarifaRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tarifa de estampado no encontrada"));
        tarifa.setActivo(false);
        tarifaRepository.save(tarifa);
    }

    private void validarRequest(TarifaEstampadoRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "Los datos de la tarifa son obligatorios");
        }
        if (request.tecnica() == null || request.tecnica() == TecnicaEstampado.NONE) {
            throw error(HttpStatus.BAD_REQUEST, "La técnica de estampado debe ser SUBLIMACION o DTF");
        }
        if (request.nombreEstampa() == null || request.nombreEstampa().trim().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre de la estampa es obligatorio");
        }
        if (request.medidaCm() == null || request.medidaCm().trim().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "La medida de la estampa es obligatoria");
        }
        if (request.costoInsumoTotal() != null && request.costoInsumoTotal().compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El costo del insumo no puede ser negativo");
        }
        if (request.precioTramo1() == null || request.precioTramo1().compareTo(BigDecimal.ZERO) <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "El precio de la estampa debe ser mayor a cero");
        }

        if (request.tecnica() == TecnicaEstampado.SUBLIMACION
                && (request.precioTramo2() != null || request.precioTramo3() != null)) {
            if (request.precioTramo2() == null || request.precioTramo3() == null
                    || request.precioTramo3().compareTo(BigDecimal.ZERO) <= 0
                    || request.precioTramo1().compareTo(request.precioTramo2()) < 0
                    || request.precioTramo2().compareTo(request.precioTramo3()) < 0) {
                throw error(HttpStatus.BAD_REQUEST, "En Sublimación los tramos deben cumplir tramo1 >= tramo2 >= tramo3");
            }
        } else if (request.tecnica() == TecnicaEstampado.DTF
                && request.entranPorMetro() != null && request.entranPorMetro() < 1) {
            throw error(HttpStatus.BAD_REQUEST, "En DTF la cantidad por metro debe ser mayor o igual a 1");
        }
    }

    private void aplicarCampos(TarifaEstampado tarifa, TarifaEstampadoRequest request) {
        tarifa.setTecnica(request.tecnica());
        tarifa.setNombreEstampa(request.nombreEstampa().trim());
        tarifa.setMedidaCm(request.medidaCm().trim());

        if (request.tecnica() == TecnicaEstampado.DTF) {
            Integer entran = request.entranPorMetro() != null
                    ? request.entranPorMetro()
                    : (tarifa.getEntranPorMetro() != null && tarifa.getEntranPorMetro() >= 1
                            ? tarifa.getEntranPorMetro()
                            : 1);
            tarifa.setEntranPorMetro(entran);
        } else {
            tarifa.setEntranPorMetro(null);
        }

        BigDecimal costo = request.costoInsumoTotal() != null
                ? scale(request.costoInsumoTotal())
                : (tarifa.getCostoInsumoTotal() != null ? scale(tarifa.getCostoInsumoTotal()) : scale(BigDecimal.ZERO));
        tarifa.setCostoInsumoTotal(costo);

        tarifa.setPrecioTramo1(scale(request.precioTramo1()));
        tarifa.setPrecioTramo2(request.tecnica() == TecnicaEstampado.SUBLIMACION ? scale(request.precioTramo2()) : null);
        tarifa.setPrecioTramo3(request.tecnica() == TecnicaEstampado.SUBLIMACION ? scale(request.precioTramo3()) : null);
        tarifa.setActivo(request.activo() == null || request.activo());
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private TarifaEstampadoAdminDto toAdminDto(TarifaEstampado t) {
        return new TarifaEstampadoAdminDto(
                t.getId(),
                t.getTecnica(),
                t.getNombreEstampa(),
                t.getMedidaCm(),
                t.getEntranPorMetro(),
                t.getCostoInsumoTotal(),
                t.getPrecioTramo1(),
                t.getPrecioTramo2(),
                t.getPrecioTramo3(),
                t.isActivo()
        );
    }

    private TarifaPublicaDto toPublicDto(TarifaEstampado t) {
        return new TarifaPublicaDto(
                t.getId(),
                t.getTecnica(),
                t.getNombreEstampa(),
                t.getMedidaCm(),
                t.getEntranPorMetro(),
                t.getPrecioTramo1(),
                t.getPrecioTramo2(),
                t.getPrecioTramo3()
        );
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
