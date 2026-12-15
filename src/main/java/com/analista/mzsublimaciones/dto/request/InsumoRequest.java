package com.analista.mzsublimaciones.dto.request;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InsumoRequest {

    private String nombre;
    private Integer cantidad;
    private Integer minimo;
    private String unidad;
    private String categoria;
    private String etiqueta;
    private java.util.List<String> talles;
    private Boolean personalizable;
    private Boolean basico;
    private Boolean disenoListo;
    private Boolean remera;
    private Boolean taza;

    private Double precio;
    private Double precioMayorista;
    private Integer cantidadMinimaMayorista;
    private Boolean limpiarPrecioMayorista;
    private String proveedor;
    private String foto;
    private Boolean publicarEnTienda;
    private Map<String, String> fotosPorColor;
}
