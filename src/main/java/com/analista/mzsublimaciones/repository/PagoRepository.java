package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.Pago;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PagoRepository extends JpaRepository<Pago, Integer> {

    List<Pago> findByClienteId(int clienteId);

    List<Pago> findByPedidoId(int pedidoId);

    boolean existsByMpPaymentId(String mpPaymentId);
}
