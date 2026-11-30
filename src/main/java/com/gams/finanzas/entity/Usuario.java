package com.gams.finanzas.entity;

import java.time.Duration;
import java.time.Instant;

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
    @Column(nullable = false, length = 255)
    private String password;

    /** Último inicio de sesión correcto. */
    @Column(name = "ultimo_acceso")
    private Instant ultimoAcceso;

    /** Contraseñas equivocadas seguidas (vuelve a 0 al entrar bien o al desbloquearla). */
    @Column(name = "intentos_fallidos", nullable = false)
    private Integer intentosFallidos = 0;

    /** Bloqueada por intentos fallidos hasta bloqueadoHasta (después se libera sola). */
    @Column(nullable = false)
    private Boolean bloqueado = false;

    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    /** Versión de la política de privacidad que aceptó y cuándo (null si todavía no la acepta). */
    @Column(name = "version_politica", length = 10)
    private String versionPolitica;

    @Column(name = "fecha_aceptacion_politica")
    private Instant fechaAceptacionPolitica;

    /** Huella (SHA-256) del enlace para recuperar la contraseña; nunca el enlace mismo. */
    @Column(name = "token_recuperacion", length = 255)
    private String tokenRecuperacion;

    @Column(name = "token_recuperacion_expira")
    private Instant tokenRecuperacionExpira;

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

    // ---- Bloqueo por intentos fallidos ----

    /** ¿Sigue bloqueada en este momento? */
    public boolean estaBloqueado(Instant ahora) {
        return bloqueado && bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /** Si el bloqueo ya venció, lo quita (y vuelve a dar todos los intentos). */
    public void liberarBloqueoVencido(Instant ahora) {
        if (bloqueado && !estaBloqueado(ahora)) {
            desbloquear();
        }
    }

    /**
     * Suma un intento fallido; al llegar al máximo, bloquea la cuenta por la duración indicada.
     *
     * @return true si este intento fue el que la bloqueó
     */
    public boolean registrarIntentoFallido(Instant ahora, int maximo, Duration duracion) {
        intentosFallidos++;
        if (intentosFallidos >= maximo) {
            bloqueado = true;
            bloqueadoHasta = ahora.plus(duracion);
            return true;
        }
        return false;
    }

    /** Entró bien: se olvidan los intentos fallidos y se anota el acceso. */
    public void registrarAccesoCorrecto(Instant ahora) {
        desbloquear();
        ultimoAcceso = ahora;
    }

    /** Quita el bloqueo (al vencer, o cuando lo hace el administrador). */
    public void desbloquear() {
        intentosFallidos = 0;
        bloqueado = false;
        bloqueadoHasta = null;
    }

    /** Para el registro: la cuenta la crea la misma persona (no hay sesión que lo indique). */
    public void registradoPorSiMismo() {
        registradoPor(nombreUsuario);
    }

    /** Se mantiene igual al nombre completo de sus datos personales (hasta que se quite esta columna). */
    public void cambiarNombre(String nombre) {
        this.nombre = nombre;
    }

    // ---- Recuperar la contraseña ----

    /** Guarda la huella del enlace nuevo (si había uno anterior, deja de servir). */
    public void prepararRecuperacion(String huella, Instant expira) {
        this.tokenRecuperacion = huella;
        this.tokenRecuperacionExpira = expira;
    }

    /** ¿El enlace guardado sigue vigente? */
    public boolean recuperacionVigente(Instant ahora) {
        return tokenRecuperacion != null && tokenRecuperacionExpira != null && tokenRecuperacionExpira.isAfter(ahora);
    }

    /**
     * Cambia la contraseña con el enlace: el enlace se borra (es de un solo uso) y se quitan el bloqueo y los
     * intentos fallidos (quizás se bloqueó justamente por no recordarla).
     */
    public void restablecerPassword(String passwordEncriptada) {
        this.password = passwordEncriptada;
        this.tokenRecuperacion = null;
        this.tokenRecuperacionExpira = null;
        desbloquear();
    }

    // ---- Política de privacidad ----

    public void aceptarPolitica(String version, Instant ahora) {
        this.versionPolitica = version;
        this.fechaAceptacionPolitica = ahora;
    }

    /** ¿Aceptó esta versión? (si la política cambia, la que aceptó antes ya no cuenta) */
    public boolean aceptoPolitica(String versionVigente) {
        return versionVigente.equals(versionPolitica);
    }

    public boolean esAdministrador() {
        return Rol.ADMIN.equals(rol.getNombre());
    }

    public void cambiarRol(Rol rol) {
        this.rol = rol;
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

    public Instant getUltimoAcceso() {
        return ultimoAcceso;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public String getVersionPolitica() {
        return versionPolitica;
    }

    public Instant getFechaAceptacionPolitica() {
        return fechaAceptacionPolitica;
    }
}
