package com.gams.finanzas.entity;

import java.time.LocalDate;
import java.util.Arrays;

import com.gams.finanzas.entity.auditoria.Auditable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Datos de la persona dueña de una cuenta (1 a 1 con usuario). Van aparte de las credenciales: en 3FN, la
 * persona y la cuenta son cosas distintas. Solo los nombres son obligatorios; lo demás es opcional.
 */
@Entity
@Table(name = "datos_personales")
public class DatosPersonales extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    @Column(nullable = false, length = 80)
    private String nombres;

    @Column(length = 80)
    private String apellidos;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sexo_id")
    private Sexo sexo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estado_civil_id")
    private EstadoCivil estadoCivil;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "distrito_id")
    private Distrito distrito;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    protected DatosPersonales() {
        // Requerido por JPA
    }

    public DatosPersonales(Usuario usuario, String nombres, String apellidos) {
        this.usuario = usuario;
        cambiarNombre(nombres, apellidos);
    }

    /** Nombres y apellidos de una persona (apellidos puede ser null). */
    public record Nombre(String nombres, String apellidos) {

        /** "Diego Arturo Porras Zela" */
        public String completo() {
            return apellidos == null || apellidos.isBlank() ? nombres.trim() : nombres.trim() + " " + apellidos.trim();
        }
    }

    /**
     * Reparte un nombre completo. Misma regla que la migración V13 (costumbre peruana): 2 palabras = nombre +
     * apellido; 3 = un nombre + dos apellidos; 4 o más = dos nombres y el resto apellidos.
     */
    public static Nombre repartir(String nombreCompleto) {
        String[] partes = nombreCompleto.trim().split("\\s+");
        int nombres = partes.length >= 4 ? 2 : 1;
        String apellidos = partes.length > nombres
                ? String.join(" ", Arrays.copyOfRange(partes, nombres, partes.length))
                : null;
        return new Nombre(String.join(" ", Arrays.copyOfRange(partes, 0, nombres)), apellidos);
    }

    /** Para cuentas que solo tienen el nombre completo (creadas antes de esta tabla). */
    public static DatosPersonales desdeNombreCompleto(Usuario usuario) {
        Nombre nombre = repartir(usuario.getNombre());
        return new DatosPersonales(usuario, nombre.nombres(), nombre.apellidos());
    }

    public void cambiarNombre(String nombres, String apellidos) {
        this.nombres = nombres.trim();
        this.apellidos = apellidos == null || apellidos.isBlank() ? null : apellidos.trim();
    }

    public void actualizar(Sexo sexo, EstadoCivil estadoCivil, Distrito distrito, LocalDate fechaNacimiento) {
        this.sexo = sexo;
        this.estadoCivil = estadoCivil;
        this.distrito = distrito;
        this.fechaNacimiento = fechaNacimiento;
    }

    /** "Diego Arturo Porras Zela" */
    public String nombreCompleto() {
        return apellidos == null ? nombres : nombres + " " + apellidos;
    }

    /** Para el registro: los datos los ingresa la misma persona (no hay sesión que lo indique). */
    public void registradoPorSiMismo() {
        registradoPor(usuario.getNombreUsuario());
    }

    public Long getId() {
        return id;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public Sexo getSexo() {
        return sexo;
    }

    public EstadoCivil getEstadoCivil() {
        return estadoCivil;
    }

    public Distrito getDistrito() {
        return distrito;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }
}
