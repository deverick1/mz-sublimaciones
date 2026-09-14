package com.analista.mzsublimaciones;

import com.analista.mzsublimaciones.Model.Insumo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InsumoCategoryTest {

    @Test
    void deberiaGuardarLaCategoriaDelInsumo() {
        Insumo insumo = new Insumo();
        insumo.setCategoria("Sublimación");

        assertEquals("Sublimación", insumo.getCategoria());
    }
}
