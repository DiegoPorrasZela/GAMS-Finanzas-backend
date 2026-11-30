package com.gams.finanzas.dto;

import java.util.List;

/**
 * Reporte de usuarios: cuántos hay, cuántos llegan, cuántos usan la app y qué funciones usan.
 * suficientes = false si hay menos de 5 personas en total: entonces no se calcula nada más.
 */
public record ReporteUsuarios(
        String desde,
        String hasta,
        int minimoPersonas,
        int cuentas,
        boolean suficientes,
        int nuevas,
        int activas,
        Double porcentajeActivas,
        List<Mes> meses,
        Embudo embudo,
        List<Uso> usos,
        List<Cohorte> cohortes,
        int cohortesOcultas) {

    /** Cuentas nuevas y usuarios activos de un mes ("2026-11"). */
    public record Mes(String mes, int nuevas, int activas) {
    }

    /** Embudo de activación de las cuentas nuevas del período; suficiente = false si fueron menos de 5. */
    public record Embudo(int base, boolean suficiente, List<Paso> pasos) {
    }

    public record Paso(String nombre, int personas, Double porcentaje) {
    }

    /** Qué porcentaje de los usuarios activos usa una función. */
    public record Uso(String nombre, int personas, Double porcentaje) {
    }

    /**
     * Retención de las cuentas que se registraron en un mes: retencion[0] es el porcentaje que volvió a usar la
     * app al mes siguiente, retencion[1] a los 2 meses y retencion[2] a los 3 (null si ese mes todavía no llega).
     */
    public record Cohorte(String mes, int cuentas, List<Double> retencion) {
    }
}
