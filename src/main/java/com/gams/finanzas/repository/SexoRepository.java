package com.gams.finanzas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.Sexo;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface SexoRepository extends JpaRepository<Sexo, Long> {

    List<Sexo> findByEstadoOrderByIdAsc(EstadoRegistro estado);
}
