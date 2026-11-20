package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pagos")
@Data
@NoArgsConstructor
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(optional = true)
    @JoinColumn(name = "cliente_id", nullable = true)
    private Cliente cliente;

    @ManyToOne(optional = true)
    @JoinColumn(name = "pedido_id", nullable = true)
    private Pedido pedido;

    private double monto;

    @Column(name = "monto_decimal", precision = 12, scale = 2)
    private BigDecimal montoDecimal;

    private String metodo;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_pago", length = 30)
    private TipoPago tipoPago;

    @Column(name = "canal_recepcion", length = 40)
    private String canalRecepcion;

    @Column(name = "referencia_comprobante", length = 120)
    private String referenciaComprobante;

    @Column(name = "mp_payment_id", unique = true, length = 120)
    private String mpPaymentId;

    @Column(name = "registrado_por_id")
    private Long registradoPorId;

    private LocalDate fecha;

    @Column(name = "fecha_hora")
    private LocalDateTime fechaHora;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String comprobante;

    public Pago(
            int id,
            Cliente cliente,
            Pedido pedido,
            double monto,
            String metodo,
            String canalRecepcion,
            String referenciaComprobante,
            LocalDate fecha,
            String comprobante
    ) {
        this.id = id;
        this.cliente = cliente;
        this.pedido = pedido;
        this.monto = monto;
        this.montoDecimal = BigDecimal.valueOf(monto).setScale(2, RoundingMode.HALF_UP);
        this.metodo = metodo;
        this.canalRecepcion = canalRecepcion;
        this.referenciaComprobante = referenciaComprobante;
        this.fecha = fecha;
        this.fechaHora = fecha != null ? fecha.atStartOfDay() : LocalDateTime.now();
        this.comprobante = comprobante;
    }

    @PrePersist
    protected void onCreate() {
        if (this.fechaHora == null) {
            this.fechaHora = LocalDateTime.now();
        }
        if (this.fecha == null) {
            this.fecha = this.fechaHora.toLocalDate();
        }
    }
}
