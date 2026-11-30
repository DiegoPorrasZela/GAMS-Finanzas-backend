package com.gams.finanzas.service.correo;

import org.springframework.web.util.HtmlUtils;

/** Los textos de los correos que envía la app. */
public final class PlantillasCorreo {

    private PlantillasCorreo() {
    }

    /**
     * Correo con el enlace para elegir una contraseña nueva. Incluye el nombre de usuario, porque quien olvidó
     * la contraseña muchas veces tampoco recuerda con qué usuario entraba.
     * Los datos que escribió la persona (su nombre) se escapan: un nombre como "<b>Ana" no debe volverse HTML.
     */
    public static Correo recuperacion(String email, String nombre, String nombreUsuario, String enlace,
            long minutos) {
        String asunto = "Recupera tu contraseña de GAMS Finanzas";
        String texto = """
                Hola, %s:

                Recibimos un pedido para cambiar la contraseña de tu cuenta de GAMS Finanzas (usuario: %s).
                Para elegir una nueva, abre este enlace. Sirve una sola vez y vence en %d minutos:

                %s

                Si no fuiste tú, ignora este correo: tu contraseña no cambia.

                GAMS Finanzas
                """.formatted(nombre, nombreUsuario, minutos, enlace);
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:480px;margin:0 auto;color:#111827">
                  <h1 style="font-size:20px;margin:0 0 16px"><span style="color:#16a34a">GAMS</span> Finanzas</h1>
                  <p>Hola, %s:</p>
                  <p>Recibimos un pedido para cambiar la contraseña de tu cuenta
                     (usuario: <strong>%s</strong>). Para elegir una nueva, usa este botón:</p>
                  <p style="margin:24px 0">
                    <a href="%s" style="background:#16a34a;color:#ffffff;padding:12px 20px;border-radius:6px;
                       text-decoration:none;font-weight:bold;display:inline-block">Elegir una contraseña nueva</a>
                  </p>
                  <p style="font-size:13px;color:#4b5563">El enlace sirve una sola vez y vence en %d minutos.
                     Si el botón no funciona, copia esta dirección en tu navegador:<br>
                     <span style="word-break:break-all">%s</span></p>
                  <p style="font-size:13px;color:#4b5563">Si no fuiste tú, ignora este correo: tu contraseña no cambia.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(nombre), HtmlUtils.htmlEscape(nombreUsuario),
                HtmlUtils.htmlEscape(enlace), minutos, HtmlUtils.htmlEscape(enlace));
        return new Correo(email, nombre, asunto, html, texto);
    }
}
