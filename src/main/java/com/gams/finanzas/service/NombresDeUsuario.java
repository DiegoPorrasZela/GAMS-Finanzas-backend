package com.gams.finanzas.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Reglas del nombre de usuario (las mismas que la restricción CHECK de la base de datos):
 * minúsculas, números, punto o guion bajo, de 3 a 50 caracteres.
 */
public final class NombresDeUsuario {

    /** Para validar lo que escribe el usuario (acepta mayúsculas: se guardan en minúsculas). */
    public static final String PATRON = "^[A-Za-z0-9._]{3,50}$";

    private static final Pattern NO_PERMITIDOS = Pattern.compile("[^a-z0-9._]");
    private static final Pattern TILDES = Pattern.compile("\\p{M}");
    private static final int LARGO_RAIZ = 45; // deja espacio para un número al final
    private static final String RAIZ_POR_DEFECTO = "usuario";

    private NombresDeUsuario() {
    }

    /** " Diego.Porras " -> "diego.porras" */
    public static String normalizar(String nombreUsuario) {
        return nombreUsuario.trim().toLowerCase(Locale.ROOT);
    }

    /** Un identificador con "@" es un correo; si no, es un nombre de usuario. */
    public static boolean esCorreo(String identificador) {
        return identificador.contains("@");
    }

    /**
     * Propone un nombre de usuario a partir del correo, igual que la migración V9:
     * "José.Ñúñez@x.pe" -> "jose.nunez". Si ya está en uso, agrega un número (jose.nunez2, jose.nunez3...).
     */
    public static String desdeCorreo(String email, Predicate<String> estaEnUso) {
        String local = email.substring(0, Math.max(0, email.indexOf('@'))).toLowerCase(Locale.ROOT);
        String sinTildes = TILDES.matcher(Normalizer.normalize(local, Normalizer.Form.NFD)).replaceAll("");
        String raiz = NO_PERMITIDOS.matcher(sinTildes).replaceAll("");
        if (raiz.length() > LARGO_RAIZ) {
            raiz = raiz.substring(0, LARGO_RAIZ);
        }
        if (raiz.length() < 3) {
            raiz = RAIZ_POR_DEFECTO;
        }

        String candidato = raiz;
        for (int numero = 2; estaEnUso.test(candidato); numero++) {
            candidato = raiz + numero;
        }
        return candidato;
    }
}
