package com.analista.mzsublimaciones.service;

import com.analista.mzsublimaciones.dto.response.ProductoPublicDto;
import com.analista.mzsublimaciones.dto.request.ProductoAdminRequest;
import com.analista.mzsublimaciones.dto.response.ProductoAdminResponse;
import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.InsumoBase;
import com.analista.mzsublimaciones.model.Producto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.repository.InsumoBaseRepository;
import com.analista.mzsublimaciones.repository.ProductoRepository;
import com.analista.mzsublimaciones.dto.response.ObjectUploadResult;
import com.analista.mzsublimaciones.model.StorageVisibility;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;

@Service
public class CatalogoProductoService {

    private static final long MAX_COVER_BYTES = 5L * 1024 * 1024;
    private static final String PUBLIC_PORTADAS_MARKER = "public/portadas/";

    private final ProductoRepository productoRepository;
    private final InsumoBaseRepository insumoBaseRepository;
    private final ObjectStorageService objectStorageService;

    public CatalogoProductoService(
            ProductoRepository productoRepository,
            InsumoBaseRepository insumoBaseRepository,
            ObjectStorageService objectStorageService
    ) {
        this.productoRepository = productoRepository;
        this.insumoBaseRepository = insumoBaseRepository;
        this.objectStorageService = objectStorageService;
    }

    @Transactional(readOnly = true)
    public List<ProductoAdminResponse> listarAdmin() {
        return productoRepository.findByActivoTrueOrderByNombreAsc()
                .stream()
                .map(this::toAdminResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoAdminResponse obtenerAdmin(Integer id) {
        return toAdminResponse(buscarProducto(id));
    }

    @Transactional
    public ProductoAdminResponse crearAdmin(ProductoAdminRequest request) {
        validarRequest(request);
        Producto producto = new Producto();
        aplicarCampos(producto, request);
        return toAdminResponse(productoRepository.save(producto));
    }

    @Transactional
    public ProductoAdminResponse actualizarAdmin(Integer id, ProductoAdminRequest request) {
        validarRequest(request);
        Producto producto = buscarProducto(id);
        aplicarCampos(producto, request);
        return toAdminResponse(productoRepository.save(producto));
    }

    @Transactional
    public void desactivarAdmin(Integer id) {
        Producto producto = buscarProducto(id);
        producto.setActivo(false);
        producto.setPublicado(false);
        productoRepository.save(producto);
    }

    @Transactional
    public ProductoAdminResponse actualizarPortada(Integer id, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El archivo de portada es obligatorio");
        }
        if (file.getSize() > MAX_COVER_BYTES) {
            throw error(HttpStatus.BAD_REQUEST, "La portada no puede superar los 5 MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer el archivo de portada", ex);
        }

        String contentType = detectarImagenValida(bytes);
        if (contentType == null) {
            throw error(HttpStatus.BAD_REQUEST, "La portada debe ser una imagen PNG o JPEG válida");
        }

        Producto producto = buscarProducto(id);
        String previousKey = extractStorageKey(producto.getImagenPortadaUrl());

        ObjectUploadResult uploadResult;
        try {
            uploadResult = objectStorageService.upload(
                    StorageVisibility.PUBLIC,
                    "portadas",
                    file.getOriginalFilename(),
                    contentType,
                    new ByteArrayInputStream(bytes),
                    bytes.length
            );
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo almacenar la portada en Object Storage", ex);
        }

        producto.setImagenPortadaUrl(uploadResult.publicUrl() != null ? uploadResult.publicUrl() : uploadResult.key());
        Producto guardado = productoRepository.save(producto);

        if (previousKey != null && !previousKey.equals(uploadResult.key())) {
            try {
                objectStorageService.deleteIfExists(previousKey);
            } catch (IOException ignored) {
                // La limpieza posterior no revierte la actualización exitosa de portada
            }
        }

        return toAdminResponse(guardado);
    }

    @Transactional(readOnly = true)
    public List<ProductoPublicDto> listarCatalogoPublico(CategoriaProducto categoria, TipoProducto tipo) {
        return productoRepository.findCatalogoPublico(categoria, tipo)
                .stream()
                .map(this::toPublicDto)
                .toList();
    }

    private void validarRequest(ProductoAdminRequest request) {
        if (request == null || request.nombre() == null || request.nombre().trim().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "El nombre del producto es obligatorio");
        }
        if (request.tipo() == null) {
            throw error(HttpStatus.BAD_REQUEST, "El tipo de producto es obligatorio");
        }
        if (request.categoriaComercial() == null) {
            throw error(HttpStatus.BAD_REQUEST, "La categoría comercial es obligatoria");
        }
        if (request.categoriaComercial() == CategoriaProducto.TAZA
                && request.tecnicaDefault() == TecnicaEstampado.DTF) {
            throw error(HttpStatus.BAD_REQUEST, "Los productos tipo taza solo admiten la técnica Sublimación");
        }
        if (request.precioFijo() != null && request.precioFijo().compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El precio fijo no puede ser negativo");
        }
        if (request.costoFijo() != null && request.costoFijo().compareTo(BigDecimal.ZERO) < 0) {
            throw error(HttpStatus.BAD_REQUEST, "El costo fijo no puede ser negativo");
        }
    }

    private void aplicarCampos(Producto producto, ProductoAdminRequest request) {
        producto.setNombre(request.nombre().trim());
        producto.setDescripcion(request.descripcion() != null ? request.descripcion().trim() : null);
        producto.setTipo(request.tipo());
        producto.setCategoriaComercial(request.categoriaComercial());
        producto.setTecnicaDefault(request.tecnicaDefault() != null ? request.tecnicaDefault() : TecnicaEstampado.NONE);

        BigDecimal precioFijo = request.precioFijo() != null ? request.precioFijo().setScale(2, RoundingMode.HALF_UP) : null;
        BigDecimal costoFijo = request.costoFijo() != null ? request.costoFijo().setScale(2, RoundingMode.HALF_UP) : null;
        producto.setPrecioFijo(precioFijo);
        producto.setCostoFijo(costoFijo);

        if (precioFijo != null) {
            producto.setPrecio(precioFijo.doubleValue());
        }

        if (request.insumoBaseId() != null) {
            InsumoBase insumoBase = insumoBaseRepository.findById(request.insumoBaseId())
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Insumo base asociado no encontrado"));
            producto.setInsumoBase(insumoBase);
            producto.setStock(insumoBase.getStockActual());
        } else {
            producto.setInsumoBase(null);
        }

        // Sincronizar etiquetas legadas mínimas para retrocompatibilidad UI actual
        producto.setPersonalizable(request.tipo() == TipoProducto.FISICO_PERSONALIZADO);
        producto.setBasico(request.tipo() == TipoProducto.FISICO_LISO);
        producto.setDisenoListo(request.tipo() == TipoProducto.DIGITAL_PACK);
        producto.setTaza(request.categoriaComercial() == CategoriaProducto.TAZA);
        producto.setRemera(request.categoriaComercial() == CategoriaProducto.TEXTIL);

        if (producto.getEtiqueta() == null || producto.getEtiqueta().isBlank()) {
            String etiquetaDefault = switch (request.categoriaComercial()) {
                case TAZA -> "Taza";
                case DIGITAL -> "Pack digital";
                default -> "Remera";
            };
            producto.setEtiqueta(etiquetaDefault);
        }

        if (request.publicado() != null) {
            producto.setPublicado(request.publicado());
        }
        producto.setActivo(request.activo() == null || request.activo());
    }

    private Producto buscarProducto(Integer id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Producto no encontrado"));
    }

    private String detectarImagenValida(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xff) == 0x89
                && bytes[1] == 0x50 && bytes[2] == 0x4e && bytes[3] == 0x47
                && bytes[4] == 0x0d && bytes[5] == 0x0a && bytes[6] == 0x1a && bytes[7] == 0x0a) {
            return "image/png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private String extractStorageKey(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        int idx = url.indexOf(PUBLIC_PORTADAS_MARKER);
        return idx >= 0 ? url.substring(idx) : null;
    }

    private ProductoAdminResponse toAdminResponse(Producto p) {
        return new ProductoAdminResponse(
                p.getId(),
                p.getNombre(),
                p.getDescripcion(),
                p.getTipo(),
                p.getCategoriaComercial(),
                p.getTecnicaDefault(),
                p.getPrecioFijo(),
                p.getCostoFijo(),
                p.getImagenPortadaUrl(),
                p.getInsumoBase() != null ? p.getInsumoBase().getId() : null,
                p.isPublicado(),
                p.isActivo()
        );
    }

    private ProductoPublicDto toPublicDto(Producto p) {
        ProductoPublicDto dto = new ProductoPublicDto();
        dto.setId(p.getId());
        dto.setNombre(p.getNombre());
        double precioMinorista = p.getPrecioFijo() != null ? p.getPrecioFijo().doubleValue() : p.getPrecio();
        dto.setPrecio(precioMinorista);
        boolean tieneMayorista = p.getTipo() != TipoProducto.DIGITAL_PACK
                && p.getPrecioMayorista() != null && p.getPrecioMayorista() > 0
                && (precioMinorista <= 0 || p.getPrecioMayorista() < precioMinorista);
        dto.setPrecioMayorista(tieneMayorista ? p.getPrecioMayorista() : null);
        dto.setCantidadMinimaMayorista(tieneMayorista
                ? ((p.getCantidadMinimaMayorista() != null && p.getCantidadMinimaMayorista() >= 1)
                ? p.getCantidadMinimaMayorista()
                : PricingEngineService.DEFAULT_MINIMO_MAYORISTA)
                : null);
        dto.setCategoria(p.getCategoria());
        dto.setEtiqueta(p.getEtiqueta());
        dto.setTalles(p.getTallesDisponibles());
        dto.setPersonalizable(p.isPersonalizable());
        dto.setBasico(p.isBasico());
        dto.setDisenoListo(p.isDisenoListo());
        dto.setRemera(p.isRemera());
        dto.setTaza(p.isTaza());
        dto.setDescripcion(p.getDescripcion());

        int stockActual = p.getInsumoBase() != null ? p.getInsumoBase().getStockActual() : p.getStock();
        dto.setStock(stockActual);
        dto.setFoto(p.getImagenPortadaUrl() != null && !p.getImagenPortadaUrl().isBlank()
                ? p.getImagenPortadaUrl()
                : p.getFoto());
        dto.setFotosPorColor(new HashMap<>(p.getFotosPorColor()));

        dto.setTipo(p.getTipo());
        dto.setCategoriaComercial(p.getCategoriaComercial());
        dto.setTecnicaDefault(p.getTecnicaDefault());
        dto.setPrecioFijo(p.getPrecioFijo());
        dto.setImagenPortadaUrl(p.getImagenPortadaUrl());
        dto.setInsumoBaseId(p.getInsumoBase() != null ? p.getInsumoBase().getId() : null);

        boolean bajoProduccion = p.getTipo() != TipoProducto.DIGITAL_PACK && stockActual <= 0;
        dto.setDisponibleBajoProduccion(bajoProduccion);
        return dto;
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
