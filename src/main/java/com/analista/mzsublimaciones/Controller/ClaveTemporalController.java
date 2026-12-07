package com.analista.mzsublimaciones.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ClaveTemporalController {

    @GetMapping("/clave-temporal")
    public String vistaCambioClaveTemporal() {
        return "auth/clave-temporal";
    }
}
