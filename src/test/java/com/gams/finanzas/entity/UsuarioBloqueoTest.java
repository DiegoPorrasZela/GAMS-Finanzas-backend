package com.gams.finanzas.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Bloqueo de una cuenta por contraseñas equivocadas seguidas. */
class UsuarioBloqueoTest {

    private static final int MAXIMO = 5;
    private static final Duration QUINCE_MINUTOS = Duration.ofMinutes(15);
    private static final Instant AHORA = Instant.parse("2026-11-30T15:00:00Z");

    private final Usuario usuario = new Usuario("Ana Torres", "ana.torres", "ana@x.pe", "hash", null);

    private void fallar(int veces) {
        for (int i = 0; i < veces; i++) {
            usuario.registrarIntentoFallido(AHORA, MAXIMO, QUINCE_MINUTOS);
        }
    }

    @Test
    @DisplayName("Con 4 intentos fallidos todavía no se bloquea; el quinto la bloquea 15 minutos")
    void bloqueaAlQuinto() {
        fallar(4);
        assertThat(usuario.estaBloqueado(AHORA)).isFalse();
        assertThat(usuario.getIntentosFallidos()).isEqualTo(4);

        assertThat(usuario.registrarIntentoFallido(AHORA, MAXIMO, QUINCE_MINUTOS)).isTrue();
        assertThat(usuario.estaBloqueado(AHORA)).isTrue();
        assertThat(usuario.getBloqueadoHasta()).isEqualTo(AHORA.plus(QUINCE_MINUTOS));
    }

    @Test
    @DisplayName("El bloqueo se libera solo al pasar los 15 minutos, y vuelven todos los intentos")
    void seLiberaSolo() {
        fallar(5);
        Instant despues = AHORA.plus(Duration.ofMinutes(16));
        assertThat(usuario.estaBloqueado(AHORA.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(usuario.estaBloqueado(despues)).isFalse();

        usuario.liberarBloqueoVencido(despues);
        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.getBloqueadoHasta()).isNull();
    }

    @Test
    @DisplayName("Liberar un bloqueo que aún no vence no hace nada")
    void noLiberaAntesDeTiempo() {
        fallar(5);
        usuario.liberarBloqueoVencido(AHORA.plus(Duration.ofMinutes(5)));
        assertThat(usuario.estaBloqueado(AHORA.plus(Duration.ofMinutes(5)))).isTrue();
    }

    @Test
    @DisplayName("Entrar bien olvida los intentos fallidos y anota el último acceso")
    void accesoCorrecto() {
        fallar(3);
        usuario.registrarAccesoCorrecto(AHORA);
        assertThat(usuario.getIntentosFallidos()).isZero();
        assertThat(usuario.getUltimoAcceso()).isEqualTo(AHORA);
    }

    @Test
    @DisplayName("El administrador puede desbloquearla antes de que venza")
    void desbloquearAdmin() {
        fallar(5);
        usuario.desbloquear();
        assertThat(usuario.estaBloqueado(AHORA)).isFalse();
        assertThat(usuario.getIntentosFallidos()).isZero();
    }
}
