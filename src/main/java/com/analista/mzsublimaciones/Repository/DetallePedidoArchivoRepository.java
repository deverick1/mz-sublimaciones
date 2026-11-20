package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.DetallePedidoArchivo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DetallePedidoArchivoRepository extends JpaRepository<DetallePedidoArchivo, Long> {

    List<DetallePedidoArchivo> findByPedidoItemId(int pedidoItemId);
}
