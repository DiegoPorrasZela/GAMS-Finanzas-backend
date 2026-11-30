package com.gams.finanzas.entity;

import java.time.LocalDate;

import com.gams.finanzas.entity.auditoria.Auditable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Un día en que el usuario usó la aplicación (uno por usuario y día). Se registra en la primera petición
 * del día, aunque no haya vuelto a iniciar sesión. Sirve para medir usuarios activos y cuántos vuelven.
 */
@Entity
@Table(name = "actividad_diaria")
public class ActividadDiaria extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate fecha;

    protected ActividadDiaria() {
        // Requerido por JPA (los registros se insertan con ActividadDiariaRepository.registrarDia)
    }

    public Long getId() {
        return id;
    }

    public LocalDate getFecha() {
        return fecha;
    }
}
