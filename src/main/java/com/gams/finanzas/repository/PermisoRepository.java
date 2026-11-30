package com.gams.finanzas.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gams.finanzas.entity.Permiso;

public interface PermisoRepository extends JpaRepository<Permiso, Long> {

    List<Permiso> findAllByOrderByIdAsc();

    List<Permiso> findByNombreIn(Collection<String> nombres);
}
