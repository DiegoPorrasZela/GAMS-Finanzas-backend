package com.gams.finanzas.exception;

/**
 * Se responde con 403: la cuenta existe y la contraseña es correcta, pero el administrador la desactivó.
 * (Solo se informa después de comprobar la contraseña, para no revelarlo a cualquiera.)
 */
public class CuentaInactivaException extends RuntimeException {

    public CuentaInactivaException() {
        super("Tu cuenta está desactivada. Comunícate con el administrador para reactivarla.");
    }

    public CuentaInactivaException(String mensaje) {
        super(mensaje);
    }
}
