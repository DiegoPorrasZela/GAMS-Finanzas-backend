package com.gams.finanzas.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.gams.finanzas.entity.auditoria.AuditableConEstado;
import com.gams.finanzas.exception.ConflictoException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Rol de un usuario. Define qué puede hacer dentro de la aplicación (autorización): cada rol tiene un conjunto
 * de permisos (tabla rol_permiso), y el usuario tiene los permisos de su rol.
 */
@Entity
@Table(name = "rol")
public class Rol extends AuditableConEstado {

    public static final String ADMIN = "ADMIN";
    public static final String USUARIO = "USUARIO";
    public static final String ANALISTA = "ANALISTA";

    /** Al ADMIN nunca se le quitan: sin ellos nadie podría volver a gestionar cuentas ni permisos. */
    public static final Set<String> PERMISOS_FIJOS_DEL_ADMIN = Set.of(Permiso.USUARIOS_GESTIONAR,
            Permiso.ROLES_GESTIONAR);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String nombre;

    @Column(length = 150)
    private String descripcion;

    @OneToMany(mappedBy = "rol", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RolPermiso> asignaciones = new ArrayList<>();

    protected Rol() {
        // Requerido por JPA
    }

    /** Solo para pruebas: los roles reales los crean las migraciones. */
    Rol(String nombre) {
        this.nombre = nombre;
    }

    /** Nombres de los permisos activos de este rol, en orden (los que van en el token). */
    public List<String> permisosActivos() {
        return asignaciones.stream()
                .map(RolPermiso::getPermiso)
                .filter(Permiso::estaActivo)
                .map(Permiso::getNombre)
                .sorted()
                .toList();
    }

    /** Nombres de todos los permisos asignados (activos o no). */
    public Set<String> permisosAsignados() {
        return asignaciones.stream().map(a -> a.getPermiso().getNombre()).collect(Collectors.toSet());
    }

    /**
     * Deja exactamente estos permisos: quita los que ya no van y agrega los nuevos (los que se mantienen no
     * se tocan, así conservan su fecha y quién los asignó). Al ADMIN no se le pueden quitar sus permisos fijos.
     */
    public void cambiarPermisos(Collection<Permiso> nuevos) {
        Set<String> nombres = nuevos.stream().map(Permiso::getNombre).collect(Collectors.toSet());
        if (ADMIN.equals(nombre) && !nombres.containsAll(PERMISOS_FIJOS_DEL_ADMIN)) {
            throw new ConflictoException("Al rol ADMIN no se le pueden quitar los permisos de gestionar usuarios y"
                    + " roles: nadie podría volver a administrar la aplicación");
        }
        asignaciones.removeIf(a -> !nombres.contains(a.getPermiso().getNombre()));
        Set<String> actuales = permisosAsignados();
        for (Permiso permiso : nuevos) {
            if (!actuales.contains(permiso.getNombre())) {
                asignaciones.add(new RolPermiso(this, permiso));
            }
        }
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
