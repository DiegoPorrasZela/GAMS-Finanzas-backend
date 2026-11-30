package com.gams.finanzas.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BinaryOperator;

/**
 * Regla de privacidad de los reportes: los datos de dinero, de ahorro y del perfil de las personas solo se
 * muestran sobre grupos de al menos 5 personas. Así nadie puede reconocer a una persona en un reporte
 * (ej. "la única persona de Moquegua gastó S/ 1,200").
 */
public final class Anonimato {

    public static final int MINIMO_PERSONAS = 5;

    private Anonimato() {
    }

    /** Un grupo de personas (ej. "Arequipa") con un valor calculado sobre ellas (ej. lo que gastaron). */
    public record Grupo<V>(String nombre, Set<Long> personas, V valor, boolean esOtros) {

        public Grupo(String nombre, Set<Long> personas, V valor) {
            this(nombre, personas, valor, false);
        }

        public int cantidad() {
            return personas.size();
        }
    }

    public static boolean suficiente(int personas) {
        return personas >= MINIMO_PERSONAS;
    }

    /**
     * Deja visibles solo los grupos de al menos 5 personas; los más pequeños se juntan en uno llamado
     * nombreOtros. Si ese grupo queda con menos de 5, se le suma el grupo visible más pequeño: si no, restando
     * los visibles del total se podría deducir lo de esas pocas personas. Si ni así se llega a 5 (hay muy pocas
     * personas en total), no se muestra ningún grupo.
     *
     * @param unir cómo se suman los valores de dos grupos (ej. sumar lo gastado)
     */
    public static <V> List<Grupo<V>> proteger(List<Grupo<V>> grupos, String nombreOtros, BinaryOperator<V> unir) {
        List<Grupo<V>> visibles = new ArrayList<>();
        List<Grupo<V>> pequenos = new ArrayList<>();
        for (Grupo<V> grupo : grupos) {
            if (grupo.cantidad() == 0) {
                continue;
            }
            (suficiente(grupo.cantidad()) ? visibles : pequenos).add(grupo);
        }
        while (!pequenos.isEmpty() && !suficiente(personasDe(pequenos).size()) && !visibles.isEmpty()) {
            Grupo<V> menor = visibles.stream().min(Comparator.comparingInt(Grupo::cantidad)).orElseThrow();
            visibles.remove(menor);
            pequenos.add(menor);
        }
        if (pequenos.isEmpty()) {
            return visibles;
        }
        Set<Long> personas = personasDe(pequenos);
        if (!suficiente(personas.size())) {
            return List.of();
        }
        V valor = pequenos.stream().map(Grupo::valor).reduce(unir).orElseThrow();
        visibles.add(new Grupo<>(nombreOtros, personas, valor, true));
        return visibles;
    }

    /** Las personas distintas de varios grupos (una persona puede estar en varios, ej. gastó en dos categorías). */
    private static Set<Long> personasDe(List<? extends Grupo<?>> grupos) {
        Set<Long> personas = new HashSet<>();
        grupos.forEach(grupo -> personas.addAll(grupo.personas()));
        return personas;
    }
}
