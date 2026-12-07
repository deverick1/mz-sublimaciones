package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;

public record TarifaPublicaDto(
        Long id,
        TecnicaEstampado tecnica,
        CategoriaProducto categoriaProducto,
        String nombreEstampa,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3
) {
    public TarifaPublicaDto(
            Long id,
            TecnicaEstampado tecnica,
            String nombreEstampa,
            String medidaCm,
            Integer entranPorMetro,
            BigDecimal precioTramo1,
            BigDecimal precioTramo2,
            BigDecimal precioTramo3
    ) {
        this(id, tecnica, CategoriaProducto.TEXTIL, nombreEstampa, medidaCm, entranPorMetro,
                precioTramo1, precioTramo2, precioTramo3);
    }
}
