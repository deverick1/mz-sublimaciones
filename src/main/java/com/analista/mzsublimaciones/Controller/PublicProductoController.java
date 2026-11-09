package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Producto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;
import com.analista.mzsublimaciones.Service.ProductoPublicDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PublicProductoController {

    private final ProductoRepository productoRepository;

    public PublicProductoController(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @GetMapping("/publico/productos")
    public List<ProductoPublicDto> listarProductosPublicos() {
        return productoRepository.findByPublicadoTrueAndStockGreaterThan(0)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private ProductoPublicDto toDto(Producto productoPublico) {
        ProductoPublicDto dto = new ProductoPublicDto();
        dto.setId(productoPublico.getId());
        dto.setNombre(productoPublico.getNombre());
        dto.setPrecio(productoPublico.getPrecio());
        dto.setPrecioMayorista(productoPublico.getPrecioMayorista());
        dto.setCantidadMinimaMayorista(productoPublico.getCantidadMinimaMayorista() != null ? productoPublico.getCantidadMinimaMayorista() : 10);
        dto.setCategoria(productoPublico.getCategoria());
        dto.setPersonalizable(productoPublico.isPersonalizable());
        dto.setBasico(productoPublico.isBasico());
        dto.setDisenoListo(productoPublico.isDisenoListo());
        dto.setRemera(productoPublico.isRemera());
        dto.setTaza(productoPublico.isTaza());
        dto.setDescripcion(productoPublico.getDescripcion());
        dto.setStock(productoPublico.getStock());
        dto.setFoto(productoPublico.getFoto());
        dto.setFotosPorColor(new java.util.HashMap<>(productoPublico.getFotosPorColor()));
        return dto;
    }
}
