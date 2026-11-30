package com.gams.finanzas.exception;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Se responde con 423 (Locked): la cuenta está bloqueada por intentos fallidos hasta cierta hora. */
public class CuentaBloqueadaException extends RuntimeException {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private CuentaBloqueadaException(String mensaje) {
        super(mensaje);
    }

    /** La cuenta ya estaba bloqueada cuando intentó entrar. */
    public static CuentaBloqueadaException yaBloqueada(Instant hasta) {
        return new CuentaBloqueadaException("Tu cuenta está bloqueada por varios intentos fallidos. Podrás entrar"
                + " de nuevo a las " + HORA.format(hasta) + ", o pide al administrador que la desbloquee.");
    }

    /** Este intento fallido fue el que la bloqueó. */
    public static CuentaBloqueadaException recienBloqueada(Instant hasta) {
        return new CuentaBloqueadaException("Usuario o contraseña incorrectos. Por seguridad, la cuenta quedó"
                + " bloqueada hasta las " + HORA.format(hasta) + ".");
    }
}
