package com.gams.finanzas.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.gams.finanzas.service.correo.CorreoBrevo;
import com.gams.finanzas.service.correo.CorreoEnConsola;
import com.gams.finanzas.service.correo.EnvioCorreo;

/** Elige cómo se envían los correos: con Brevo si hay clave (BREVO_API_KEY); si no, en la consola. */
@Configuration
public class CorreoConfig {

    private static final Logger log = LoggerFactory.getLogger(CorreoConfig.class);

    @Bean
    EnvioCorreo envioCorreo(@Value("${app.correo.brevo-api-key}") String apiKey,
            @Value("${app.correo.remitente}") String remitente,
            @Value("${app.correo.remitente-nombre}") String nombreRemitente) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Sin BREVO_API_KEY: los correos no se envían, se escriben en la consola");
            return new CorreoEnConsola();
        }
        log.info("Los correos se envían con Brevo desde {}", remitente);
        return new CorreoBrevo(apiKey.trim(), remitente, nombreRemitente);
    }
}
