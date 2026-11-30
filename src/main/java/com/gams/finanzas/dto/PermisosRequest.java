package com.gams.finanzas.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

/** Los permisos que debe tener un rol: { "permisos": ["REPORTES_VER", "PERFIL_PROPIO"] }. */
public record PermisosRequest(

        @NotNull(message = "Indica la lista de permisos (puede estar vacía)")
        List<String> permisos) {
}
