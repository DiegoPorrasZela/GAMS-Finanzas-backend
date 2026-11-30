package com.gams.finanzas.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Una página de resultados: solo los elementos de esa página y cuántos hay en total. Así la respuesta pesa lo
 * mismo con 40 cuentas que con 10 000, y el frontend dibuja solo lo que se ve.
 */
public record PaginaResponse<T>(List<T> contenido, int pagina, int tamano, long total, int totalPaginas) {

    /** Convierte una página de entidades en una de DTOs (patrón Factory Method, como los demás desde()). */
    public static <E, T> PaginaResponse<T> desde(Page<E> pagina, Function<E, T> convertir) {
        return new PaginaResponse<>(pagina.getContent().stream().map(convertir).toList(), pagina.getNumber(),
                pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }
}
