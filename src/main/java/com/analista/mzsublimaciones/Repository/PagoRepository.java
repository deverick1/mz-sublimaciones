package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.Pago;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PagoRepository extends JpaRepository<Pago, Integer> {

    List<Pago> findByClienteId(int clienteId);

    List<Pago> findByPedidoId(int pedidoId);

    boolean existsByMpPaymentId(String mpPaymentId);
}
