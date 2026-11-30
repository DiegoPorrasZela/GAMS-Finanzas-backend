package com.gams.finanzas.dto;

import com.gams.finanzas.entity.Categoria;
import com.gams.finanzas.entity.TipoMovimiento;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

/** Categoría tal como la recibe el cliente. Las INACTIVAS se listan igual (sus movimientos las muestran). */
public record CategoriaResponse(Long id, String nombre, TipoMovimiento tipo, String icono, String color,
        EstadoRegistro estado) {

    public static CategoriaResponse desde(Categoria categoria) {
        return new CategoriaResponse(categoria.getId(), categoria.getNombre(), categoria.getTipo(),
                categoria.getIcono(), categoria.getColor(), categoria.getEstado());
    }
}
