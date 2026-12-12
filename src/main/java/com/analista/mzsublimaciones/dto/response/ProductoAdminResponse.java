package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;

import java.math.BigDecimal;

public record ProductoAdminResponse(
        Integer id,
        String nombre,
        String descripcion,
        TipoProducto tipo,
        CategoriaProducto categoriaComercial,
        TecnicaEstampado tecnicaDefault,
        BigDecimal precioFijo,
        BigDecimal costoFijo,
        String imagenPortadaUrl,
        Long insumoBaseId,
        boolean publicado,
        boolean activo
) {
}
