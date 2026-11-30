package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Algo que se puede hacer en la aplicación (ej. REPORTES_VER). Los permisos se asignan a los roles, no a las
 * personas: cada usuario tiene los permisos de su rol. La seguridad del API se decide por permiso.
 */
@Entity
@Table(name = "permiso")
public class Permiso extends AuditableConEstado {

    // Los permisos que existen (los crea la migración V12)
    public static final String FINANZAS_PROPIAS = "FINANZAS_PROPIAS";
    public static final String PERFIL_PROPIO = "PERFIL_PROPIO";
    public static final String CATEGORIAS_GESTIONAR = "CATEGORIAS_GESTIONAR";
    public static final String USUARIOS_GESTIONAR = "USUARIOS_GESTIONAR";
    public static final String ROLES_GESTIONAR = "ROLES_GESTIONAR";
    public static final String REPORTES_VER = "REPORTES_VER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String nombre;

    @Column(nullable = false, length = 150)
    private String descripcion;

    protected Permiso() {
        // Requerido por JPA
    }

    /** Solo para pruebas: los permisos reales los crea la migración. */
    Permiso(String nombre) {
        this.nombre = nombre;
        this.descripcion = nombre;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
