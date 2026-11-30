package com.gams.finanzas.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Repartir un nombre completo en nombres y apellidos (misma regla que la migración V13). */
class DatosPersonalesNombreTest {

    @Test
    @DisplayName("Una palabra: solo nombres")
    void unaPalabra() {
        assertThat(DatosPersonales.repartir("Administrador"))
                .isEqualTo(new DatosPersonales.Nombre("Administrador", null));
    }

    @Test
    @DisplayName("Dos palabras: nombre y apellido")
    void dosPalabras() {
        assertThat(DatosPersonales.repartir("Ana Torres")).isEqualTo(new DatosPersonales.Nombre("Ana", "Torres"));
    }

    @Test
    @DisplayName("Tres palabras: un nombre y dos apellidos (costumbre peruana)")
    void tresPalabras() {
        assertThat(DatosPersonales.repartir("Kevin Salazar Jesús"))
                .isEqualTo(new DatosPersonales.Nombre("Kevin", "Salazar Jesús"));
    }

    @Test
    @DisplayName("Cuatro o más: dos nombres y el resto apellidos; ignora espacios de más")
    void cuatroPalabras() {
        assertThat(DatosPersonales.repartir("  Diego   Arturo Porras Zela "))
                .isEqualTo(new DatosPersonales.Nombre("Diego Arturo", "Porras Zela"));
    }

    @Test
    @DisplayName("El nombre completo vuelve a unir nombres y apellidos")
    void completo() {
        assertThat(new DatosPersonales.Nombre("Diego Arturo", "Porras Zela").completo())
                .isEqualTo("Diego Arturo Porras Zela");
        assertThat(new DatosPersonales.Nombre("Ana", null).completo()).isEqualTo("Ana");
    }

    @Test
    @DisplayName("El nombre de la cuenta sale de sus datos personales (ya no hay una copia en usuario)")
    void nombreDeLaCuenta() {
        Usuario ana = new Usuario("ana.torres", "ana@x.pe", "hash", null);
        assertThat(ana.nombreCompleto()).isEqualTo("ana.torres"); // sin datos personales: su usuario
        DatosPersonales datos = new DatosPersonales(ana, "Ana", "Torres Quispe");
        assertThat(ana.nombreCompleto()).isEqualTo("Ana Torres Quispe");
        datos.cambiarNombre("Ana María", "Torres Quispe");
        assertThat(ana.nombreCompleto()).isEqualTo("Ana María Torres Quispe");
    }
}
