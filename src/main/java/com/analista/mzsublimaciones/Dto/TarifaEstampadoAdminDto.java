package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;

import java.math.BigDecimal;

public record TarifaEstampadoAdminDto(
        Long id,
        TecnicaEstampado tecnica,
        CategoriaProducto categoriaProducto,
        String nombreEstampa,
        String medidaCm,
        Integer entranPorMetro,
        BigDecimal costoInsumoTotal,
        BigDecimal precioTramo1,
        BigDecimal precioTramo2,
        BigDecimal precioTramo3,
        boolean activo
) {
    public TarifaEstampadoAdminDto(
            Long id,
            TecnicaEstampado tecnica,
            String nombreEstampa,
            String medidaCm,
            Integer entranPorMetro,
            BigDecimal costoInsumoTotal,
            BigDecimal precioTramo1,
            BigDecimal precioTramo2,
            BigDecimal precioTramo3,
            boolean activo
    ) {
        this(id, tecnica, CategoriaProducto.TEXTIL, nombreEstampa, medidaCm, entranPorMetro,
                costoInsumoTotal, precioTramo1, precioTramo2, precioTramo3, activo);
    }
}
