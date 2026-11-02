package com.analista.mzsublimaciones.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    // Página principal (Landing)
    @GetMapping("/")
    public String inicio() {
        return "tienda/inicio";
    }

    @GetMapping("/catalogo-personalizado")
    public String catalogoPersonalizado() {
        return "tienda/catalogo";
    }

    @GetMapping("/catalogo-general")
    public String catalogoGeneral() {
        return "tienda/catalogo";
    }

    @GetMapping("/tienda")
    public String tienda() {
        return "redirect:/catalogo-personalizado";
    }

    // Carrito de compras (Paso 3)
    @GetMapping("/carrito")
    public String carrito() {
        return "tienda/carrito";
    }

    // Editor online (Paso 2)
    @GetMapping("/editor")
    public String editor() {
        return "tienda/editor-diseno";
    }

    // Panel de administración
    @GetMapping("/admin")
    public String admin() {
        return "admin/panelGestion/panel-gestion";
    }

    // Perfil del cliente
    @GetMapping("/perfil")
    public String perfil() {
        return "tienda/mi-perfil";
    }
}
