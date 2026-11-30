package com.gams.finanzas.dto;

import com.gams.finanzas.service.NombresDeUsuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistroRequest(

        // Nombre completo: lo enviaba la versión anterior del frontend. La actual envía nombres y apellidos.
        @Size(max = 80, message = "El nombre no puede tener más de 80 caracteres")
        String nombre,

        @Size(max = 80, message = "Los nombres no pueden tener más de 80 caracteres")
        String nombres,

        @Size(max = 80, message = "Los apellidos no pueden tener más de 80 caracteres")
        String apellidos,

        // Opcional solo para no romper la versión anterior del frontend: si no llega, se propone uno
        // a partir del correo. El frontend actual siempre lo envía.
        @Pattern(regexp = NombresDeUsuario.PATRON,
                message = "El usuario debe tener de 3 a 50 caracteres: letras, números, punto o guion bajo")
        String nombreUsuario,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no es válido")
        @Size(max = 120, message = "El correo no puede tener más de 120 caracteres")
        String email,

        // BCrypt solo usa los primeros 72 bytes, por eso el máximo
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
        String password,

        // Versión de la política de privacidad que aceptó al marcar la casilla. La versión anterior del frontend
        // no la envía: esas cuentas se crean sin aceptarla y la app se la pide al entrar.
        @Size(max = 10)
        String versionPolitica) {
}
