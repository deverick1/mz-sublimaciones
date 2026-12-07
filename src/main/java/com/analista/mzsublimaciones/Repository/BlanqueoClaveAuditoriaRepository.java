package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.BlanqueoClaveAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlanqueoClaveAuditoriaRepository extends JpaRepository<BlanqueoClaveAuditoria, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE BlanqueoClaveAuditoria a SET a.cliente = null WHERE a.cliente.id = :usuarioId")
    void desvincularCliente(@Param("usuarioId") Long usuarioId);
}
