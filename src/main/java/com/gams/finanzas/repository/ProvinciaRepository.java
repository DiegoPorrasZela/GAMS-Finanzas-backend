package com.gams.finanzas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.Provincia;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface ProvinciaRepository extends JpaRepository<Provincia, Long> {

    List<Provincia> findByDepartamentoIdAndEstadoOrderByNombreAsc(Long departamentoId, EstadoRegistro estado);
}
