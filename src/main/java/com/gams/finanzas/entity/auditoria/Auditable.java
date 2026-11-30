package com.gams.finanzas.entity.auditoria;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

/**
 * Columnas de auditoría que comparten todas las tablas (patrón Template: cada entidad hereda estas columnas).
 * - fechaCreacion y fechaActualizacion las pone la base de datos (DEFAULT now() y un trigger, ver V10):
 *   la aplicación solo las lee, y Hibernate las vuelve a leer después de insertar o modificar.
 * - usuarioRegistro lo pone AuditoriaListener antes de insertar (quién registró el dato) y no cambia después.
 */
@MappedSuperclass
@EntityListeners(AuditoriaListener.class)
public abstract class Auditable {

    /** Valor de usuarioRegistro para lo que crea la aplicación (datos iniciales, movimientos automáticos). */
    public static final String SISTEMA = "sistema";

    @Generated(event = EventType.INSERT)
    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private Instant fechaCreacion;

    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    @Column(name = "fecha_actualizacion", insertable = false, updatable = false)
    private Instant fechaActualizacion;

    @Column(name = "usuario_registro", length = 50, updatable = false)
    private String usuarioRegistro;

    /** Indica quién registra el dato cuando no es el usuario de la sesión (ej. SISTEMA). */
    protected void registradoPor(String usuario) {
        this.usuarioRegistro = usuario;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaActualizacion() {
        return fechaActualizacion;
    }

    public String getUsuarioRegistro() {
        return usuarioRegistro;
    }
}
