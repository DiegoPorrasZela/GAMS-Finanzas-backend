package com.gams.finanzas.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.gams.finanzas.entity.DatosPersonales;
import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

/**
 * Filtros de la lista de cuentas del administrador, como Specification de JPA: cada filtro se agrega solo si se
 * usó, y la base hace la búsqueda (no se cargan todas las cuentas en memoria para filtrarlas).
 *
 * El texto se busca en el nombre, el nombre de usuario y el correo, sin importar mayúsculas ni tildes:
 * "lucia" encuentra a "Lucía Ramos".
 */
public final class BusquedaUsuarios {

    // Letras con tilde y su versión sin tilde (misma posición): la base las cambia con translate()
    private static final String CON_TILDE = "áéíóúüñàèìòù";
    private static final String SIN_TILDE = "aeiouunaeiou";

    private BusquedaUsuarios() {
    }

    public static Specification<Usuario> con(String texto, String rol, EstadoRegistro estado) {
        return (raiz, consulta, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            String buscado = normalizar(texto);
            if (!buscado.isEmpty()) {
                // Los comodines de LIKE (% y _) que escriba la persona se buscan como texto, no como comodines
                String patron = "%" + buscado.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                Join<Usuario, DatosPersonales> datos = raiz.join("datosPersonales", JoinType.LEFT);
                Expression<String> nombre = cb.concat(cb.concat(cb.coalesce(datos.get("nombres"), ""), " "),
                        cb.coalesce(datos.get("apellidos"), ""));
                condiciones.add(cb.or(
                        cb.like(sinTildes(cb, raiz.get("nombreUsuario")), patron, '\\'),
                        cb.like(sinTildes(cb, raiz.get("email")), patron, '\\'),
                        cb.like(sinTildes(cb, nombre), patron, '\\')));
            }
            if (rol != null && !rol.isBlank()) {
                Join<Usuario, Rol> unRol = raiz.join("rol");
                condiciones.add(cb.equal(unRol.get("nombre"), rol.trim().toUpperCase(Locale.ROOT)));
            }
            if (estado != null) {
                condiciones.add(cb.equal(raiz.get("estado"), estado));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }

    /** "  Lucía " → "lucia": minúsculas, sin tildes y sin espacios a los lados. */
    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinMarcas = Normalizer.normalize(texto.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinMarcas.length() > 100 ? sinMarcas.substring(0, 100) : sinMarcas;
    }

    /** lower() y translate() en la base: el mismo cambio que normalizar() hace en Java. */
    private static Expression<String> sinTildes(CriteriaBuilder cb, Expression<String> valor) {
        return cb.function("translate", String.class, cb.lower(valor), cb.literal(CON_TILDE), cb.literal(SIN_TILDE));
    }
}
