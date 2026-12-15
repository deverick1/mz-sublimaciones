package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.PedidoItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoItemRepository extends JpaRepository<PedidoItem, Integer> {

    List<PedidoItem> findByPedidoClienteIdOrderByIdDesc(int clienteId);
}
