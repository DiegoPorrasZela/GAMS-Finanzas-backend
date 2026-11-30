package com.gams.finanzas.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * El código secreto del enlace para recuperar la contraseña.
 * - Se genera con SecureRandom (32 bytes = 256 bits): imposible de adivinar probando.
 * - En la base solo se guarda su huella SHA-256: si alguien leyera la base, no podría usar los enlaces.
 *   (SHA-256 basta aquí, a diferencia de las contraseñas: el código es largo y al azar, no una palabra que se
 *   pueda adivinar con un diccionario.)
 */
public final class TokenRecuperacion {

    private static final SecureRandom AZAR = new SecureRandom();

    /** El código que va en el enlace del correo y la huella que se guarda en la base. */
    public record Generado(String token, String huella) {
    }

    private TokenRecuperacion() {
    }

    public static Generado generar() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        // Base64 "URL safe" sin "=": se puede poner tal cual en un enlace
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new Generado(token, huella(token));
    }

    public static String huella(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // Toda JVM trae SHA-256: no debería pasar nunca
            throw new IllegalStateException("SHA-256 no está disponible", e);
        }
    }
}
