package com.gams.finanzas.config;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.repository.UsuarioRepository;
import com.gams.finanzas.service.JwtService;
import com.gams.finanzas.service.RegistroActividad;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/** Firma (encoder) y verificación (decoder) de los tokens JWT con una clave secreta HMAC-SHA256. */
@Configuration
public class JwtConfig {

    @Bean
    SecretKey claveJwt(@Value("${app.jwt.secreto}") String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRETO debe tener al menos 32 caracteres");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey claveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveJwt));
    }

    /**
     * Rechaza tokens con firma inválida, vencidos, emitidos por otra aplicación, de una cuenta eliminada o
     * desactivada, o cuyo rol cambió o se desactivó (sin esto, ese token seguiría sirviendo hasta vencer).
     * Si todo está en orden, anota que el usuario usó la app hoy (una vez por día).
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey claveJwt, UsuarioRepository usuarioRepository,
            RegistroActividad registroActividad) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(claveJwt).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> cuentaActiva = token -> {
            Long id = JwtService.idUsuario(token);
            Optional<UsuarioRepository.EstadoSesion> sesion = usuarioRepository.buscarEstadoSesion(id);
            if (sesion.isEmpty()) {
                return rechazar("La cuenta de este token ya no existe");
            }
            if (sesion.get().getEstado() != EstadoRegistro.ACTIVO
                    || sesion.get().getEstadoRol() != EstadoRegistro.ACTIVO) {
                return rechazar("La cuenta o el rol de este token fue desactivado");
            }
            // Si el administrador le cambió el rol, el token tiene los permisos del rol anterior
            if (!sesion.get().getRol().equals(token.getClaimAsString("rol"))) {
                return rechazar("El rol de la cuenta cambió: hay que volver a iniciar sesión");
            }
            // La contraseña cambió después de emitir este token: esa sesión se cerró
            Instant validasDesde = sesion.get().getSesionesValidasDesde();
            if (validasDesde != null && token.getIssuedAt() != null && token.getIssuedAt().isBefore(validasDesde)) {
                return rechazar("La contraseña de la cuenta cambió: hay que volver a iniciar sesión");
            }
            // Tokens de antes de los permisos: hay que volver a iniciar sesión (una sola vez)
            if (!token.hasClaim(JwtService.CLAIM_PERMISOS)) {
                return rechazar("El token es de una versión anterior: hay que volver a iniciar sesión");
            }
            registroActividad.registrar(id);
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(JwtService.EMISOR), cuentaActiva));
        return decoder;
    }

    private static OAuth2TokenValidatorResult rechazar(String motivo) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", motivo, null));
    }
}
