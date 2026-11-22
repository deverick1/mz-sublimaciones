package com.analista.mzsublimaciones.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "configuracion_pago")
public class ConfiguracionPago {

    @Id
    private Long id;

    @Column(nullable = false, length = 140)
    private String titular;

    @Column(nullable = false, length = 100)
    private String alias;

    @Column(nullable = false, length = 40)
    private String cbu;

    @Column(nullable = false, length = 120)
    private String banco;

    @Column(name = "whatsapp_comprobante", nullable = false, length = 30)
    private String whatsappComprobante;

    @Column(name = "instrucciones_extra", length = 400)
    private String instruccionesExtra;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitular() {
        return titular;
    }

    public void setTitular(String titular) {
        this.titular = titular;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public String getCbu() {
        return cbu;
    }

    public void setCbu(String cbu) {
        this.cbu = cbu;
    }

    public String getBanco() {
        return banco;
    }

    public void setBanco(String banco) {
        this.banco = banco;
    }

    public String getWhatsappComprobante() {
        return whatsappComprobante;
    }

    public void setWhatsappComprobante(String whatsappComprobante) {
        this.whatsappComprobante = whatsappComprobante;
    }

    public String getInstruccionesExtra() {
        return instruccionesExtra;
    }

    public void setInstruccionesExtra(String instruccionesExtra) {
        this.instruccionesExtra = instruccionesExtra;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(LocalDateTime actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
