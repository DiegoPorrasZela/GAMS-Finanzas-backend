package com.gams.finanzas.dto;

import com.gams.finanzas.entity.auditoria.EstadoRegistro;

import jakarta.validation.constraints.NotNull;

/** Activar o desactivar un registro: { "estado": "ACTIVO" } o { "estado": "INACTIVO" }. */
public record EstadoRequest(

        @NotNull(message = "El estado es obligatorio (ACTIVO o INACTIVO)")
        EstadoRegistro estado) {
}
