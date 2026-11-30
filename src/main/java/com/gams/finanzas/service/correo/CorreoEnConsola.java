package com.gams.finanzas.service.correo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Para desarrollo (sin clave de Brevo): no envía nada, escribe el correo en la consola.
 * Así se puede probar "Olvidé mi contraseña" en local copiando el enlace del registro del servidor.
 */
public class CorreoEnConsola implements EnvioCorreo {

    private static final Logger log = LoggerFactory.getLogger(CorreoEnConsola.class);

    @Override
    public void enviar(Correo correo) {
        log.warn("""

                ===== Correo NO enviado (falta BREVO_API_KEY): así se vería =====
                Para: {}
                Asunto: {}

                {}
                =================================================================""",
                correo.para(), correo.asunto(), correo.texto());
    }
}
