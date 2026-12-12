package com.analista.mzsublimaciones.dto.request;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistrarPagoRequest {

    private Integer pedidoId;
    private Integer clienteId;
    private PedidoRef pedido;
    private ClienteRef cliente;
    private Double monto;
    private String metodo;
    private String tipoPago;
    private String canalRecepcion;
    private String canal;
    private String referenciaComprobante;
    private String referencia;
    private String nroComprobante;
    private LocalDate fecha;
    private String comprobante;

    public Integer obtenerPedidoId() {
        if (pedidoId != null) {
            return pedidoId;
        }
        if (pedido != null) {
            return pedido.getId();
        }
        return null;
    }

    public Integer obtenerClienteId() {
        if (clienteId != null) {
            return clienteId;
        }
        if (cliente != null) {
            return cliente.getId();
        }
        return null;
    }

    public String obtenerMetodo() {
        if (metodo != null && !metodo.isBlank()) {
            return metodo.trim();
        }
        if (tipoPago != null && !tipoPago.isBlank()) {
            return tipoPago.trim();
        }
        return null;
    }

    public String obtenerCanal() {
        if (canalRecepcion != null && !canalRecepcion.isBlank()) {
            return canalRecepcion.trim();
        }
        if (canal != null && !canal.isBlank()) {
            return canal.trim();
        }
        return "Taller";
    }

    public String obtenerReferencia() {
        if (referenciaComprobante != null && !referenciaComprobante.isBlank()) {
            return referenciaComprobante.trim();
        }
        if (referencia != null && !referencia.isBlank()) {
            return referencia.trim();
        }
        if (nroComprobante != null && !nroComprobante.isBlank()) {
            return nroComprobante.trim();
        }
        return null;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PedidoRef {
        private Integer id;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClienteRef {
        private Integer id;
    }
}
