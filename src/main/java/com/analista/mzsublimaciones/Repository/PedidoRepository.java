package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {
    List<Pedido> findByClienteId(int clienteId);

    List<Pedido> findByClienteIdAndEstado(int clienteId, String estado);

    List<Pedido> findByClienteIdAndEstadoNot(int clienteId, String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") int id);

    Optional<Pedido> findByCodigo(String codigo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.codigo = :codigo")
    Optional<Pedido> findByCodigoForUpdate(@Param("codigo") String codigo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p order by p.id")
    List<Pedido> findAllForUpdate();

    @Query("select p from Pedido p where p.fechaInicioProduccion <= :limite and p.fotoDiseno is not null")
    List<Pedido> findByFechaInicioProduccionBeforeWithLegacyDesign(@Param("limite") LocalDateTime limite);
}
