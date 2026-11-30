package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Contraseña nueva elegida con el enlace que llegó por correo. */
public record RestablecerRequest(

        @NotBlank(message = "Falta el código del enlace: ábrelo de nuevo desde el correo")
        @Size(max = 100, message = "El enlace no es válido")
        String token,

        // BCrypt solo usa los primeros 72 bytes, por eso el máximo
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
        String password) {
}
