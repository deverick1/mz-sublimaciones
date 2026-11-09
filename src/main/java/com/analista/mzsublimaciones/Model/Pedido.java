package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.OneToMany;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pedidos")
@Data
@NoArgsConstructor
public class Pedido {

    public static final String FINANCIERO_PENDIENTE = "Pendiente de pago";
    public static final String FINANCIERO_SENIADO = "Señado";
    public static final String FINANCIERO_PAGADO = "Pagado";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    // Opcional: si el cliente se borra, el pedido queda sin cliente en vez de romperse.
    @ManyToOne(optional = true)
    @JoinColumn(name = "cliente_id", nullable = true)
    private Cliente cliente;

    // Vínculo al catálogo de productos vendibles (Insumo), para pedidos
    // que parten de un producto/diseño ya existente en el catálogo.
    // Opcional porque el pedido puede ser un diseño 100% personalizado sin
    // producto de catálogo asociado (queda solo en "detalle" + "fotoDiseno").
    @ManyToOne(optional = true)
    @JoinColumn(name = "producto_id", nullable = true)
    private Producto producto;

    // Texto libre para la personalización (ej: "foto mascota", "logo empresa")
    private String detalle;

    private int cantidad;

    private LocalDate fechaEntrega;

    private double monto;

    @Column(name = "saldo_restante")
    private Double saldoRestante;

    @Column(name = "estado_financiero", length = 40)
    private String estadoFinanciero;

    // pendiente | produccion | terminado | entregado
    private String estado;

    private LocalDateTime fechaInicioProduccion;

    private boolean pagado;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String fotoDiseno;

    private String emailContacto;

    private String formaEntrega;

    private String direccionEntrega;

    @Column(length = 2000)
    private String notas;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PedidoItem> items = new ArrayList<>();

    public Pedido(int id, Cliente cliente, Producto producto, String detalle, int cantidad,
                  LocalDate fechaEntrega, double monto, String estado, boolean pagado,
                  String fotoDiseno) {
        this.id = id;
        this.cliente = cliente;
        this.producto = producto;
        this.detalle = detalle;
        this.cantidad = cantidad;
        this.fechaEntrega = fechaEntrega;
        this.monto = monto;
        this.estado = estado;
        this.pagado = pagado;
        this.fotoDiseno = fotoDiseno;
    }
    @Column(name = "mercado_pago_order_id", unique = true, length = 100)
    private String mercadoPagoOrderId;

    public double getSaldoRestante() {
        if (saldoRestante == null) {
            return pagado ? 0.0 : monto;
        }
        return saldoRestante;
    }

    public String getEstadoFinanciero() {
        if (estadoFinanciero == null || estadoFinanciero.isBlank()) {
            if (pagado || (Double.compare(getSaldoRestante(), 0.0) <= 0 && monto > 0)) {
                return FINANCIERO_PAGADO;
            }
            if (Double.compare(getSaldoRestante(), monto) < 0 && getSaldoRestante() > 0) {
                return FINANCIERO_SENIADO;
            }
            return FINANCIERO_PENDIENTE;
        }
        return estadoFinanciero;
    }

    public boolean isHabilitadoParaProduccion() {
        return pagado
                || FINANCIERO_SENIADO.equalsIgnoreCase(getEstadoFinanciero())
                || FINANCIERO_PAGADO.equalsIgnoreCase(getEstadoFinanciero());
    }
}