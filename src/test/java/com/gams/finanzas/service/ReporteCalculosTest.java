package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Cálculos de los reportes: tasa de ahorro y rangos de edad. */
class ReporteCalculosTest {

    private static final LocalDate FIN = LocalDate.of(2026, 11, 30);

    @Test
    @DisplayName("Tasa de ahorro = (ingresos − gastos) / ingresos; negativa si gastó más de lo que ganó")
    void tasaAhorro() {
        assertThat(ReporteService.tasaAhorro(new BigDecimal("1000"), new BigDecimal("800"))).isEqualTo(20.0);
        assertThat(ReporteService.tasaAhorro(new BigDecimal("1000"), new BigDecimal("1250"))).isEqualTo(-25.0);
        assertThat(ReporteService.tasaAhorro(new BigDecimal("3"), new BigDecimal("2"))).isEqualTo(33.3);
    }

    @Test
    @DisplayName("Sin ingresos no hay tasa de ahorro (no se divide entre cero)")
    void sinIngresos() {
        assertThat(ReporteService.tasaAhorro(BigDecimal.ZERO, new BigDecimal("50"))).isNull();
    }

    @Test
    @DisplayName("La edad se cuenta al final del período y cae en su rango (los bordes incluidos)")
    void rangosDeEdad() {
        assertThat(ReporteService.rangoDeEdad(LocalDate.of(2008, 12, 1), FIN)).isEqualTo("Menos de 18 años");
        assertThat(ReporteService.rangoDeEdad(LocalDate.of(2008, 11, 30), FIN)).isEqualTo("De 18 a 24 años");
        assertThat(ReporteService.rangoDeEdad(LocalDate.of(2001, 11, 30), FIN)).isEqualTo("De 25 a 34 años");
        assertThat(ReporteService.rangoDeEdad(LocalDate.of(1990, 1, 1), FIN)).isEqualTo("De 35 a 44 años");
        assertThat(ReporteService.rangoDeEdad(LocalDate.of(1970, 5, 5), FIN)).isEqualTo("45 años o más");
        assertThat(ReporteService.rangoDeEdad(null, FIN)).isEqualTo("Sin indicar");
    }
}
