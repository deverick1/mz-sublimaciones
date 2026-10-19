package com.analista.mzsublimaciones.Model;



import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "insumos")
@Data
@NoArgsConstructor
public class Insumo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String nombre;

    private int cantidad;

    private int minimo;

    private String unidad;

    private String categoria = "Papelería";

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean personalizable;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean basico;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean disenoListo;

    private double precio;

    private String proveedor;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String foto;

    public Insumo(int id, String nombre, int cantidad, int minimo, String unidad, String categoria, double precio, String proveedor) {
        this.id = id;
        this.nombre = nombre;
        this.cantidad = cantidad;
        this.minimo = minimo;
        this.unidad = unidad;
        this.categoria = categoria != null && !categoria.isBlank() ? categoria : "Papelería";
        this.precio = precio;
        this.proveedor = proveedor;
    }

    public Insumo(int id, String nombre, int cantidad, int minimo, String unidad, double precio, String proveedor) {
        this(id, nombre, cantidad, minimo, unidad, "Papelería", precio, proveedor);
    }
}