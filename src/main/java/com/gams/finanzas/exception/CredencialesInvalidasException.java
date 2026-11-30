package com.gams.finanzas.exception;

/** Se responde con 401. El mensaje es el mismo si falla el usuario o la contraseña, para no revelar cuál existe. */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException() {
        super("Usuario o contraseña incorrectos");
    }
}
