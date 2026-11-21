package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.EstadoNotificacionEmail;
import com.analista.mzsublimaciones.Model.NotificacionEmail;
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
