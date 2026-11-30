package com.gams.finanzas.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.dto.PaginaResponse;
import com.gams.finanzas.dto.UsuarioAdminResponse;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.exception.ConflictoException;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.RecursoNoEncontradoException;
import com.gams.finanzas.repository.RolRepository;
import com.gams.finanzas.repository.UsuarioRepository;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;

    public UsuarioService(UsuarioRepository usuarioRepository, RolRepository rolRepository) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
    }

    public static final int TAMANO_MAXIMO = 50;

    /**
     * Para el administrador: una página de cuentas (las más recientes primero), con el estado de cada una, su
     * bloqueo y su último acceso. Busca por nombre, usuario o correo, y filtra por rol y estado.
     */
    @Transactional(readOnly = true)
    public PaginaResponse<UsuarioAdminResponse> buscar(String texto, String rol, EstadoRegistro estado, int pagina,
            int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new DatosInvalidosException("La página empieza en 0 y trae de 1 a " + TAMANO_MAXIMO + " cuentas");
        }
        // Las más recientes primero (y por id si se registraron al mismo tiempo, para que el orden no cambie)
        Sort orden = Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id"));
        return PaginaResponse.desde(
                usuarioRepository.findAll(BusquedaUsuarios.con(texto, rol, estado), PageRequest.of(pagina, tamano, orden)),
                UsuarioAdminResponse::desde);
    }

    /** Desactivar en vez de eliminar: la cuenta y sus datos se conservan, pero no puede entrar. */
    @Transactional
    public UsuarioAdminResponse cambiarEstado(Long id, EstadoRegistro estado, Long idAdministrador) {
        if (id.equals(idAdministrador)) {
            throw new ConflictoException("No puedes desactivar tu propia cuenta");
        }
        Usuario usuario = buscar(id);
        if (estado == EstadoRegistro.ACTIVO) {
            usuario.activar();
        } else {
            usuario.desactivar();
        }
        return UsuarioAdminResponse.desde(usuario);
    }

    /** Su sesión abierta deja de servir (JwtConfig compara el rol del token): así toma el nuevo rol al entrar. */
    @Transactional
    public UsuarioAdminResponse cambiarRol(Long id, String nombreRol, Long idAdministrador) {
        if (id.equals(idAdministrador)) {
            throw new ConflictoException("No puedes cambiar tu propio rol");
        }
        Rol rol = rolRepository.findByNombre(nombreRol)
                .orElseThrow(() -> new DatosInvalidosException("El rol " + nombreRol + " no existe"));
        if (!rol.estaActivo()) {
            throw new ConflictoException("El rol " + nombreRol + " está desactivado");
        }
        Usuario usuario = buscar(id);
        usuario.cambiarRol(rol);
        return UsuarioAdminResponse.desde(usuario);
    }

    /** Quita el bloqueo por intentos fallidos antes de que venza. */
    @Transactional
    public UsuarioAdminResponse desbloquear(Long id) {
        Usuario usuario = buscar(id);
        usuario.desbloquear();
        return UsuarioAdminResponse.desde(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtener(Long id) {
        return UsuarioResponse.desde(buscar(id));
    }

    /**
     * Elimina la cuenta DEFINITIVAMENTE y, por las claves foráneas con ON DELETE CASCADE, todos sus datos.
     * Para el día a día está desactivar; esto es para cuando la persona pide que se borren sus datos.
     */
    @Transactional
    public void eliminar(Long id, Long idAdministrador) {
        if (id.equals(idAdministrador)) {
            throw new ConflictoException("No puedes eliminar tu propia cuenta");
        }
        usuarioRepository.delete(buscar(id));
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario " + id + " no existe"));
    }
}
