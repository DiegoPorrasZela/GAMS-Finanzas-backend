package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Eliminar la propia cuenta: se pide la contraseña para confirmar que es la persona dueña. */
public record EliminarCuentaRequest(

        @NotBlank(message = "Escribe tu contraseña para confirmar")
        @Size(max = 72)
        String password) {
}
