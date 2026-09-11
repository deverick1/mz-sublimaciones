package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Pago;
import com.analista.mzsublimaciones.Repository.PagoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/pagos")
@CrossOrigin(origins = "*")
public class PagoController {

    @Autowired
    private PagoRepository pagoRepository;

    // Listar todos los pagos
    @GetMapping
    public List<Pago> listarPagos() {
        return pagoRepository.findAll();
    }

    // Obtener un pago por ID
    @GetMapping("/{id}")
    public Optional<Pago> obtenerPago(@PathVariable Integer id) {
        return pagoRepository.findById(id);
    }

    // Crear un pago
    @PostMapping
    public Pago guardarPago(@RequestBody Pago pago) {
        return pagoRepository.save(pago);
    }

    // Actualizar un pago
    @PutMapping("/{id}")
    public Pago actualizarPago(
            @PathVariable Integer id,
            @RequestBody Pago pagoActualizado) {

        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Pago no encontrado"));

        // Acá agregaremos los campos cuando revisemos Pago.java

        return pagoRepository.save(pago);
    }

    // Eliminar un pago
    @DeleteMapping("/{id}")
    public String eliminarPago(@PathVariable Integer id) {

        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Pago no encontrado"));

        pagoRepository.delete(pago);

        return "Pago eliminado correctamente";
    }
}