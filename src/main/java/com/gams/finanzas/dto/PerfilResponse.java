package com.gams.finanzas.dto;

import java.time.LocalDate;

import com.gams.finanzas.entity.DatosPersonales;
import com.gams.finanzas.entity.Distrito;
import com.gams.finanzas.entity.Usuario;

/** "Mi perfil": la cuenta y los datos personales. La ubicación trae el distrito, su provincia y departamento. */
public record PerfilResponse(
        String nombreUsuario,
        String email,
        String rol,
        String nombres,
        String apellidos,
        OpcionResponse sexo,
        OpcionResponse estadoCivil,
        OpcionResponse departamento,
        OpcionResponse provincia,
        OpcionResponse distrito,
        LocalDate fechaNacimiento) {

    public static PerfilResponse desde(Usuario usuario, DatosPersonales datos, Distrito distrito) {
        return new PerfilResponse(usuario.getNombreUsuario(), usuario.getEmail(), usuario.getRol().getNombre(),
                datos.getNombres(), datos.getApellidos(),
                datos.getSexo() == null ? null
                        : new OpcionResponse(datos.getSexo().getId(), datos.getSexo().getDescripcion()),
                datos.getEstadoCivil() == null ? null
                        : new OpcionResponse(datos.getEstadoCivil().getId(), datos.getEstadoCivil().getDescripcion()),
                distrito == null ? null : new OpcionResponse(distrito.getProvincia().getDepartamento().getId(),
                        distrito.getProvincia().getDepartamento().getNombre()),
                distrito == null ? null
                        : new OpcionResponse(distrito.getProvincia().getId(), distrito.getProvincia().getNombre()),
                distrito == null ? null : new OpcionResponse(distrito.getId(), distrito.getNombre()),
                datos.getFechaNacimiento());
    }
}
