package com.gams.finanzas.dto;

import java.util.List;

import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.service.PoliticaPrivacidad;

/**
 * Datos públicos de un usuario (sin la contraseña), con los permisos de su rol: el frontend los usa para
 * mostrar solo las pantallas que puede usar (la seguridad real la aplica el backend en cada petición).
 * politicaAceptada: si es false, el frontend le pide aceptar la política de privacidad antes de seguir.
 */
public record UsuarioResponse(Long id, String nombre, String nombreUsuario, String email, String rol,
        List<String> permisos, boolean politicaAceptada) {

    public static UsuarioResponse desde(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.nombreCompleto(), usuario.getNombreUsuario(),
                usuario.getEmail(), usuario.getRol().getNombre(), usuario.getRol().permisosActivos(),
                usuario.aceptoPolitica(PoliticaPrivacidad.VERSION));
    }
}
