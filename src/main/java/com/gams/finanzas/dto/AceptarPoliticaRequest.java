package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Aceptar la política de privacidad: la versión que la persona leyó. */
public record AceptarPoliticaRequest(

        @NotBlank(message = "Indica la versión de la política que aceptas")
        @Size(max = 10)
        String version) {
}
