package com.gams.finanzas.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.gams.finanzas.exception.DatosInvalidosException;

/** Meses que abarca un reporte, de desde a hasta (los dos incluidos). */
public record PeriodoReporte(YearMonth desde, YearMonth hasta) {

    public static final int MAXIMO_MESES = 24;
    /** Sin filtro: los últimos 6 meses, incluido el actual. */
    public static final int MESES_POR_DEFECTO = 6;

    /**
     * Lee el período que pide el frontend ("2026-06" a "2026-11"). Si falta alguno, se usan los últimos 6 meses.
     *
     * @param mesActual el mes de hoy en Lima (no se puede pedir un mes que todavía no llega)
     */
    public static PeriodoReporte de(String desde, String hasta, YearMonth mesActual) {
        YearMonth fin = hasta == null || hasta.isBlank() ? mesActual : leer(hasta);
        YearMonth inicio = desde == null || desde.isBlank() ? fin.minusMonths(MESES_POR_DEFECTO - 1L) : leer(desde);
        if (inicio.isAfter(fin)) {
            throw new DatosInvalidosException("El mes de inicio no puede ser posterior al mes final");
        }
        if (fin.isAfter(mesActual)) {
            throw new DatosInvalidosException("El período no puede terminar en un mes que todavía no llega");
        }
        PeriodoReporte periodo = new PeriodoReporte(inicio, fin);
        if (periodo.cantidadMeses() > MAXIMO_MESES) {
            throw new DatosInvalidosException("El período puede tener como máximo " + MAXIMO_MESES + " meses");
        }
        return periodo;
    }

    public LocalDate inicio() {
        return desde.atDay(1);
    }

    public LocalDate fin() {
        return hasta.atEndOfMonth();
    }

    public int cantidadMeses() {
        return (int) ChronoUnit.MONTHS.between(desde, hasta) + 1;
    }

    public List<YearMonth> meses() {
        List<YearMonth> meses = new ArrayList<>();
        for (YearMonth mes = desde; !mes.isAfter(hasta); mes = mes.plusMonths(1)) {
            meses.add(mes);
        }
        return meses;
    }

    private static YearMonth leer(String texto) {
        try {
            return YearMonth.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new DatosInvalidosException("Los meses del período van en formato AAAA-MM (ej. 2026-11)");
        }
    }
}
