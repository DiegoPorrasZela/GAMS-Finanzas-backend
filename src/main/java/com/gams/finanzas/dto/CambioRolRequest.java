package com.gams.finanzas.dto;

import jakarta.validation.constraints.NotBlank;

/** Cambiar el rol de una cuenta: { "rol": "ANALISTA" }. */
public record CambioRolRequest(

        @NotBlank(message = "Indica el rol")
        String rol) {
}
