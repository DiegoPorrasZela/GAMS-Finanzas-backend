package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.service.correo.Correo;
import com.gams.finanzas.service.correo.PlantillasCorreo;

/** Recuperar la contraseña: el código del enlace, su vencimiento y el correo. */
class RecuperacionTest {

    private static final Instant AHORA = Instant.parse("2026-11-30T15:00:00Z");

    @Test
    @DisplayName("Cada enlace lleva un código distinto, largo y que se puede poner en una dirección web")
    void codigosAlAzar() {
        Set<String> codigos = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            TokenRecuperacion.Generado generado = TokenRecuperacion.generar();
            assertThat(generado.token()).hasSize(43).matches("[A-Za-z0-9_-]+");
            codigos.add(generado.token());
        }
        assertThat(codigos).hasSize(200);
    }

    @Test
    @DisplayName("En la base se guarda la huella SHA-256, nunca el código, y siempre da la misma huella")
    void huella() {
        TokenRecuperacion.Generado generado = TokenRecuperacion.generar();
        assertThat(generado.huella()).hasSize(64).doesNotContain(generado.token());
        assertThat(TokenRecuperacion.huella(generado.token())).isEqualTo(generado.huella());
        assertThat(TokenRecuperacion.huella(generado.token() + "x")).isNotEqualTo(generado.huella());
    }

    @Test
    @DisplayName("El enlace vence a los 30 minutos")
    void vence() {
        Usuario ana = new Usuario("Ana Torres", "ana.torres", "ana@x.pe", "hash", null);
        ana.prepararRecuperacion("huella", AHORA.plus(RecuperacionService.VIGENCIA));
        assertThat(ana.recuperacionVigente(AHORA.plus(Duration.ofMinutes(29)))).isTrue();
        assertThat(ana.recuperacionVigente(AHORA.plus(Duration.ofMinutes(30)))).isFalse();
    }

    @Test
    @DisplayName("Al usarlo: cambia la contraseña, el enlace deja de servir y se quita el bloqueo")
    void unSoloUso() {
        Usuario ana = new Usuario("Ana Torres", "ana.torres", "ana@x.pe", "hash", null);
        for (int i = 0; i < 5; i++) {
            ana.registrarIntentoFallido(AHORA, 5, Duration.ofMinutes(15));
        }
        ana.prepararRecuperacion("huella", AHORA.plus(RecuperacionService.VIGENCIA));
        assertThat(ana.estaBloqueado(AHORA)).isTrue();

        ana.restablecerPassword("hash-nuevo");

        assertThat(ana.getPassword()).isEqualTo("hash-nuevo");
        assertThat(ana.recuperacionVigente(AHORA)).isFalse();
        assertThat(ana.estaBloqueado(AHORA)).isFalse();
        assertThat(ana.getIntentosFallidos()).isZero();
    }

    @Test
    @DisplayName("El correo trae el enlace y el usuario, y el nombre escrito por la persona no se vuelve HTML")
    void correo() {
        Correo correo = PlantillasCorreo.recuperacion("ana@x.pe", "<b>Ana</b>", "ana.torres",
                "https://gams.pe/restablecer?token=abc", 30);
        assertThat(correo.para()).isEqualTo("ana@x.pe");
        assertThat(correo.texto()).contains("https://gams.pe/restablecer?token=abc", "ana.torres", "30 minutos");
        assertThat(correo.html()).contains("href=\"https://gams.pe/restablecer?token=abc\"")
                .contains("&lt;b&gt;Ana&lt;/b&gt;").doesNotContain("<b>Ana</b>");
    }
}
