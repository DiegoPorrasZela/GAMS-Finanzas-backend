package com.gams.finanzas.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Perfil de los usuarios: gasto y ahorro por región, sexo y edad (solo grupos de al menos 5 personas; los más
 * pequeños se juntan en "Otros"), y cuántos completaron cada dato de su perfil.
 */
public record ReporteSegmentos(
        String desde,
        String hasta,
        int minimoPersonas,
        int personas,
        boolean suficientes,
        List<Dimension> dimensiones,
        List<Completitud> completitud) {

    /** Una forma de agrupar (ej. "Región") con sus grupos. */
    public record Dimension(String clave, String nombre, List<Segmento> segmentos) {
    }

    /**
     * Un grupo con lo que gastó en promedio cada persona al mes y su tasa de ahorro ((ingresos − gastos) / ingresos;
     * null si no registraron ingresos). otros = true si junta grupos de menos de 5 personas.
     */
    public record Segmento(String nombre, int personas, BigDecimal gastoMensualPorPersona, Double tasaAhorro,
            boolean otros) {
    }

    /** Qué porcentaje de las personas indicó un dato opcional de su perfil. */
    public record Completitud(String dato, int personas, Double porcentaje) {
    }
}
