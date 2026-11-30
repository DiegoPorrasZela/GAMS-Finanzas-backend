package com.gams.finanzas.service.correo;

/**
 * Cómo se envía un correo (patrón Strategy). Hay dos formas y CorreoConfig elige una al arrancar:
 * - CorreoBrevo: lo envía de verdad con la API de Brevo (producción).
 * - CorreoEnConsola: lo escribe en la consola (local, sin clave de Brevo), para probar sin enviar nada.
 * Quien envía (ej. RecuperacionService) no sabe cuál de las dos está usando.
 */
public interface EnvioCorreo {

    void enviar(Correo correo);
}
