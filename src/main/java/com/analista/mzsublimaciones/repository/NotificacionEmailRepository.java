package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.model.NotificacionEmail;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacionEmailRepository extends JpaRepository<NotificacionEmail, Long> {

    @EntityGraph(attributePaths = "pedido")
    List<NotificacionEmail> findByPedidoIdOrderByFechaCreacionDesc(Integer pedidoId);

    @EntityGraph(attributePaths = "pedido")
    List<NotificacionEmail> findByEstadoOrderByFechaCreacionDesc(EstadoNotificacionEmail estado);

    @EntityGraph(attributePaths = "pedido")
    List<NotificacionEmail> findByEstadoAndPedidoIdOrderByFechaCreacionDesc(
            EstadoNotificacionEmail estado,
            Integer pedidoId
    );

    @EntityGraph(attributePaths = "pedido")
    List<NotificacionEmail> findAllByOrderByFechaCreacionDesc();

    long countByEstado(EstadoNotificacionEmail estado);
}
