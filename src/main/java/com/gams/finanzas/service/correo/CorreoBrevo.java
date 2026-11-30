package com.gams.finanzas.service.correo;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Envía el correo con la API transaccional de Brevo (POST https://api.brevo.com/v3/smtp/email).
 * Se usa la API por HTTPS y no SMTP porque el plan gratis de Render bloquea los puertos de SMTP.
 */
public class CorreoBrevo implements EnvioCorreo {

    private static final Logger log = LoggerFactory.getLogger(CorreoBrevo.class);

    private final RestClient cliente;
    private final String remitente;
    private final String nombreRemitente;

    public CorreoBrevo(String apiKey, String remitente, String nombreRemitente) {
        this.cliente = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3")
                .defaultHeader("api-key", apiKey)
                .build();
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
    }

    @Override
    public void enviar(Correo correo) {
        Map<String, Object> cuerpo = Map.of(
                "sender", Map.of("name", nombreRemitente, "email", remitente),
                "to", List.of(Map.of("email", correo.para(), "name", correo.nombre())),
                "subject", correo.asunto(),
                "htmlContent", correo.html(),
                "textContent", correo.texto());
        try {
            cliente.post().uri("/smtp/email").contentType(MediaType.APPLICATION_JSON).body(cuerpo).retrieve()
                    .toBodilessEntity();
            log.info("Correo \"{}\" enviado con Brevo", correo.asunto());
        } catch (RestClientResponseException e) {
            // Ej. 401 (clave equivocada o IP no autorizada en Brevo) o 400 (remitente sin verificar).
            // No se registra el contenido del correo: lleva el enlace secreto.
            log.error("Brevo rechazó el correo \"{}\": {} {}", correo.asunto(), e.getStatusCode(),
                    e.getResponseBodyAsString());
        } catch (RuntimeException e) {
            log.error("No se pudo conectar con Brevo para enviar \"{}\": {}", correo.asunto(), e.getMessage());
        }
    }
}
