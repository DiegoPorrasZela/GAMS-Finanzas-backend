package com.gams.finanzas.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.DatosPersonales;

public interface DatosPersonalesRepository extends JpaRepository<DatosPersonales, Long> {

    Optional<DatosPersonales> findByUsuarioId(Long usuarioId);
}
