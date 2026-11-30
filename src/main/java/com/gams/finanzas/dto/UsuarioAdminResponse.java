package com.gams.finanzas.dto;

import java.time.Instant;

import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.service.PoliticaPrivacidad;

/** Usuario tal como lo ve el administrador: además de sus datos, el estado de su cuenta y su actividad. */
public record UsuarioAdminResponse(
        Long id,
        String nombre,
        String nombreUsuario,
        String email,
        String rol,
        EstadoRegistro estado,
        boolean bloqueado,
        Instant bloqueadoHasta,
        int intentosFallidos,
        Instant ultimoAcceso,
        Instant fechaCreacion,
        // Consentimiento: si aceptó la política vigente y cuándo aceptó la última versión
        boolean politicaAceptada,
        Instant fechaAceptacionPolitica) {

    public static UsuarioAdminResponse desde(Usuario usuario) {
        Instant ahora = Instant.now();
        boolean bloqueado = usuario.estaBloqueado(ahora);
        return new UsuarioAdminResponse(usuario.getId(), usuario.nombreCompleto(), usuario.getNombreUsuario(),
                usuario.getEmail(), usuario.getRol().getNombre(), usuario.getEstado(), bloqueado,
                bloqueado ? usuario.getBloqueadoHasta() : null, usuario.getIntentosFallidos(),
                usuario.getUltimoAcceso(), usuario.getFechaCreacion(),
                usuario.aceptoPolitica(PoliticaPrivacidad.VERSION), usuario.getFechaAceptacionPolitica());
    }
}
