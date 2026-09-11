package com.analista.mzsublimaciones.Repository;

import com.analista.mzsublimaciones.Model.Insumo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InsumoRepository extends JpaRepository<Insumo, Integer> {

    // Para sumar cantidad cuando entra un insumo que ya existe (mismo nombre)
    Optional<Insumo> findByNombreIgnoreCase(String nombre);
}