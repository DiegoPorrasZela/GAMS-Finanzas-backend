package com.gams.finanzas.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reporte del dinero de los usuarios en el período. Todos los montos son sumas o promedios de al menos 5
 * personas: si un dato no llega a 5, va en null (el frontend muestra "menos de 5 personas").
 * suficientes = false si menos de 5 personas registraron movimientos: entonces no se calcula nada más.
 */
public record ReporteFinanzas(
        String desde,
        String hasta,
        int minimoPersonas,
        int personas,
        boolean suficientes,
        BigDecimal ingresos,
        BigDecimal gastos,
        Double tasaAhorro,
        BigDecimal gastoMensualPorPersona,
        long movimientos,
        List<Mes> meses,
        List<Categoria> categorias,
        List<Nivel> nivelesAhorro,
        Cumplimiento presupuestos,
        Cumplimiento metas,
        List<DiaSemana> dias,
        OtraMoneda otraMoneda) {

    /** Ingresos y gastos de un mes; null si ese mes registraron movimientos menos de 5 personas. */
    public record Mes(String mes, BigDecimal ingresos, BigDecimal gastos) {
    }

    /** Gasto en una categoría (o en "Otras categorías", que junta las de menos de 5 personas). */
    public record Categoria(String nombre, String icono, String color, BigDecimal total, Double porcentaje,
            boolean otras) {
    }

    /** Cuántas personas están en un nivel de ahorro (null si son menos de 5). */
    public record Nivel(String nombre, Integer personas) {
    }

    /**
     * Presupuestos que no se pasaron del límite, o metas que llegaron a su objetivo.
     * cumplidos y porcentaje van en null si los tienen menos de 5 personas.
     */
    public record Cumplimiento(int total, Integer cumplidos, Double porcentaje, Double avancePromedio) {
    }

    /** Gasto en un día de la semana (1 = lunes); null si ese día gastaron menos de 5 personas. */
    public record DiaSemana(int dia, String nombre, BigDecimal total, Double porcentaje) {
    }

    /** Pagos en dólares o euros. Los montos van en null si los hicieron menos de 5 personas. */
    public record OtraMoneda(int personas, Integer movimientos, Double porcentaje, BigDecimal soles) {
    }
}
