package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Un permiso asignado a un rol (tabla intermedia de la relación muchos a muchos rol ↔ permiso).
 * Es una entidad, y no un simple @ManyToMany, para que también tenga auditoría (quién y cuándo lo asignó).
 */
@Entity
@Table(name = "rol_permiso")
public class RolPermiso extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    @ManyToOne(optional = false)
    @JoinColumn(name = "permiso_id")
    private Permiso permiso;

    protected RolPermiso() {
        // Requerido por JPA
    }

    RolPermiso(Rol rol, Permiso permiso) {
        this.rol = rol;
        this.permiso = permiso;
    }

    public Long getId() {
        return id;
    }

    public Permiso getPermiso() {
        return permiso;
    }
}
