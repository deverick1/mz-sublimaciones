package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.PedidoItemDiseno;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PedidoItemDisenoRepository extends JpaRepository<PedidoItemDiseno, Integer> {
    List<PedidoItemDiseno> findByFechaExpiracionLessThanEqualAndClaveAlmacenamientoIsNotNull(
            LocalDateTime fecha
    );

    @Query("select d from PedidoItemDiseno d where d.pedidoItem.pedido.id = :pedidoId")
    List<PedidoItemDiseno> findByPedidoId(@Param("pedidoId") int pedidoId);
}
