package com.gams.finanzas.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.dto.PermisoResponse;
import com.gams.finanzas.dto.RolResponse;
import com.gams.finanzas.entity.Permiso;
import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.RecursoNoEncontradoException;
import com.gams.finanzas.repository.PermisoRepository;
import com.gams.finanzas.repository.RolRepository;

/**
 * Roles y sus permisos. Los cambios de permisos se aplican cuando los usuarios de ese rol vuelven a iniciar
 * sesión (los permisos viajan dentro del token).
 */
@Service
public class RolService {

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;

    public RolService(RolRepository rolRepository, PermisoRepository permisoRepository) {
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
    }

    @Transactional(readOnly = true)
    public List<RolResponse> listar() {
        return rolRepository.findAllByOrderByIdAsc().stream().map(RolResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public List<PermisoResponse> listarPermisos() {
        return permisoRepository.findAllByOrderByIdAsc().stream().map(PermisoResponse::desde).toList();
    }

    @Transactional
    public RolResponse cambiarPermisos(Long rolId, List<String> nombres) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El rol " + rolId + " no existe"));
        Set<String> pedidos = new HashSet<>(nombres);
        List<Permiso> permisos = permisoRepository.findByNombreIn(pedidos);
        if (permisos.size() != pedidos.size()) {
            pedidos.removeAll(permisos.stream().map(Permiso::getNombre).toList());
            throw new DatosInvalidosException("Estos permisos no existen: " + String.join(", ", pedidos));
        }
        rol.cambiarPermisos(permisos);
        return RolResponse.desde(rol);
    }
}
