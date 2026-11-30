package com.gams.finanzas.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.config.DatosIniciales;
import com.gams.finanzas.service.PoliticaPrivacidad;
import com.gams.finanzas.service.PrivacidadService;

/** Consentimiento de la política de privacidad y quién puede eliminar su propia cuenta. */
class PrivacidadReglasTest {

    private static final Instant AHORA = Instant.parse("2026-11-30T15:00:00Z");

    private static Usuario cuenta(String email, String rol) {
        return new Usuario("Ana Torres", "ana.torres", email, "hash", new Rol(rol));
    }

    @Test
    @DisplayName("Una cuenta creada antes de la política todavía no la aceptó")
    void sinAceptar() {
        Usuario ana = cuenta("ana@x.pe", Rol.USUARIO);
        assertThat(ana.aceptoPolitica(PoliticaPrivacidad.VERSION)).isFalse();
        assertThat(ana.getFechaAceptacionPolitica()).isNull();
    }

    @Test
    @DisplayName("Al aceptarla quedan la versión y la fecha")
    void aceptada() {
        Usuario ana = cuenta("ana@x.pe", Rol.USUARIO);
        ana.aceptarPolitica(PoliticaPrivacidad.VERSION, AHORA);
        assertThat(ana.aceptoPolitica(PoliticaPrivacidad.VERSION)).isTrue();
        assertThat(ana.getVersionPolitica()).isEqualTo(PoliticaPrivacidad.VERSION);
        assertThat(ana.getFechaAceptacionPolitica()).isEqualTo(AHORA);
    }

    @Test
    @DisplayName("Si la política cambia de versión, la aceptación anterior ya no cuenta")
    void versionNueva() {
        Usuario ana = cuenta("ana@x.pe", Rol.USUARIO);
        ana.aceptarPolitica("0.9", AHORA);
        assertThat(ana.aceptoPolitica("1.0")).isFalse();
        assertThat(PoliticaPrivacidad.esVigente("0.9")).isFalse();
    }

    @Test
    @DisplayName("Un usuario o un analista pueden eliminar su propia cuenta")
    void puedenEliminar() {
        assertThat(PrivacidadService.motivoNoEliminable(cuenta("ana@x.pe", Rol.USUARIO))).isNull();
        assertThat(PrivacidadService.motivoNoEliminable(cuenta("luis@x.pe", Rol.ANALISTA))).isNull();
    }

    @Test
    @DisplayName("La cuenta demo y los administradores no se eliminan a sí mismos, y se explica por qué")
    void noPuedenEliminar() {
        assertThat(PrivacidadService.motivoNoEliminable(cuenta(DatosIniciales.EMAIL_DEMO, Rol.USUARIO)))
                .contains("demo");
        assertThat(PrivacidadService.motivoNoEliminable(cuenta("admin@x.pe", Rol.ADMIN)))
                .contains("administrador");
    }
}
