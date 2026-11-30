package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Sexo de la persona (Femenino, Masculino, Otro, Prefiero no decir). Catálogo: un valor inactivo deja de ofrecerse. */
@Entity
@Table(name = "sexo")
public class Sexo extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String descripcion;

    protected Sexo() {
        // Requerido por JPA (los valores los crea la migración V13)
    }

    public Long getId() {
        return id;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
