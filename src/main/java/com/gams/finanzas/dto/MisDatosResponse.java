package com.gams.finanzas.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * "Descargar mis datos": todo lo que la app guarda de una persona, en un solo JSON (derecho de acceso).
 * No incluye la contraseña (ni siquiera su hash): no le sirve a la persona y no debe salir de la base.
 */
public record MisDatosResponse(
        Instant generadoEn,
        Cuenta cuenta,
        PerfilResponse datosPersonales,
        List<MovimientoResponse> movimientos,
        List<RecurrenteResponse> movimientosAutomaticos,
        List<PresupuestoResponse> presupuestos,
        List<MetaResponse> metasDeAhorro,
        List<Acceso> iniciosDeSesion,
        List<LocalDate> diasDeUso) {

    /** La cuenta: cómo inicia sesión, su rol, su estado y su consentimiento. */
    public record Cuenta(
            String nombreUsuario,
            String email,
            String rol,
            String estado,
            Instant fechaRegistro,
            Instant ultimoAcceso,
            String versionPoliticaAceptada,
            Instant fechaAceptacionPolitica) {
    }

    /** Un intento de inicio de sesión (sin IP: la app no la guarda). */
    public record Acceso(Instant fecha, boolean exitoso, String motivo) {
    }
}
