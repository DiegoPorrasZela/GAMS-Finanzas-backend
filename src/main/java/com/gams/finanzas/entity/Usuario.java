package com.gams.finanzas.entity;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuario")
public class Usuario extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    /**
     * Con él se inicia sesión (siempre en minúsculas). Puede faltar solo en cuentas creadas por la versión
     * anterior de la aplicación: AuthService se lo asigna en su próximo inicio de sesión.
     */
    @Column(name = "nombre_usuario", unique = true, length = 50)
    private String nombreUsuario;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    /** Hash BCrypt de la contraseña. */
    @Column(nullable = false, length = 100)
    private String password;

    @ManyToOne(optional = false)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    protected Usuario() {
        // Requerido por JPA
    }

    public Usuario(String nombre, String nombreUsuario, String email, String password, Rol rol) {
        this.nombre = nombre;
        this.nombreUsuario = nombreUsuario;
        this.email = email;
        this.password = password;
        this.rol = rol;
    }

    /** Para el registro: la cuenta la crea la misma persona (no hay sesión que lo indique). */
    public void registradoPorSiMismo() {
        registradoPor(nombreUsuario);
    }

    /** Recibe el nombre de usuario ya normalizado (ver NombresDeUsuario). */
    public void asignarNombreUsuario(String nombreUsuario) {
        this.nombreUsuario = nombreUsuario;
    }

    /** Recibe la contraseña ya encriptada con BCrypt. */
    public void cambiarPassword(String passwordEncriptada) {
        this.password = passwordEncriptada;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public Rol getRol() {
        return rol;
    }
}
