package com.gams.finanzas.entity.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

/**
 * Auditoría más el estado del registro, para las tablas maestras (rol, usuario, categoría):
 * un registro INACTIVO se conserva, pero deja de usarse.
 */
@MappedSuperclass
public abstract class AuditableConEstado extends Auditable {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;

    public EstadoRegistro getEstado() {
        return estado;
    }

    public boolean estaActivo() {
        return estado == EstadoRegistro.ACTIVO;
    }

    public void activar() {
        this.estado = EstadoRegistro.ACTIVO;
    }

    public void desactivar() {
        this.estado = EstadoRegistro.INACTIVO;
    }
}
