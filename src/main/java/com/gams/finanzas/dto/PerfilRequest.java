package com.gams.finanzas.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

/** Editar "Mi perfil". Solo los nombres son obligatorios; lo demás es opcional (null = sin indicar). */
public record PerfilRequest(

        @NotBlank(message = "Escribe tus nombres")
        @Size(max = 80, message = "Los nombres no pueden tener más de 80 caracteres")
        String nombres,

        @Size(max = 80, message = "Los apellidos no pueden tener más de 80 caracteres")
        String apellidos,

        Long sexoId,

        Long estadoCivilId,

        Long distritoId,

        @Past(message = "La fecha de nacimiento tiene que ser pasada")
        LocalDate fechaNacimiento) {
}
