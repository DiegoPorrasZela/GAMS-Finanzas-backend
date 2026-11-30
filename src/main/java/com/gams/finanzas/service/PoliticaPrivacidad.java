package com.gams.finanzas.service;

/**
 * Versión vigente de la política de privacidad. El texto está en el frontend (página /privacidad), que envía la
 * versión que la persona leyó: si no coincide con esta, se le pide revisarla de nuevo.
 * Al cambiar la política se sube la versión aquí y en el frontend: así todas las cuentas la aceptan otra vez.
 */
public final class PoliticaPrivacidad {

    public static final String VERSION = "1.0";

    private PoliticaPrivacidad() {
    }

    public static boolean esVigente(String version) {
        return VERSION.equals(version);
    }
}
