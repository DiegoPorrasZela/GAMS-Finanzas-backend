package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** El texto que escribe el administrador para buscar cuentas. */
class BusquedaUsuariosTest {

    @Test
    @DisplayName("Se busca sin importar mayúsculas, tildes ni espacios a los lados")
    void normalizar() {
        assertThat(BusquedaUsuarios.normalizar("  Lucía ")).isEqualTo("lucia");
        assertThat(BusquedaUsuarios.normalizar("ÑAHUI Gutiérrez")).isEqualTo("nahui gutierrez");
        assertThat(BusquedaUsuarios.normalizar("ana.torres@Correo.PE")).isEqualTo("ana.torres@correo.pe");
    }

    @Test
    @DisplayName("Sin texto no se filtra por texto")
    void vacio() {
        assertThat(BusquedaUsuarios.normalizar(null)).isEmpty();
        assertThat(BusquedaUsuarios.normalizar("   ")).isEmpty();
    }

    @Test
    @DisplayName("Un texto muy largo se corta (nadie busca así y evita consultas pesadas)")
    void largo() {
        assertThat(BusquedaUsuarios.normalizar("a".repeat(500))).hasSize(100);
    }
}
