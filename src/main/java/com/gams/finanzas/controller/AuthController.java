package com.gams.finanzas.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.AuthResponse;
import com.gams.finanzas.dto.LoginRequest;
import com.gams.finanzas.dto.RecuperarRequest;
import com.gams.finanzas.dto.RegistroRequest;
import com.gams.finanzas.dto.RestablecerRequest;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.service.AuthService;
import com.gams.finanzas.service.JwtService;
import com.gams.finanzas.service.RecuperacionService;
import com.gams.finanzas.service.UsuarioService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UsuarioService usuarioService;
    private final RecuperacionService recuperacionService;

    public AuthController(AuthService authService, UsuarioService usuarioService,
            RecuperacionService recuperacionService) {
        this.authService = authService;
        this.usuarioService = usuarioService;
        this.recuperacionService = recuperacionService;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registrar(@Valid @RequestBody RegistroRequest datos, HttpServletRequest peticion) {
        return authService.registrar(datos, peticion.getRemoteAddr());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest datos, HttpServletRequest peticion) {
        return authService.login(datos, peticion.getRemoteAddr());
    }

    /**
     * "¿Olvidaste tu contraseña?": si la cuenta existe, le llega un enlace por correo. Responde lo mismo
     * (204) exista o no, para no revelar quién tiene cuenta.
     */
    @PostMapping("/recuperar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recuperar(@Valid @RequestBody RecuperarRequest datos, HttpServletRequest peticion) {
        recuperacionService.solicitar(datos.usuario(), peticion.getRemoteAddr());
    }

    /** Elige la contraseña nueva con el enlace del correo (un solo uso, 30 minutos). */
    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecer(@Valid @RequestBody RestablecerRequest datos, HttpServletRequest peticion) {
        recuperacionService.restablecer(datos.token(), datos.password(), peticion.getRemoteAddr());
    }

    /** Datos del usuario de la sesión actual (sirve para comprobar que el token sigue siendo válido). */
    @GetMapping("/yo")
    public UsuarioResponse yo(@AuthenticationPrincipal Jwt token) {
        return usuarioService.obtener(JwtService.idUsuario(token));
    }
}
