package com.gams.finanzas.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.OpcionResponse;
import com.gams.finanzas.service.PerfilService;

/** Listas para llenar el perfil: sexo, estado civil y ubicación (departamento → provincia → distrito). */
@RestController
@RequestMapping("/api")
public class CatalogoController {

    private final PerfilService perfilService;

    public CatalogoController(PerfilService perfilService) {
        this.perfilService = perfilService;
    }

    @GetMapping("/catalogos/sexos")
    public List<OpcionResponse> sexos() {
        return perfilService.sexos();
    }

    @GetMapping("/catalogos/estados-civiles")
    public List<OpcionResponse> estadosCiviles() {
        return perfilService.estadosCiviles();
    }

    @GetMapping("/ubigeo/departamentos")
    public List<OpcionResponse> departamentos() {
        return perfilService.departamentos();
    }

    @GetMapping("/ubigeo/departamentos/{id}/provincias")
    public List<OpcionResponse> provincias(@PathVariable Long id) {
        return perfilService.provincias(id);
    }

    @GetMapping("/ubigeo/provincias/{id}/distritos")
    public List<OpcionResponse> distritos(@PathVariable Long id) {
        return perfilService.distritos(id);
    }
}
