package com.gams.finanzas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.EstadoCivil;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface EstadoCivilRepository extends JpaRepository<EstadoCivil, Long> {

    List<EstadoCivil> findByEstadoOrderByIdAsc(EstadoRegistro estado);
}
