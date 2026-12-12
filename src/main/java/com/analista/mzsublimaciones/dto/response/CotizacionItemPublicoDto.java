package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;

import java.math.BigDecimal;

public record CotizacionItemPublicoDto(
        Integer productoId,
        String nombreProducto,
        TipoProducto tipoProducto,
        CategoriaProducto categoriaComercial,
        TecnicaEstampado tecnicaAplicada,
        Long tarifaEstampadoId,
        String nombreEstampa,
        String medidaCm,
        Long insumoBaseId,
        String talle,
        String color,
        int cantidad,
        boolean acumulaSublimacion,
        boolean requiereDosCaras,
        BigDecimal precioListaUnitario,
        BigDecimal precioUnitarioAplicado,
        BigDecimal ahorroLinea,
        BigDecimal subtotal,
        boolean disponibleBajoProduccion,
        boolean mayoristaAplicado,
        Integer cantidadMinimaMayorista,
        int cantidadAcumuladaProducto,
        int faltanParaMayorista,
        BigDecimal precioMayoristaBase
) {
    public CotizacionItemPublicoDto(
            Integer productoId,
            String nombreProducto,
            TipoProducto tipoProducto,
            CategoriaProducto categoriaComercial,
            TecnicaEstampado tecnicaAplicada,
            Long tarifaEstampadoId,
            String nombreEstampa,
            String medidaCm,
            Long insumoBaseId,
            String talle,
            String color,
            int cantidad,
            boolean acumulaSublimacion,
            boolean requiereDosCaras,
            BigDecimal precioListaUnitario,
            BigDecimal precioUnitarioAplicado,
            BigDecimal ahorroLinea,
            BigDecimal subtotal,
            boolean disponibleBajoProduccion
    ) {
        this(
                productoId,
                nombreProducto,
                tipoProducto,
                categoriaComercial,
                tecnicaAplicada,
                tarifaEstampadoId,
                nombreEstampa,
                medidaCm,
                insumoBaseId,
                talle,
                color,
                cantidad,
                acumulaSublimacion,
                requiereDosCaras,
                precioListaUnitario,
                precioUnitarioAplicado,
                ahorroLinea,
                subtotal,
                disponibleBajoProduccion,
                ahorroLinea != null && ahorroLinea.compareTo(BigDecimal.ZERO) > 0,
                null,
                cantidad,
                0,
                null
        );
    }
}
