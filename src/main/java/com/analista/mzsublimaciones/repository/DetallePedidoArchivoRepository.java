package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.DetallePedidoArchivo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DetallePedidoArchivoRepository extends JpaRepository<DetallePedidoArchivo, Long> {

    List<DetallePedidoArchivo> findByPedidoItemId(int pedidoItemId);
}
