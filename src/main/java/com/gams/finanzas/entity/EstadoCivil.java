package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Estado civil (Soltero(a), Casado(a), Conviviente...). Catálogo: un valor inactivo deja de ofrecerse. */
@Entity
@Table(name = "estado_civil")
public class EstadoCivil extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String descripcion;

    protected EstadoCivil() {
        // Requerido por JPA (los valores los crea la migración V13)
    }

    public Long getId() {
        return id;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
