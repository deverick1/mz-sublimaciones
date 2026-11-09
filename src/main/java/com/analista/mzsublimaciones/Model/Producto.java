package com.analista.mzsublimaciones.Model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "productos")
@Data
@NoArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false)
    private String nombre;

    @Column(length = 2000)
    private String descripcion;

    @Column(nullable = false)
    private double precio;

    @Column(name = "precio_mayorista")
    private Double precioMayorista;

    @Column(name = "cantidad_minima_mayorista")
    private Integer cantidadMinimaMayorista = 10;

    @Column(nullable = false, columnDefinition = "int default 0")
    private int stock;

    @Column(nullable = false, columnDefinition = "int default 0")
    private int minimo;

    private String unidad = "unid";

    private String categoria = "Sublimación";

    private String proveedor;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean personalizable;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean basico;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean disenoListo;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean remera;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean taza;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean publicado = true;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String foto;

    @OneToMany(mappedBy = "producto", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ProductoVariante> variantes = new ArrayList<>();

    @Column(nullable = false, updatable = false, columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.fechaCreacion == null) {
            this.fechaCreacion = LocalDateTime.now();
        }
    }

    public int getCantidad() {
        return this.stock;
    }

    public void setCantidad(int cantidad) {
        this.stock = cantidad;
    }

    public java.util.Map<String, String> getFotosPorColor() {
        java.util.Map<String, String> map = new java.util.HashMap<>();
        if (variantes != null) {
            for (ProductoVariante v : variantes) {
                if (v.getColor() != null && !v.getColor().isBlank()) {
                    map.put(v.getColor(), v.getFoto() != null ? v.getFoto() : "");
                }
            }
        }
        return map;
    }

    public void agregarVariante(ProductoVariante variante) {
        variantes.add(variante);
        variante.setProducto(this);
    }

    public double getPrecioEfectivo(int cantidad) {
        if (precioMayorista != null && precioMayorista > 0
                && cantidadMinimaMayorista != null && cantidad >= cantidadMinimaMayorista) {
            return precioMayorista;
        }
        return precio;
    }

    public void removerVariante(ProductoVariante variante) {
        variantes.remove(variante);
        variante.setProducto(null);
    }

    public Producto(int id, int stock, String nombre, double precio, String categoria, String descripcion) {
        this(id, stock, nombre, precio, categoria, descripcion, true);
    }

    public Producto(int id, int stock, String nombre, double precio, String categoria, String descripcion, boolean publicado) {
        this.id = id;
        this.stock = stock;
        this.nombre = nombre;
        this.precio = precio;
        this.categoria = categoria;
        this.descripcion = descripcion;
        this.publicado = publicado;
        this.fechaCreacion = LocalDateTime.now();
    }
}
