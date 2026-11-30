package com.gams.finanzas.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuario(String nombreUsuario);

    /** Solo el estado (consulta liviana: se hace en cada petición con sesión). Vacío si la cuenta no existe. */
    @Query("SELECT u.estado FROM Usuario u WHERE u.id = :id")
    Optional<EstadoRegistro> buscarEstado(@Param("id") Long id);
}
