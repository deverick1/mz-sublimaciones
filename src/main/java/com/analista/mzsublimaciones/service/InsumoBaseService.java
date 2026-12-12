package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.AlertasStockResponse;
import com.analista.mzsublimaciones.dto.request.ConsumoInsumoRequest;
import com.analista.mzsublimaciones.dto.request.InsumoBaseRequest;
import com.analista.mzsublimaciones.dto.response.InsumoBaseResponse;
import com.analista.mzsublimaciones.dto.response.InsumoConsumibleDto;
import com.analista.mzsublimaciones.dto.response.InsumoVariantePublicaDto;
import com.analista.mzsublimaciones.dto.response.MovimientoStockResponse;
import com.analista.mzsublimaciones.dto.request.ReposicionInsumoRequest;
import com.analista.mzsublimaciones.model.CategoriaInsumo;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.MovimientoStock;
import com.analista.mzsublimaciones.model.TipoMovimientoStock;
import com.analista.mzsublimaciones.model.Usuario;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.MovimientoStockRepository;
import com.analista.mzsublimaciones.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class InsumoBaseService {

    private final InsumoBaseRepository insumoBaseRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final UsuarioRepository usuarioRepository;

    public InsumoBaseService(
            InsumoBaseRepository insumoBaseRepository,
            MovimientoStockRepository movimientoStockRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.insumoBaseRepository = insumoBaseRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<InsumoBaseResponse> listarTodos() {
        return insumoBaseRepository.findByActivoTrueOrderByNombreAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InsumoConsumibleDto> listarConsumibles() {
        return insumoBaseRepository.findByActivoTrueAndEsConsumibleTrueOrderByNombreAsc()
                .stream()
                .map(this::toConsumibleDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InsumoVariantePublicaDto> listarVariantesPublicas(CategoriaInsumo categoria) {
        if (categoria == CategoriaInsumo.CONSUMIBLE) {
            throw error(HttpStatus.BAD_REQUEST, "Los consumibles internos no están disponibles en el catálogo público");
        }
        List<InsumoBase> insumos = categoria == null
                ? insumoBaseRepository.findByActivoTrueOrderByNombreAsc()
                : insumoBaseRepository.findByActivoTrueAndCategoriaOrderByNombreAsc(categoria);

        return insumos.stream()
                .filter(i -> !i.isEsConsumible())
                .map(this::toVariantePublicaDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public InsumoBaseResponse obtenerPorId(Long id) {
        return toResponse(buscarActivoOError(id));
    }

    @Transactional
    public InsumoBaseResponse crear(InsumoBaseRequest request) {
        validarRequest(request);
        InsumoBase insumo = new InsumoBase();
        aplicarCampos(insumo, request);
        return toResponse(insumoBaseRepository.save(insumo));
    }

    @Transactional
    public InsumoBaseResponse actualizar(Long id, InsumoBaseRequest request) {
        validarRequest(request);
        InsumoBase insumo = buscarActivoOError(id);
        aplicarCampos(insumo, request);
        return toResponse(insumoBaseRepository.save(insumo));
    }

    @Transactional
    public void desactivar(Long id) {
        InsumoBase insumo = buscarActivoOError(id);
        insumo.setActivo(false);
        insumoBaseRepository.save(insumo);
    }

    @Transactional
    public InsumoBaseResponse registrarReposicion(Long id, ReposicionInsumoRequest request, String usuarioEmail) {
        if (request == null || request.cantidad() == null || request.cantidad() <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "La cantidad a reponer debe ser mayor a cero");
        }
        String motivo = request.motivo() == null ? "" : request.motivo().trim();
        if (motivo.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El motivo de reposición es obligatorio");
        }

        InsumoBase insumo = insumoBaseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base no encontrado"));
        if (!insumo.isActivo()) {
            throw error(HttpStatus.CONFLICT, "El insumo se encuentra inactivo");
        }

        int nuevoStock = insumo.getStockActual() + request.cantidad();
        insumo.setStockActual(nuevoStock);
        InsumoBase guardado = insumoBaseRepository.save(insumo);

        registrarMovimiento(guardado, TipoMovimientoStock.REPOSICION, request.cantidad(), nuevoStock, motivo, usuarioEmail);
        return toResponse(guardado);
    }

    @Transactional
    public InsumoConsumibleDto registrarBajaConsumible(Long id, ConsumoInsumoRequest request, String usuarioEmail) {
        if (request == null || request.cantidad() == null || request.cantidad() <= 0) {
            throw error(HttpStatus.BAD_REQUEST, "La cantidad a descontar debe ser mayor a cero");
        }
        String motivo = request.motivo() == null ? "" : request.motivo().trim();
        if (motivo.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El motivo del consumo es obligatorio");
        }

        InsumoBase insumo = insumoBaseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base no encontrado"));
        if (!insumo.isActivo()) {
            throw error(HttpStatus.CONFLICT, "El insumo se encuentra inactivo");
        }
        if (!insumo.isEsConsumible()) {
            throw error(HttpStatus.CONFLICT, "El insumo no es un consumible habilitado para baja manual");
        }

        int nuevoStock = insumo.getStockActual() - request.cantidad();
        insumo.setStockActual(nuevoStock);
        InsumoBase guardado = insumoBaseRepository.save(insumo);

        registrarMovimiento(guardado, TipoMovimientoStock.BAJA_CONSUMIBLE, -request.cantidad(), nuevoStock, motivo, usuarioEmail);
        return toConsumibleDto(guardado);
    }

    @Transactional(readOnly = true)
    public List<MovimientoStockResponse> listarMovimientos(Long insumoId) {
        buscarActivoOError(insumoId);
        return movimientoStockRepository.findByInsumoBaseIdOrderByFechaDesc(insumoId)
                .stream()
                .map(m -> new MovimientoStockResponse(
                        m.getId(),
                        m.getInsumoBase().getId(),
                        m.getTipo(),
                        m.getCantidadDelta(),
                        m.getStockResultante(),
                        m.getMotivo(),
                        m.getUsuario() != null ? m.getUsuario().getEmail() : null,
                        m.getFecha()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AlertasStockResponse obtenerAlertas() {
        List<InsumoBaseResponse> requierenReposicion = insumoBaseRepository
                .findByActivoTrueAndStockActualLessThanOrderByStockActualAsc(0)
                .stream()
                .map(this::toResponse)
                .toList();

        List<InsumoBaseResponse> bajoMinimo = insumoBaseRepository
                .findActivosBajoMinimo()
                .stream()
                .map(this::toResponse)
                .toList();

        return new AlertasStockResponse(requierenReposicion, bajoMinimo);
    }

    private void registrarMovimiento(
            InsumoBase insumo,
            TipoMovimientoStock tipo,
            int delta,
            int stockResultante,
            String motivo,
            String usuarioEmail
    ) {
        Usuario usuario = usuarioEmail == null || usuarioEmail.isBlank()
                ? null
                : usuarioRepository.findByEmail(usuarioEmail).orElse(null);

        MovimientoStock movimiento = new MovimientoStock();
        movimiento.setInsumoBase(insumo);
        movimiento.setTipo(tipo);
        movimiento.setCantidadDelta(delta);
        movimiento.setStockResultante(stockResultante);
        movimiento.setMotivo(motivo);
        movimiento.setUsuario(usuario);
        movimientoStockRepository.save(movimiento);
    }

    private void validarRequest(InsumoBaseRequest request) {
        if (request == null || request.nombre() == null || request.nombre().trim().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre del insumo es obligatorio");
        }
        if (request.categoria() == null) {
            throw error(HttpStatus.BAD_REQUEST, "La categoría del insumo es obligatoria");
        }
        if (request.stockMinimo() != null && request.stockMinimo() < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El stock mínimo no puede ser negativo");
        }
        if (request.costoUnitario() == null || request.costoUnitario().compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El costo unitario no puede ser negativo");
        }
    }

    private void aplicarCampos(InsumoBase insumo, InsumoBaseRequest request) {
        insumo.setNombre(request.nombre().trim());
        insumo.setCategoria(request.categoria());
        insumo.setTalle(trimToNull(request.talle()));
        insumo.setColor(trimToNull(request.color()));
        if (request.stockActual() != null) {
            insumo.setStockActual(request.stockActual());
        }
        insumo.setStockMinimo(request.stockMinimo() != null ? request.stockMinimo() : 0);
        insumo.setCostoUnitario(request.costoUnitario().setScale(2, RoundingMode.HALF_UP));
        insumo.setEsConsumible(Boolean.TRUE.equals(request.esConsumible()));
        insumo.setActivo(request.activo() == null || request.activo());
    }

    private InsumoBase buscarActivoOError(Long id) {
        return insumoBaseRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base no encontrado"));
    }

    private InsumoBaseResponse toResponse(InsumoBase i) {
        return new InsumoBaseResponse(
                i.getId(),
                i.getNombre(),
                i.getCategoria(),
                i.getTalle(),
                i.getColor(),
                i.getStockActual(),
                i.getStockMinimo(),
                i.getCostoUnitario(),
                i.isEsConsumible(),
                i.isActivo()
        );
    }

    private InsumoConsumibleDto toConsumibleDto(InsumoBase i) {
        return new InsumoConsumibleDto(
                i.getId(),
                i.getNombre(),
                i.getTalle(),
                i.getColor(),
                i.getStockActual(),
                i.getStockMinimo()
        );
    }

    private InsumoVariantePublicaDto toVariantePublicaDto(InsumoBase i) {
        return new InsumoVariantePublicaDto(
                i.getId(),
                i.getNombre(),
                i.getCategoria(),
                i.getTalle(),
                i.getColor(),
                i.getStockActual() <= 0
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
