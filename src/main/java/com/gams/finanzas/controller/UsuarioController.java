package com.gams.finanzas.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.CambioRolRequest;
import com.gams.finanzas.dto.EstadoRequest;
import com.gams.finanzas.dto.PaginaResponse;
import com.gams.finanzas.dto.UsuarioAdminResponse;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.service.JwtService;
import com.gams.finanzas.service.UsuarioService;

import jakarta.validation.Valid;

/** Gestión de usuarios. Requiere el permiso USUARIOS_GESTIONAR (regla definida en SecurityConfig). */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /**
     * Una página de cuentas: ?texto=lucia&rol=USUARIO&estado=ACTIVO&pagina=0&tamano=10 (todo opcional).
     * El texto busca en el nombre, el usuario y el correo, sin importar mayúsculas ni tildes.
     */
    @GetMapping
    public PaginaResponse<UsuarioAdminResponse> buscar(@RequestParam(required = false) String texto,
            @RequestParam(required = false) String rol, @RequestParam(required = false) EstadoRegistro estado,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "10") int tamano) {
        return usuarioService.buscar(texto, rol, estado, pagina, tamano);
    }

    /** Desactivar o reactivar una cuenta: { "estado": "INACTIVO" } (no la propia). */
    @PutMapping("/{id}/estado")
    public UsuarioAdminResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest datos,
            @AuthenticationPrincipal Jwt token) {
        return usuarioService.cambiarEstado(id, datos.estado(), JwtService.idUsuario(token));
    }

    /** Cambiar el rol de una cuenta: { "rol": "ANALISTA" } (no el propio). Su sesión abierta se cierra. */
    @PutMapping("/{id}/rol")
    public UsuarioAdminResponse cambiarRol(@PathVariable Long id, @Valid @RequestBody CambioRolRequest datos,
            @AuthenticationPrincipal Jwt token) {
        return usuarioService.cambiarRol(id, datos.rol(), JwtService.idUsuario(token));
    }

    /** Quitar el bloqueo por intentos fallidos antes de que venza. */
    @PostMapping("/{id}/desbloquear")
    public UsuarioAdminResponse desbloquear(@PathVariable Long id) {
        return usuarioService.desbloquear(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id, @AuthenticationPrincipal Jwt token) {
        usuarioService.eliminar(id, JwtService.idUsuario(token));
    }
}
