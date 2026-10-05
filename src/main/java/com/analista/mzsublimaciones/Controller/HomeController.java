package com.analista.mzsublimaciones.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    // Página principal / tienda
    @GetMapping("/")
    public String inicio() {
        return "productos/dashboard";
    }
}