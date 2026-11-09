package com.analista.mzsublimaciones.Service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
    private Boolean personalizable;
    private Boolean basico;
    private Boolean disenoListo;
    private Boolean remera;
    private Boolean taza;

    private String descripcion;
    private Integer stock;
    private String foto;
    private java.util.Map<String, String> fotosPorColor;
}
