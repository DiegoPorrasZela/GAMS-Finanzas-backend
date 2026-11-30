package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.Auditable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Un intento de inicio de sesión de una cuenta (correcto o no). El momento es su fechaCreacion. */
@Entity
@Table(name = "registro_acceso")
public class RegistroAcceso extends Auditable {

    /** Resultado del intento. */
    public enum Motivo {
        CORRECTO,
        CONTRASENA_INCORRECTA,
        CUENTA_BLOQUEADA,
        CUENTA_INACTIVA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private Boolean exitoso;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Motivo motivo;

    protected RegistroAcceso() {
        // Requerido por JPA
    }

    public RegistroAcceso(Usuario usuario, Motivo motivo) {
        this.usuario = usuario;
        this.motivo = motivo;
        this.exitoso = motivo == Motivo.CORRECTO;
    }

    public Long getId() {
        return id;
    }

    public boolean isExitoso() {
        return exitoso;
    }

    public Motivo getMotivo() {
        return motivo;
    }
}
