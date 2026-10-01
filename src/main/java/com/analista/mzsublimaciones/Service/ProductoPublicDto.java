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
    private String categoria;
    private String descripcion;
    private Integer stock;
    private String foto;
}
