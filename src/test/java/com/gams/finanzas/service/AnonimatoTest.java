package com.gams.finanzas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.service.Anonimato.Grupo;

/** La regla de los reportes: ningún dato sobre un grupo de menos de 5 personas. */
class AnonimatoTest {

    private static final String OTROS = "Otros";

    /** Un grupo con las personas desde..hasta y lo que gastaron. */
    private static Grupo<BigDecimal> grupo(String nombre, long desde, long hasta, int gasto) {
        Set<Long> personas = LongStream.rangeClosed(desde, hasta).boxed().collect(Collectors.toSet());
        return new Grupo<>(nombre, personas, BigDecimal.valueOf(gasto));
    }

    private static List<Grupo<BigDecimal>> proteger(List<Grupo<BigDecimal>> grupos) {
        return Anonimato.proteger(grupos, OTROS, BigDecimal::add);
    }

    private static List<String> nombres(List<Grupo<BigDecimal>> grupos) {
        return grupos.stream().map(Grupo::nombre).toList();
    }

    @Test
    @DisplayName("Los grupos de 5 personas o más se muestran tal cual")
    void gruposGrandes() {
        List<Grupo<BigDecimal>> resultado = proteger(List.of(grupo("Lima", 1, 8, 800), grupo("Cusco", 9, 13, 500)));
        assertThat(nombres(resultado)).containsExactly("Lima", "Cusco");
    }

    @Test
    @DisplayName("Los grupos pequeños se juntan en 'Otros' si entre todos llegan a 5 personas")
    void pequenosEnOtros() {
        List<Grupo<BigDecimal>> resultado = proteger(List.of(grupo("Lima", 1, 8, 800), grupo("Tacna", 9, 11, 300),
                grupo("Puno", 12, 13, 200)));
        assertThat(nombres(resultado)).containsExactly("Lima", OTROS);
        Grupo<BigDecimal> otros = resultado.get(1);
        assertThat(otros.cantidad()).isEqualTo(5);
        assertThat(otros.valor()).isEqualByComparingTo("500");
        assertThat(otros.esOtros()).isTrue();
    }

    @Test
    @DisplayName("Si 'Otros' quedaría con menos de 5, se le suma el grupo visible más pequeño (no se puede deducir restando)")
    void otrosConMuyPocos() {
        List<Grupo<BigDecimal>> resultado = proteger(List.of(grupo("Lima", 1, 9, 900), grupo("Cusco", 10, 15, 600),
                grupo("Tacna", 16, 17, 200)));
        assertThat(nombres(resultado)).containsExactly("Lima", OTROS);
        assertThat(resultado.get(1).cantidad()).isEqualTo(8);
        assertThat(resultado.get(1).valor()).isEqualByComparingTo("800");
    }

    @Test
    @DisplayName("Con menos de 5 personas en total no se muestra ningún grupo")
    void muyPocasPersonas() {
        assertThat(proteger(List.of(grupo("Lima", 1, 3, 300), grupo("Cusco", 4, 4, 100)))).isEmpty();
    }

    @Test
    @DisplayName("Una persona que está en dos grupos pequeños cuenta una sola vez")
    void personasRepetidas() {
        // Ej. categorías: la persona 3 gastó en las dos, así que entre ambas son 4 personas, no 5
        List<Grupo<BigDecimal>> resultado = proteger(List.of(grupo("Comida", 1, 10, 1000), grupo("Salud", 1, 3, 90),
                grupo("Mascotas", 3, 4, 40)));
        assertThat(nombres(resultado)).containsExactly(OTROS);
        assertThat(resultado.get(0).cantidad()).isEqualTo(10);
    }

    @Test
    @DisplayName("Los grupos sin personas no aparecen")
    void gruposVacios() {
        assertThat(nombres(proteger(List.of(grupo("Lima", 1, 5, 500), grupo("Vacío", 1, 0, 0)))))
                .containsExactly("Lima");
    }
}
