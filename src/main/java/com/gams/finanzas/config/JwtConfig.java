package com.gams.finanzas.config;

import java.nio.charset.StandardCharsets;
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
     * Rechaza tokens con firma inválida, vencidos, emitidos por otra aplicación, o de una cuenta eliminada o
     * desactivada (sin esto, ese token seguiría sirviendo hasta vencer). Si la cuenta está activa, anota que
     * el usuario usó la app hoy (una vez por día).
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey claveJwt, UsuarioRepository usuarioRepository,
            RegistroActividad registroActividad) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(claveJwt).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> cuentaActiva = token -> {
            Long id = JwtService.idUsuario(token);
            Optional<EstadoRegistro> estado = usuarioRepository.buscarEstado(id);
            if (estado.isEmpty()) {
                return rechazar("La cuenta de este token ya no existe");
            }
            if (estado.get() != EstadoRegistro.ACTIVO) {
                return rechazar("La cuenta de este token fue desactivada");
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
