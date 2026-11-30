package com.gams.finanzas.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.gams.finanzas.repository.ActividadDiariaRepository;

/**
 * Anota en actividad_diaria el primer uso del día de cada usuario. Se llama en cada petición con sesión,
 * pero solo va a la base de datos una vez por usuario y día (recuerda en memoria lo que ya anotó).
 */
@Component
public class RegistroActividad {

    private static final Logger log = LoggerFactory.getLogger(RegistroActividad.class);

    private final ActividadDiariaRepository actividadRepository;
    private final Map<Long, LocalDate> ultimoDiaAnotado = new ConcurrentHashMap<>();

    public RegistroActividad(ActividadDiariaRepository actividadRepository) {
        this.actividadRepository = actividadRepository;
    }

    public void registrar(Long usuarioId) {
        LocalDate hoy = LocalDate.now();
        if (hoy.equals(ultimoDiaAnotado.get(usuarioId))) {
            return;
        }
        try {
            actividadRepository.registrarDia(usuarioId, hoy);
            ultimoDiaAnotado.put(usuarioId, hoy);
        } catch (RuntimeException e) {
            // Es solo para estadísticas: si falla, la petición del usuario sigue normalmente
            log.warn("No se pudo anotar la actividad del usuario {}", usuarioId, e);
        }
    }
}
