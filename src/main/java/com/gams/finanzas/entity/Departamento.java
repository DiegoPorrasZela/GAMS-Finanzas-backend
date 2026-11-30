package com.gams.finanzas.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Departamento (región) de un país. Datos del INEI (migración V14): el id es su código de ubigeo. */
@Entity
@Table(name = "departamento")
public class Departamento extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pais_id")
    private Pais pais;

    /** Código del INEI (2 dígitos). */
    @Column(name = "codigo_ubigeo", nullable = false, unique = true, length = 2)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String codigoUbigeo;

    @Column(nullable = false, length = 100)
    private String nombre;

    protected Departamento() {
        // Requerido por JPA
    }

    public Long getId() {
        return id;
    }

    public Pais getPais() {
        return pais;
    }

    public String getCodigoUbigeo() {
        return codigoUbigeo;
    }

    public String getNombre() {
        return nombre;
    }
}
