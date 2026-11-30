package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cambiar la propia contraseña: se pide la actual para confirmar que es la misma persona. */
public record CambioPasswordRequest(

        @NotBlank(message = "Escribe tu contraseña actual")
        String actual,

        @NotBlank(message = "Escribe la contraseña nueva")
        @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
        String nueva) {
}
