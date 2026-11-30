package com.gams.finanzas.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.PermisoResponse;
import com.gams.finanzas.dto.PermisosRequest;
import com.gams.finanzas.dto.RolResponse;
import com.gams.finanzas.service.RolService;

import jakarta.validation.Valid;

/** Roles y permisos. Quién puede usar cada ruta está definido en SecurityConfig. */
@RestController
@RequestMapping("/api")
public class RolController {

    private final RolService rolService;

    public RolController(RolService rolService) {
        this.rolService = rolService;
    }

    @GetMapping("/roles")
    public List<RolResponse> listar() {
        return rolService.listar();
    }

    @GetMapping("/permisos")
    public List<PermisoResponse> listarPermisos() {
        return rolService.listarPermisos();
    }

    /** Deja exactamente estos permisos en el rol (aplican al volver a iniciar sesión). */
    @PutMapping("/roles/{id}/permisos")
    public RolResponse cambiarPermisos(@PathVariable Long id, @Valid @RequestBody PermisosRequest datos) {
        return rolService.cambiarPermisos(id, datos.permisos());
    }
}
