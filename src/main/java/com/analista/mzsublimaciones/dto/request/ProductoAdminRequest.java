package com.analista.mzsublimaciones.dto.request;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;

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
