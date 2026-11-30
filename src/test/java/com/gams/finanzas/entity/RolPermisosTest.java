package com.gams.finanzas.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.gams.finanzas.exception.ConflictoException;

/** Permisos de un rol: qué va en el token y qué no se le puede quitar al ADMIN. */
class RolPermisosTest {

    private final Permiso finanzas = new Permiso(Permiso.FINANZAS_PROPIAS);
    private final Permiso perfil = new Permiso(Permiso.PERFIL_PROPIO);
    private final Permiso reportes = new Permiso(Permiso.REPORTES_VER);
    private final Permiso usuarios = new Permiso(Permiso.USUARIOS_GESTIONAR);
    private final Permiso roles = new Permiso(Permiso.ROLES_GESTIONAR);

    @Test
    @DisplayName("Cambiar permisos deja exactamente los indicados (agrega y quita)")
    void cambiarPermisos() {
        Rol analista = new Rol(Rol.ANALISTA);
        analista.cambiarPermisos(List.of(reportes, perfil));
        assertThat(analista.permisosActivos()).containsExactly(Permiso.PERFIL_PROPIO, Permiso.REPORTES_VER);

        analista.cambiarPermisos(List.of(reportes, finanzas));
        assertThat(analista.permisosActivos()).containsExactly(Permiso.FINANZAS_PROPIAS, Permiso.REPORTES_VER);
    }

    @Test
    @DisplayName("Un permiso desactivado no va en el token")
    void permisoInactivo() {
        Rol usuario = new Rol(Rol.USUARIO);
        usuario.cambiarPermisos(List.of(finanzas, perfil));
        perfil.desactivar();
        assertThat(usuario.permisosActivos()).containsExactly(Permiso.FINANZAS_PROPIAS);
        assertThat(usuario.permisosAsignados()).contains(Permiso.PERFIL_PROPIO);
    }

    @Test
    @DisplayName("Al ADMIN no se le pueden quitar gestionar usuarios ni gestionar roles")
    void permisosFijosDelAdmin() {
        Rol admin = new Rol(Rol.ADMIN);
        admin.cambiarPermisos(List.of(usuarios, roles, reportes));
        assertThatThrownBy(() -> admin.cambiarPermisos(List.of(usuarios, reportes)))
                .isInstanceOf(ConflictoException.class);
        assertThat(admin.permisosActivos()).contains(Permiso.ROLES_GESTIONAR); // no cambió nada

        admin.cambiarPermisos(List.of(usuarios, roles)); // quitar otros sí se puede
        assertThat(admin.permisosActivos()).containsExactly(Permiso.ROLES_GESTIONAR, Permiso.USUARIOS_GESTIONAR);
    }

    @Test
    @DisplayName("A otros roles sí se les puede quitar cualquier permiso")
    void otrosRolesSinRestriccion() {
        Rol analista = new Rol(Rol.ANALISTA);
        analista.cambiarPermisos(List.of(usuarios, roles));
        analista.cambiarPermisos(List.of());
        assertThat(analista.permisosActivos()).isEmpty();
    }
}
