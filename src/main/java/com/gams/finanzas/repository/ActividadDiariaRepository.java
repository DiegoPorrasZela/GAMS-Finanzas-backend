package com.gams.finanzas.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.entity.ActividadDiaria;

public interface ActividadDiariaRepository extends JpaRepository<ActividadDiaria, Long> {

    List<ActividadDiaria> findByUsuarioIdOrderByFechaAsc(Long usuarioId);

    /** Anota que el usuario usó la app ese día. Si ya estaba anotado, no hace nada (no falla). */
    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO actividad_diaria (usuario_id, fecha, usuario_registro)
            VALUES (:usuarioId, :fecha, 'sistema')
            ON CONFLICT ON CONSTRAINT uq_actividad_usuario_fecha DO NOTHING
            """, nativeQuery = true)
    void registrarDia(@Param("usuarioId") Long usuarioId, @Param("fecha") LocalDate fecha);
}
