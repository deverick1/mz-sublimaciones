package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.PedidoItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoItemRepository extends JpaRepository<PedidoItem, Integer> {

    List<PedidoItem> findByPedidoClienteIdOrderByIdDesc(int clienteId);
}
