package com.gams.finanzas.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {

    /**
     * Una página de cuentas con los filtros del administrador (ver BusquedaUsuarios). EntityGraph: trae el rol y
     * los datos personales en la misma consulta (si no, serían 2 consultas más por cada cuenta de la página).
     */
    @Override
    @EntityGraph(attributePaths = { "rol", "datosPersonales" })
    Page<Usuario> findAll(Specification<Usuario> filtros, Pageable pagina);

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    boolean existsByNombreUsuario(String nombreUsuario);

    /** Busca por la huella del enlace de recuperación (el enlace mismo nunca se guarda). */
    Optional<Usuario> findByTokenRecuperacion(String huella);

    /** Lo que se revisa en cada petición con sesión: el estado de la cuenta, su rol y el estado del rol. */
    interface EstadoSesion {
        EstadoRegistro getEstado();

        String getRol();

        EstadoRegistro getEstadoRol();

        Instant getSesionesValidasDesde();
    }

    /** Consulta liviana (se hace en cada petición con sesión). Vacío si la cuenta no existe. */
    @Query("SELECT u.estado AS estado, r.nombre AS rol, r.estado AS estadoRol,"
            + " u.sesionesValidasDesde AS sesionesValidasDesde FROM Usuario u JOIN u.rol r WHERE u.id = :id")
    Optional<EstadoSesion> buscarEstadoSesion(@Param("id") Long id);
}
