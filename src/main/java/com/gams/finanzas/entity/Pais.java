package com.gams.finanzas.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** País. Por ahora solo Perú (con su ubigeo completo del INEI). */
@Entity
@Table(name = "pais")
public class Pais extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    /** Código ISO 3166-1 de dos letras (PE). */
    @Column(name = "codigo_iso", nullable = false, unique = true, length = 2)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String codigoIso;

    protected Pais() {
        // Requerido por JPA
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getCodigoIso() {
        return codigoIso;
    }
}
