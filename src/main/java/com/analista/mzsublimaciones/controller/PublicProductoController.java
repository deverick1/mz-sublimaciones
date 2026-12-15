package com.analista.mzsublimaciones.controller;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TipoProducto;
import com.analista.mzsublimaciones.service.CatalogoProductoService;
import com.analista.mzsublimaciones.dto.response.ProductoPublicDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PublicProductoController {

    private final CatalogoProductoService catalogoProductoService;

    public PublicProductoController(CatalogoProductoService catalogoProductoService) {
        this.catalogoProductoService = catalogoProductoService;
    }

    @GetMapping("/publico/productos")
    public List<ProductoPublicDto> listarProductosPublicos(
            @RequestParam(name = "categoria", required = false) CategoriaProducto categoria,
            @RequestParam(name = "tipo", required = false) TipoProducto tipo
    ) {
        return catalogoProductoService.listarCatalogoPublico(categoria, tipo);
    }
}
