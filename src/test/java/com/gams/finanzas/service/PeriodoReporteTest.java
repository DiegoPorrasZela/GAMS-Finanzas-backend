package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.exception.DatosInvalidosException;

/** El período de los reportes que llega del filtro de meses. */
class PeriodoReporteTest {

    private static final YearMonth NOVIEMBRE = YearMonth.of(2026, 11);

    @Test
    @DisplayName("Sin filtro: los últimos 6 meses, incluido el actual")
    void porDefecto() {
        PeriodoReporte periodo = PeriodoReporte.de(null, null, NOVIEMBRE);
        assertThat(periodo.desde()).isEqualTo(YearMonth.of(2026, 6));
        assertThat(periodo.hasta()).isEqualTo(NOVIEMBRE);
        assertThat(periodo.cantidadMeses()).isEqualTo(6);
        assertThat(periodo.inicio()).isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(periodo.fin()).isEqualTo(LocalDate.of(2026, 11, 30));
    }

    @Test
    @DisplayName("Un período elegido, que puede cruzar de año")
    void elegido() {
        PeriodoReporte periodo = PeriodoReporte.de("2025-11", "2026-02", NOVIEMBRE);
        assertThat(periodo.meses()).containsExactly(YearMonth.of(2025, 11), YearMonth.of(2025, 12),
                YearMonth.of(2026, 1), YearMonth.of(2026, 2));
    }

    @Test
    @DisplayName("Rechaza un período al revés, en el futuro, de más de 24 meses o mal escrito")
    void invalidos() {
        assertThatThrownBy(() -> PeriodoReporte.de("2026-10", "2026-08", NOVIEMBRE))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> PeriodoReporte.de("2026-10", "2026-12", NOVIEMBRE))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> PeriodoReporte.de("2024-01", "2026-11", NOVIEMBRE))
                .isInstanceOf(DatosInvalidosException.class);
        assertThatThrownBy(() -> PeriodoReporte.de("noviembre", null, NOVIEMBRE))
                .isInstanceOf(DatosInvalidosException.class);
    }
}
