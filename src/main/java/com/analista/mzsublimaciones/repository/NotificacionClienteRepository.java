package com.analista.mzsublimaciones.repository;

import com.analista.mzsublimaciones.model.NotificacionCliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificacionClienteRepository extends JpaRepository<NotificacionCliente, Long> {

    List<NotificacionCliente> findTop20ByUsuarioIdOrderByFechaCreacionDescIdDesc(Long usuarioId);

    long countByUsuarioIdAndLeidaFalse(Long usuarioId);

    Optional<NotificacionCliente> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<NotificacionCliente> findTop1ByUsuarioIdAndPedidoIdOrderByFechaCreacionDescIdDesc(
            Long usuarioId,
            Integer pedidoId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE NotificacionCliente n
            SET n.leida = true, n.fechaLectura = :ahora
            WHERE n.usuario.id = :usuarioId AND n.leida = false
            """)
    int marcarTodasComoLeidas(@Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);
}
