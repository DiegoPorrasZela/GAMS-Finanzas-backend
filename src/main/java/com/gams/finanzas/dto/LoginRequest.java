package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Inicio de sesión con el nombre de usuario. También se acepta el correo, en "usuario" o en "email":
 * "email" es el campo que enviaba la versión anterior del frontend, y se mantiene para no romperla.
 */
public record LoginRequest(

        String usuario,

        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        String password) {

    /** Lo que escribió para identificarse (usuario o correo), o null si no envió ninguno. */
    public String identificador() {
        String valor = usuario != null && !usuario.isBlank() ? usuario : email;
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
