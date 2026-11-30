package com.gams.finanzas.dto;

import java.util.List;

import com.gams.finanzas.entity.Usuario;

/**
 * Datos públicos de un usuario (sin la contraseña), con los permisos de su rol: el frontend los usa para
 * mostrar solo las pantallas que puede usar (la seguridad real la aplica el backend en cada petición).
 */
public record UsuarioResponse(Long id, String nombre, String nombreUsuario, String email, String rol,
        List<String> permisos) {

    public static UsuarioResponse desde(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNombre(), usuario.getNombreUsuario(),
                usuario.getEmail(), usuario.getRol().getNombre(), usuario.getRol().permisosActivos());
    }
}
