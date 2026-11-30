package com.gams.finanzas.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.AuthResponse;
import com.gams.finanzas.dto.CambioPasswordRequest;
import com.gams.finanzas.dto.CambioUsuarioRequest;
import com.gams.finanzas.dto.PerfilRequest;
import com.gams.finanzas.dto.PerfilResponse;
import com.gams.finanzas.service.JwtService;
import com.gams.finanzas.service.PerfilService;

import jakarta.validation.Valid;

/** "Mi perfil" de la sesión actual. Requiere el permiso PERFIL_PROPIO (SecurityConfig). */
@RestController
@RequestMapping("/api/perfil")
public class PerfilController {

    private final PerfilService perfilService;

    public PerfilController(PerfilService perfilService) {
        this.perfilService = perfilService;
    }

    @GetMapping
    public PerfilResponse obtener(@AuthenticationPrincipal Jwt token) {
        return perfilService.obtener(JwtService.idUsuario(token));
    }

    @PutMapping
    public PerfilResponse actualizar(@Valid @RequestBody PerfilRequest datos, @AuthenticationPrincipal Jwt token) {
        return perfilService.actualizar(JwtService.idUsuario(token), datos);
    }

    /** Devuelve una sesión nueva (el token lleva el nombre de usuario). */
    @PutMapping("/usuario")
    public AuthResponse cambiarNombreUsuario(@Valid @RequestBody CambioUsuarioRequest datos,
            @AuthenticationPrincipal Jwt token) {
        return perfilService.cambiarNombreUsuario(JwtService.idUsuario(token), datos.nombreUsuario());
    }

    /** Cierra las sesiones de otros equipos y devuelve una sesión nueva para este. */
    @PutMapping("/password")
    public AuthResponse cambiarPassword(@Valid @RequestBody CambioPasswordRequest datos,
            @AuthenticationPrincipal Jwt token) {
        return perfilService.cambiarPassword(JwtService.idUsuario(token), datos.actual(), datos.nueva());
    }
}
