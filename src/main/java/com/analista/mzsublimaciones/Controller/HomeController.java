package com.analista.mzsublimaciones.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    // Página principal / tienda
    @GetMapping("/")
    public String inicio() {
        return "productos/Index";
    }

    // Panel de administración
    @GetMapping("/admin")
    public String admin() {
        return "productos/dashboard";
    }

    // Perfil del cliente
    @GetMapping("/perfil")
    public String perfil() {
        return "productos/perfil";
    }
}