package com.gams.finanzas.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.Distrito;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface DistritoRepository extends JpaRepository<Distrito, Long> {

    List<Distrito> findByProvinciaIdAndEstadoOrderByNombreAsc(Long provinciaId, EstadoRegistro estado);

    /** El distrito con su provincia y departamento en la misma consulta (para mostrar la ubicación completa). */
    @EntityGraph(attributePaths = { "provincia", "provincia.departamento" })
    Optional<Distrito> findWithUbicacionById(Long id);
}
