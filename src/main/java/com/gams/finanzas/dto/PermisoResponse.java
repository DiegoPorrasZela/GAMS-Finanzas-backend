package com.gams.finanzas.dto;

import com.gams.finanzas.entity.Permiso;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

public record PermisoResponse(Long id, String nombre, String descripcion, EstadoRegistro estado) {

    public static PermisoResponse desde(Permiso permiso) {
        return new PermisoResponse(permiso.getId(), permiso.getNombre(), permiso.getDescripcion(),
                permiso.getEstado());
    }
}
