package com.gams.finanzas.dto;

import java.util.List;

import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

/** Rol con los permisos que tiene asignados. */
public record RolResponse(Long id, String nombre, String descripcion, EstadoRegistro estado, List<String> permisos) {

    public static RolResponse desde(Rol rol) {
        return new RolResponse(rol.getId(), rol.getNombre(), rol.getDescripcion(), rol.getEstado(),
                rol.permisosAsignados().stream().sorted().toList());
    }
}
