package com.gams.finanzas.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.service.correo.Correo;
import com.gams.finanzas.service.correo.PlantillasCorreo;

/** Al cambiar la contraseña se cierran las sesiones abiertas (los tokens emitidos antes dejan de servir). */
class SesionesTest {

    private static final Instant CAMBIO = Instant.parse("2026-11-30T15:00:00.700Z");

    @Test
    @DisplayName("Mientras no cambie la contraseña, sirven todas sus sesiones vigentes")
    void sinCambios() {
        Usuario ana = new Usuario("ana.torres", "ana@x.pe", "hash", null);
        assertThat(ana.sesionVigente(Instant.parse("2026-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    @DisplayName("Después de cambiarla, las sesiones de antes ya no sirven y la nueva sí")
    void cambiarPassword() {
        Usuario ana = new Usuario("ana.torres", "ana@x.pe", "hash", null);
        ana.cambiarPassword("hash-nuevo", CAMBIO);
        assertThat(ana.sesionVigente(CAMBIO.minus(Duration.ofMinutes(5)))).isFalse();
        // El token nuevo se emite en ese mismo segundo (los tokens cuentan en segundos)
        assertThat(ana.sesionVigente(Instant.parse("2026-11-30T15:00:00Z"))).isTrue();
        assertThat(ana.sesionVigente(CAMBIO.plus(Duration.ofSeconds(1)))).isTrue();
    }

    @Test
    @DisplayName("Recuperar la contraseña con el enlace también cierra las sesiones abiertas")
    void restablecer() {
        Usuario ana = new Usuario("ana.torres", "ana@x.pe", "hash", null);
        ana.restablecerPassword("hash-nuevo", CAMBIO);
        assertThat(ana.sesionVigente(CAMBIO.minus(Duration.ofHours(1)))).isFalse();
    }

    @Test
    @DisplayName("El aviso por correo dice que cambió, con el enlace para recuperar la cuenta si no fue la persona")
    void aviso() {
        Correo correo = PlantillasCorreo.passwordCambiada("ana@x.pe", "<i>Ana</i>", "ana.torres",
                "https://gams.pe/recuperar");
        assertThat(correo.asunto()).contains("cambió");
        assertThat(correo.texto()).contains("ana.torres", "https://gams.pe/recuperar", "cerramos las sesiones");
        assertThat(correo.html()).contains("&lt;i&gt;Ana&lt;/i&gt;").doesNotContain("<i>Ana</i>");
    }
}
