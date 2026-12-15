package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;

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
