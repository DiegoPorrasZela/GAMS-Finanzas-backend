package com.gams.finanzas.dto;

import com.gams.finanzas.service.NombresDeUsuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Cambiar el propio nombre de usuario. */
public record CambioUsuarioRequest(

        @NotBlank(message = "Escribe el nombre de usuario")
        @Pattern(regexp = NombresDeUsuario.PATRON,
                message = "El usuario debe tener de 3 a 50 caracteres: letras, números, punto o guion bajo")
        String nombreUsuario) {
}
