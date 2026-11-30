package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "¿Olvidaste tu contraseña?": el nombre de usuario o el correo de la cuenta. */
public record RecuperarRequest(

        @NotBlank(message = "Escribe tu usuario o tu correo")
        @Size(max = 120, message = "El usuario o correo no puede tener más de 120 caracteres")
        String usuario) {
}
