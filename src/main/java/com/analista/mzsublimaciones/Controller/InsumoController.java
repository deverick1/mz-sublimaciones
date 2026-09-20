package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Insumo;
import com.analista.mzsublimaciones.Repository.InsumoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/insumos")
@CrossOrigin(origins = "*")
public class InsumoController {

    @Autowired
    private InsumoRepository insumoRepository;

    // Listar todos los insumos
    @GetMapping
    public List<Insumo> listarInsumos() {
        return insumoRepository.findAll();
    }

    // Obtener un insumo por ID
    @GetMapping("/{id}")
    public Optional<Insumo> obtenerInsumo(@PathVariable Integer id) {
        return insumoRepository.findById(id);
    }

    // Agregar insumo. Si ya existe uno con el mismo nombre, suma la cantidad
    // en vez de crear un duplicado (mismo comportamiento que tenía el panel).
    @PostMapping
    public Insumo guardarInsumo(@RequestBody Insumo insumo) {
        Optional<Insumo> existenteOpt = insumoRepository.findByNombreIgnoreCase(insumo.getNombre());

        if (existenteOpt.isPresent()) {
            Insumo existente = existenteOpt.get();
            existente.setCantidad(existente.getCantidad() + insumo.getCantidad());
            if (insumo.getPrecio() > 0) existente.setPrecio(insumo.getPrecio());
            if (insumo.getMinimo() > 0) existente.setMinimo(insumo.getMinimo());
            if (insumo.getCosto() != null) existente.setCosto(insumo.getCosto());
            if (insumo.getPorcentajeGanancia() != null) existente.setPorcentajeGanancia(insumo.getPorcentajeGanancia());
            if (insumo.getProveedor() != null && !insumo.getProveedor().isBlank()) {
                existente.setProveedor(insumo.getProveedor());
            }
            if (insumo.getUnidad() != null && !insumo.getUnidad().isBlank()) {
                existente.setUnidad(insumo.getUnidad());
            }
            if (insumo.getCategoria() != null && !insumo.getCategoria().isBlank()) {
                existente.setCategoria(insumo.getCategoria());
            }
            return insumoRepository.save(existente);
        }

        return insumoRepository.save(insumo);
    }

    // Actualizar un insumo
    @PutMapping("/{id}")
    public Insumo actualizarInsumo(@PathVariable Integer id, @RequestBody Insumo insumoActualizado) {
        Insumo insumo = insumoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Insumo no encontrado"));

        insumo.setNombre(insumoActualizado.getNombre());
        insumo.setCantidad(insumoActualizado.getCantidad());
        insumo.setMinimo(insumoActualizado.getMinimo());
        insumo.setUnidad(insumoActualizado.getUnidad());
        insumo.setCategoria(insumoActualizado.getCategoria() != null && !insumoActualizado.getCategoria().isBlank()
                ? insumoActualizado.getCategoria() : insumo.getCategoria());
        insumo.setPrecio(insumoActualizado.getPrecio());
        insumo.setCosto(insumoActualizado.getCosto());
        insumo.setPorcentajeGanancia(insumoActualizado.getPorcentajeGanancia());
        insumo.setProveedor(insumoActualizado.getProveedor());

        return insumoRepository.save(insumo);
    }

    // Eliminar un insumo
    @DeleteMapping("/{id}")
    public String eliminarInsumo(@PathVariable Integer id) {
        Insumo insumo = insumoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Insumo no encontrado"));

        insumoRepository.delete(insumo);
        return "Insumo eliminado correctamente";
    }
}