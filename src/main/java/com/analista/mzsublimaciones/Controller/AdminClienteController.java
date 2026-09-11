package com.analista.mzsublimaciones.Controller;

import com.analista.mzsublimaciones.Model.Cliente;
import com.analista.mzsublimaciones.Repository.ClienteRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/admin/clientes")
public class AdminClienteController {

    private final ClienteRepository clienteRepository;

    public AdminClienteController(ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    // ==============================
    // LISTAR CLIENTES
    // ==============================
    @GetMapping
    public String listarClientes(Model model) {

        model.addAttribute(
                "clientes",
                clienteRepository.findAll()
        );

        return "admin/clientes/listado";
    }

    // ==============================
    // FORMULARIO NUEVO CLIENTE
    // ==============================
    @GetMapping("/nuevo")
    public String formularioNuevo(Model model) {

        model.addAttribute(
                "cliente",
                new Cliente()
        );

        return "admin/clientes/formulario";
    }

    // ==============================
    // GUARDAR CLIENTE
    // ==============================
    @PostMapping("/guardar")
    public String guardarCliente(
            @ModelAttribute Cliente cliente) {

        clienteRepository.save(cliente);

        return "redirect:/admin/clientes";
    }

    // ==============================
    // FORMULARIO EDITAR
    // ==============================
    @GetMapping("/editar/{id}")
    public String formularioEditar(
            @PathVariable Integer id,
            Model model) {

        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Cliente no encontrado: " + id
                        )
                );

        model.addAttribute(
                "cliente",
                cliente
        );

        return "admin/clientes/formulario";
    }

    // ==============================
    // ELIMINAR CLIENTE
    // ==============================
    @GetMapping("/eliminar/{id}")
    public String eliminarCliente(
            @PathVariable Integer id) {

        clienteRepository.deleteById(id);

        return "redirect:/admin/clientes";
    }

    // ==============================
    // DETALLE DEL CLIENTE
    // ==============================
    @GetMapping("/detalle/{id}")
    public String detalleCliente(
            @PathVariable Integer id,
            Model model) {

        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Cliente no encontrado: " + id
                        )
                );

        model.addAttribute(
                "cliente",
                cliente
        );

        return "admin/clientes/detalle";
    }
}