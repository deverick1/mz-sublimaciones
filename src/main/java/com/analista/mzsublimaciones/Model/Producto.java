package com.analista.mzsublimaciones.Model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;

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
    private Integer cantidadMinimaMayorista;

    @Column(nullable = false, columnDefinition = "int default 0")
    private int stock;

    @Column(nullable = false, columnDefinition = "int default 0")
    private int minimo;

    private String unidad = "unid";

    private String categoria = "Sublimación";

    @Column(name = "etiqueta", length = 80)
    private String etiqueta;

    @Column(name = "talles", length = 255)
    private String talles;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoProducto tipo = TipoProducto.FISICO_PERSONALIZADO;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria_comercial", nullable = false, length = 30)
    private CategoriaProducto categoriaComercial = CategoriaProducto.TEXTIL;

    @Enumerated(EnumType.STRING)
    @Column(name = "tecnica_default", nullable = false, length = 30)
    private TecnicaEstampado tecnicaDefault = TecnicaEstampado.SUBLIMACION;

    @Column(name = "precio_fijo", precision = 12, scale = 2)
    private BigDecimal precioFijo;

    @Column(name = "costo_fijo", precision = 12, scale = 2)
    private BigDecimal costoFijo;

    @Column(name = "archivo_digital_key", length = 500)
    private String archivoDigitalKey;

    @Column(name = "archivo_digital_nombre", length = 255)
    private String archivoDigitalNombre;

    @Column(name = "archivo_digital_content_type", length = 120)
    private String archivoDigitalContentType;

    @Column(name = "archivo_digital_tamano_bytes")
    private Long archivoDigitalTamanoBytes;

    @Column(name = "imagen_portada_url", length = 500)
    private String imagenPortadaUrl;

    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "insumo_base_id")
    private InsumoBase insumoBase;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean activo = true;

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

    public List<String> getTallesDisponibles() {
        if (talles == null || talles.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(talles.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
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
        double precioLista = (precioFijo != null && precioFijo.compareTo(BigDecimal.ZERO) > 0)
                ? precioFijo.doubleValue()
                : precio;
        if (tipo != TipoProducto.DIGITAL_PACK
                && precioMayorista != null && precioMayorista > 0
                && precioMayorista < precioLista
                && cantidadMinimaMayorista != null && cantidadMinimaMayorista >= 1
                && cantidad >= cantidadMinimaMayorista) {
            return precioMayorista;
        }
        return precioLista;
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
