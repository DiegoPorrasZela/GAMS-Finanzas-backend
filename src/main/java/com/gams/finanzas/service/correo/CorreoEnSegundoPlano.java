package com.gams.finanzas.service.correo;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import jakarta.annotation.PreDestroy;

/**
 * Envía los correos sin hacer esperar a quien hizo la petición (Brevo puede tardar).
 * Si hay una transacción en curso, el correo sale recién cuando se confirma: así no se avisa de un cambio
 * (ej. "tu contraseña cambió") que al final no se guardó.
 */
@Component
public class CorreoEnSegundoPlano {

    private final EnvioCorreo envioCorreo;
    // Hilos virtuales (Java 21): esperar a Brevo no ocupa un hilo del servidor
    private final ExecutorService enviador = Executors.newVirtualThreadPerTaskExecutor();

    public CorreoEnSegundoPlano(EnvioCorreo envioCorreo) {
        this.envioCorreo = envioCorreo;
    }

    public void enviar(Correo correo) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviador.execute(() -> envioCorreo.enviar(correo));
                }
            });
        } else {
            enviador.execute(() -> envioCorreo.enviar(correo));
        }
    }

    @PreDestroy
    void cerrar() {
        enviador.close();
    }
}
