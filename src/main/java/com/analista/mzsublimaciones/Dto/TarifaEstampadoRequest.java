package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;

public record TarifaEstampadoRequest(
        TecnicaEstampado tecnica,
        CategoriaProducto categoriaProducto,
        String nombreEstampa,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal costoInsumoTotal,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3,
        Boolean activo
) {
    public TarifaEstampadoRequest(
            TecnicaEstampado tecnica,
            String nombreEstampa,
            String medidaCm,
            Integer entranPorMetro,
            BigDecimal costoInsumoTotal,
            BigDecimal precioTramo1,
            BigDecimal precioTramo2,
            BigDecimal precioTramo3,
            Boolean activo
    ) {
        this(tecnica, null, nombreEstampa, medidaCm, entranPorMetro, costoInsumoTotal,
                precioTramo1, precioTramo2, precioTramo3, activo);
    }
}
