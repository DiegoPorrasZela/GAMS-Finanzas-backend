package com.gams.finanzas.entity.auditoria;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import jakarta.persistence.PrePersist;

/**
 * Antes de guardar un registro nuevo, anota quién lo registró: el nombre de usuario de la sesión (viene en el
 * token). Si no hay sesión (datos iniciales al arrancar, registro de una cuenta) queda 'sistema', salvo que
 * el código ya haya indicado otro valor.
 */
public class AuditoriaListener {

    @PrePersist
    void antesDeInsertar(Auditable registro) {
        if (registro.getUsuarioRegistro() == null) {
            registro.registradoPor(usuarioDeLaSesion());
        }
    }

    static String usuarioDeLaSesion() {
        Authentication sesion = SecurityContextHolder.getContext().getAuthentication();
        if (sesion != null && sesion.getPrincipal() instanceof Jwt token) {
            String usuario = token.getClaimAsString("usuario");
            // Los tokens anteriores a la fase del nombre de usuario no lo traen: se anota el id de la cuenta
            return usuario != null ? usuario : "id:" + token.getSubject();
        }
        return Auditable.SISTEMA;
    }
}
