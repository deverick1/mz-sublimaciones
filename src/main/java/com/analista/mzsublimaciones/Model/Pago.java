package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pagos")
@Data
@NoArgsConstructor
@AllArgsConstructor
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

    private String metodo;

    @Column(name = "canal_recepcion", length = 40)
    private String canalRecepcion;

    @Column(name = "referencia_comprobante", length = 120)
    private String referenciaComprobante;

    private LocalDate fecha;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String comprobante;
}
