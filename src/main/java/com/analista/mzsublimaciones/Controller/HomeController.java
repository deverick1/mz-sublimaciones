package com.analista.mzsublimaciones.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.analista.mzsublimaciones.Repository.InsumoRepository;

@Controller
public class HomeController {

    private final InsumoRepository insumoRepository;

    public HomeController(InsumoRepository insumoRepository) {
        this.insumoRepository = insumoRepository;
    }

    @GetMapping({"/", "/home", "/invitado"})
    public String inicio() {
        return "home/invitado";
    }

    @GetMapping("/catalogo")
    public String catalogo(Model model) {
        model.addAttribute("insumos", insumoRepository.findAll());
        return "catalogo";
    }

    @GetMapping({"/panel", "/dashboard"})
    public String panel() {
        return "productos/dashboard";
    }
}