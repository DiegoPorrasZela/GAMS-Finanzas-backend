package com.gams.finanzas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.Departamento;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface DepartamentoRepository extends JpaRepository<Departamento, Long> {

    List<Departamento> findByEstadoOrderByNombreAsc(EstadoRegistro estado);
}
