package com.analista.mzsublimaciones.Dto;

import com.analista.mzsublimaciones.Model.CategoriaProducto;
import com.analista.mzsublimaciones.Model.TecnicaEstampado;
import com.analista.mzsublimaciones.Model.TipoProducto;

import java.math.BigDecimal;

public record ProductoAdminRequest(
        String nombre,
        String descripcion,
        TipoProducto tipo,
        CategoriaProducto categoriaComercial,
        TecnicaEstampado tecnicaDefault,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        Long insumoBaseId,
        Boolean publicado,
        Boolean activo
) {
}
