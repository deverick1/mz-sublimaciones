package com.analista.mzsublimaciones.dto.response;

import com.analista.mzsublimaciones.model.CategoriaProducto;
import com.analista.mzsublimaciones.model.TecnicaEstampado;
import com.analista.mzsublimaciones.model.TipoProducto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductoPublicDto {

    private Integer id;
    private String nombre;
    private Double precio;
    private Double precioMayorista;
    private Integer cantidadMinimaMayorista;
    private String categoria;
    private String etiqueta;
    private java.util.List<String> talles;
    private Boolean personalizable;
    private Boolean basico;
    private Boolean disenoListo;
    private Boolean remera;
    private Boolean taza;

    private String descripcion;
    private Integer stock;
    private String foto;
    private java.util.Map<String, String> fotosPorColor;

    // Campos v3.1 (nunca exponen costoFijo ni archivoDigitalKey)
    private TipoProducto tipo;
    private CategoriaProducto categoriaComercial;
    private TecnicaEstampado tecnicaDefault;
    private BigDecimal precioFijo;
    private String imagenPortadaUrl;
    private Long insumoBaseId;
    private Boolean disponibleBajoProduccion;
}
