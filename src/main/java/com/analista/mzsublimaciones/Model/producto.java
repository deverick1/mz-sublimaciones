package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Entity
@Table(name = "productos")
@Data
@NoArgsConstructor
public class producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;
    private int stock;
    private String nombre;
    private double precio;
    private String categoria;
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

    private String descripcion;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String foto;

    @jakarta.persistence.ElementCollection(fetch = jakarta.persistence.FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "producto_fotos_variantes", joinColumns = @jakarta.persistence.JoinColumn(name = "producto_id"))
    @jakarta.persistence.MapKeyColumn(name = "color")
    @jakarta.persistence.Column(name = "foto", columnDefinition = "LONGTEXT")
    private java.util.Map<String, String> fotosPorColor = new java.util.HashMap<>();

    @Column(nullable = false)
    private boolean publicado = true;

    @Column(nullable = false, updatable = false, columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.fechaCreacion == null) {
            this.fechaCreacion = LocalDateTime.now();
        }
    }

    public producto(int id, int stock, String nombre, double precio, String categoria, String descripcion) {
        this(id, stock, nombre, precio, categoria, descripcion, true);
    }

    public producto(int id, int stock, String nombre, double precio, String categoria, String descripcion, boolean publicado) {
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
