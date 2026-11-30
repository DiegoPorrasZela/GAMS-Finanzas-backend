package com.gams.finanzas.controller;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.gams.finanzas.dto.AceptarPoliticaRequest;
import com.gams.finanzas.dto.EliminarCuentaRequest;
import com.gams.finanzas.dto.MisDatosResponse;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.service.JwtService;
import com.gams.finanzas.service.PrivacidadService;

import jakarta.validation.Valid;

/**
 * Privacidad de la sesión actual. Basta con tener sesión (no se pide un permiso del rol): cualquier persona,
 * sea cual sea su rol, tiene derecho a aceptar la política, ver sus datos y pedir que se eliminen.
 */
@RestController
@RequestMapping("/api/privacidad")
public class PrivacidadController {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final PrivacidadService privacidadService;

    public PrivacidadController(PrivacidadService privacidadService) {
        this.privacidadService = privacidadService;
    }

    /** Devuelve el usuario actualizado (con politicaAceptada en true). */
    @PostMapping("/aceptar")
    public UsuarioResponse aceptar(@Valid @RequestBody AceptarPoliticaRequest datos,
            @AuthenticationPrincipal Jwt token) {
        return privacidadService.aceptarPolitica(JwtService.idUsuario(token), datos.version());
    }

    /** Un JSON con todos sus datos; el encabezado hace que el navegador lo descargue como archivo. */
    @GetMapping("/mis-datos")
    public ResponseEntity<MisDatosResponse> misDatos(@AuthenticationPrincipal Jwt token) {
        String archivo = "gams-mis-datos-" + LocalDate.now(LIMA) + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(archivo).build()
                        .toString())
                .body(privacidadService.misDatos(JwtService.idUsuario(token)));
    }

    @DeleteMapping("/cuenta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarCuenta(@Valid @RequestBody EliminarCuentaRequest datos, @AuthenticationPrincipal Jwt token) {
        privacidadService.eliminarCuenta(JwtService.idUsuario(token), datos.password());
    }
}
