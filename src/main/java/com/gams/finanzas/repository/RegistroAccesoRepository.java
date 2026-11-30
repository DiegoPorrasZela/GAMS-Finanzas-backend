package com.gams.finanzas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.RegistroAcceso;

public interface RegistroAccesoRepository extends JpaRepository<RegistroAcceso, Long> {

    List<RegistroAcceso> findByUsuarioIdOrderByIdDesc(Long usuarioId);
}
