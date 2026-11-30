package com.gams.finanzas.entity;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;

import jakarta.persistence.CascadeType;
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

@Entity
@Table(name = "usuario")
public class Usuario extends AuditableConEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Con él se inicia sesión (siempre en minúsculas, único). */
    @Column(name = "nombre_usuario", nullable = false, unique = true, length = 50)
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

    /** Las sesiones (tokens) emitidas antes de este momento ya no sirven. null = sirven todas las vigentes. */
    @Column(name = "sesiones_validas_desde")
    private Instant sesionesValidasDesde;

    @ManyToOne(optional = false)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    /**
     * Los datos de la persona (nombres, apellidos...). El nombre ya no se guarda en usuario: vive solo en
     * datos_personales (3FN: dos copias podrían contradecirse). Lado inverso de la relación 1 a 1.
     * REMOVE: al eliminar la cuenta se eliminan sus datos (la base también lo hace con ON DELETE CASCADE, pero
     * Hibernate tiene que saberlo para no quedarse con los datos en memoria apuntando a una cuenta borrada).
     */
    @OneToOne(mappedBy = "usuario", fetch = FetchType.LAZY, cascade = CascadeType.REMOVE)
    private DatosPersonales datosPersonales;

    protected Usuario() {
        // Requerido por JPA
    }

    public Usuario(String nombreUsuario, String email, String password, Rol rol) {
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

    /** "Diego Arturo Porras Zela", o el nombre de usuario si (todavía) no tiene datos personales. */
    public String nombreCompleto() {
        return datosPersonales != null ? datosPersonales.nombreCompleto() : nombreUsuario;
    }

    /** Lo llama DatosPersonales al crearse: así los dos lados de la relación quedan conectados en memoria. */
    void vincular(DatosPersonales datos) {
        this.datosPersonales = datos;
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
    public void restablecerPassword(String passwordEncriptada, Instant ahora) {
        cambiarPassword(passwordEncriptada, ahora);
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

    /**
     * Recibe la contraseña ya encriptada con BCrypt. Cierra las sesiones abiertas: los tokens emitidos antes de
     * este momento dejan de servir (los tokens cuentan en segundos, por eso se trunca).
     */
    public void cambiarPassword(String passwordEncriptada, Instant ahora) {
        this.password = passwordEncriptada;
        this.sesionesValidasDesde = ahora.truncatedTo(ChronoUnit.SECONDS);
    }

    /** ¿Sigue valiendo una sesión (token) emitida en ese momento? */
    public boolean sesionVigente(Instant emitida) {
        return sesionesValidasDesde == null || !emitida.isBefore(sesionesValidasDesde);
    }

    public Long getId() {
        return id;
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
