package com.analista.mzsublimaciones.Controller;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.analista.mzsublimaciones.Model.producto;
import com.analista.mzsublimaciones.Repository.ProductoRepository;

@RestController
@RequestMapping("/productos")
public class ProductoController {

    private final ProductoRepository productoRepository;

    public ProductoController(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @GetMapping
    public String listarProductos(Model model) {
        model.addAttribute("productos", productoRepository.findAll());
        return "productos/listado"; // Nombre de la vista Thymeleaf
    }

    @GetMapping("/nuevo")
    public String formularioNuevo(Model model) {
        model.addAttribute("productos", new producto());
        return "productos/formulario"; // Nombre de la vista Thymeleaf
    }

    @GetMapping("/guardar")
    public String guardarProducto(@ModelAttribute producto producto) {
        productoRepository.save(producto);
        return "redirect:/productos"; // Nombre de la vista Thymeleaf
    }

    @GetMapping("/editar/{id}")
    public String mostrarFormularioEditar(@PathVariable int id, Model model) {
        producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + id));

        model.addAttribute("producto", producto);
        return "productos/formulario";
    }

    @GetMapping("/eliminar/{id}")
    public String eliminarProducto(@PathVariable int id) {
        productoRepository.deleteById(id);
        return "redirect:/productos";
    }

    @GetMapping("/detalle/{id}")
    public String mostrarDetalleProducto(@PathVariable int id, Model model) {
        producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + id));

        model.addAttribute("producto", producto);
        return "productos/detalle";
    }
}
