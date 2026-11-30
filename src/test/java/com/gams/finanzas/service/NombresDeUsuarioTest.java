package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NombresDeUsuarioTest {

    private static final Set<String> NINGUNO = Set.of();

    @Test
    @DisplayName("Se guarda en minúsculas y sin espacios alrededor")
    void normalizar() {
        assertThat(NombresDeUsuario.normalizar("  Diego.Porras ")).isEqualTo("diego.porras");
    }

    @Test
    @DisplayName("Un identificador con @ es un correo")
    void esCorreo() {
        assertThat(NombresDeUsuario.esCorreo("demo@gams.pe")).isTrue();
        assertThat(NombresDeUsuario.esCorreo("demo")).isFalse();
    }

    @Test
    @DisplayName("Desde el correo: parte antes de la @, sin tildes ni ñ ni caracteres raros")
    void desdeCorreo() {
        assertThat(NombresDeUsuario.desdeCorreo("ana.torres@gams.pe", NINGUNO::contains)).isEqualTo("ana.torres");
        assertThat(NombresDeUsuario.desdeCorreo("José.Ñúñez@correo.pe", NINGUNO::contains)).isEqualTo("jose.nunez");
        assertThat(NombresDeUsuario.desdeCorreo("mi-correo+uni@x.pe", NINGUNO::contains)).isEqualTo("micorreouni");
    }

    @Test
    @DisplayName("Si ya está en uso, agrega el primer número libre")
    void numeroSiEstaEnUso() {
        Set<String> usados = Set.of("demo", "demo2");
        assertThat(NombresDeUsuario.desdeCorreo("demo@otro.pe", usados::contains)).isEqualTo("demo3");
    }

    @Test
    @DisplayName("Si queda muy corto, usa 'usuario'; si es muy largo, lo recorta")
    void largos() {
        assertThat(NombresDeUsuario.desdeCorreo("a@x.pe", NINGUNO::contains)).isEqualTo("usuario");
        assertThat(NombresDeUsuario.desdeCorreo("x".repeat(70) + "@x.pe", NINGUNO::contains)).hasSize(45);
    }

    @Test
    @DisplayName("Lo propuesto siempre cumple el patrón de la base de datos")
    void cumpleElPatron() {
        String propuesto = NombresDeUsuario.desdeCorreo("Ñandú.Ríos_2026@x.pe", NINGUNO::contains);
        assertThat(propuesto).matches("^[a-z0-9._]{3,50}$");
    }
}
