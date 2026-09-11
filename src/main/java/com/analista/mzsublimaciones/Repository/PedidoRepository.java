package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {
    List<Pedido> findByClienteId(int clienteId);
}