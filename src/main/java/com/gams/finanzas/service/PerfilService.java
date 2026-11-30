package com.gams.finanzas.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.function.Function;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.dto.AuthResponse;
import com.gams.finanzas.dto.OpcionResponse;
import com.gams.finanzas.dto.PerfilRequest;
import com.gams.finanzas.dto.PerfilResponse;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.entity.DatosPersonales;
import com.gams.finanzas.entity.Distrito;
import com.gams.finanzas.entity.EstadoCivil;
import com.gams.finanzas.entity.Sexo;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.entity.auditoria.AuditableConEstado;
import com.gams.finanzas.entity.auditoria.EstadoRegistro;
import com.gams.finanzas.exception.ConflictoException;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.RecursoNoEncontradoException;
import com.gams.finanzas.repository.DatosPersonalesRepository;
import com.gams.finanzas.repository.DepartamentoRepository;
import com.gams.finanzas.repository.DistritoRepository;
import com.gams.finanzas.repository.EstadoCivilRepository;
import com.gams.finanzas.repository.ProvinciaRepository;
import com.gams.finanzas.repository.SexoRepository;
import com.gams.finanzas.repository.UsuarioRepository;

/** "Mi perfil" (datos personales, nombre de usuario y contraseña) y las listas para llenarlo. */
@Service
public class PerfilService {

    private static final int EDAD_MINIMA = 10;
    private static final int EDAD_MAXIMA = 120;
    private static final int MAXIMO_BYTES_PASSWORD = 72;

    private final UsuarioRepository usuarioRepository;
    private final DatosPersonalesRepository datosRepository;
    private final SexoRepository sexoRepository;
    private final EstadoCivilRepository estadoCivilRepository;
    private final DepartamentoRepository departamentoRepository;
    private final ProvinciaRepository provinciaRepository;
    private final DistritoRepository distritoRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public PerfilService(UsuarioRepository usuarioRepository, DatosPersonalesRepository datosRepository,
            SexoRepository sexoRepository, EstadoCivilRepository estadoCivilRepository,
            DepartamentoRepository departamentoRepository, ProvinciaRepository provinciaRepository,
            DistritoRepository distritoRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.datosRepository = datosRepository;
        this.sexoRepository = sexoRepository;
        this.estadoCivilRepository = estadoCivilRepository;
        this.departamentoRepository = departamentoRepository;
        this.provinciaRepository = provinciaRepository;
        this.distritoRepository = distritoRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // ---- Mi perfil ----

    @Transactional
    public PerfilResponse obtener(Long usuarioId) {
        Usuario usuario = buscarUsuario(usuarioId);
        return respuesta(usuario, datosDe(usuario));
    }

    @Transactional
    public PerfilResponse actualizar(Long usuarioId, PerfilRequest pedido) {
        Usuario usuario = buscarUsuario(usuarioId);
        DatosPersonales datos = datosDe(usuario);
        validarFechaNacimiento(pedido.fechaNacimiento());
        datos.cambiarNombre(pedido.nombres(), pedido.apellidos());
        datos.actualizar(
                opcional(pedido.sexoId(), sexoRepository, "El sexo elegido no existe"),
                opcional(pedido.estadoCivilId(), estadoCivilRepository, "El estado civil elegido no existe"),
                opcional(pedido.distritoId(), distritoRepository, "El distrito elegido no existe"),
                pedido.fechaNacimiento());
        // Mientras exista usuario.nombre (se quitará al final), se mantiene igual al nombre completo
        usuario.cambiarNombre(datos.nombreCompleto());
        return respuesta(usuario, datos);
    }

    /** Devuelve una sesión nueva: el token lleva el nombre de usuario y se usa para la auditoría. */
    @Transactional
    public AuthResponse cambiarNombreUsuario(Long usuarioId, String pedido) {
        Usuario usuario = buscarUsuario(usuarioId);
        String nombreUsuario = NombresDeUsuario.normalizar(pedido);
        if (!nombreUsuario.equals(usuario.getNombreUsuario())) {
            if (usuarioRepository.existsByNombreUsuario(nombreUsuario)) {
                throw new ConflictoException("El usuario \"" + nombreUsuario + "\" ya está en uso: elige otro");
            }
            usuario.asignarNombreUsuario(nombreUsuario);
        }
        Jwt token = jwtService.generar(usuario);
        return new AuthResponse(token.getTokenValue(), token.getExpiresAt(), UsuarioResponse.desde(usuario));
    }

    /** Si la contraseña actual no coincide se responde 400 (no 401: no es que la sesión haya vencido). */
    @Transactional
    public void cambiarPassword(Long usuarioId, String actual, String nueva) {
        Usuario usuario = buscarUsuario(usuarioId);
        if (!passwordEncoder.matches(actual, usuario.getPassword())) {
            throw new DatosInvalidosException("La contraseña actual no es correcta");
        }
        if (nueva.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES_PASSWORD) {
            throw new DatosInvalidosException(
                    "La contraseña es demasiado larga: usa una más corta (las tildes y la ñ cuentan doble)");
        }
        if (passwordEncoder.matches(nueva, usuario.getPassword())) {
            throw new DatosInvalidosException("La contraseña nueva tiene que ser distinta de la actual");
        }
        usuario.cambiarPassword(passwordEncoder.encode(nueva));
    }

    /**
     * Los datos personales del usuario. Si no tiene (cuenta creada por la versión anterior de la app), se crean
     * a partir de su nombre completo.
     */
    @Transactional
    public DatosPersonales datosDe(Usuario usuario) {
        return datosRepository.findByUsuarioId(usuario.getId())
                .orElseGet(() -> datosRepository.save(DatosPersonales.desdeNombreCompleto(usuario)));
    }

    // ---- Listas para el formulario ----

    @Transactional(readOnly = true)
    public List<OpcionResponse> sexos() {
        return sexoRepository.findByEstadoOrderByIdAsc(EstadoRegistro.ACTIVO).stream()
                .map(s -> new OpcionResponse(s.getId(), s.getDescripcion())).toList();
    }

    @Transactional(readOnly = true)
    public List<OpcionResponse> estadosCiviles() {
        return estadoCivilRepository.findByEstadoOrderByIdAsc(EstadoRegistro.ACTIVO).stream()
                .map(e -> new OpcionResponse(e.getId(), e.getDescripcion())).toList();
    }

    @Transactional(readOnly = true)
    public List<OpcionResponse> departamentos() {
        return departamentoRepository.findByEstadoOrderByNombreAsc(EstadoRegistro.ACTIVO).stream()
                .map(d -> new OpcionResponse(d.getId(), d.getNombre())).toList();
    }

    @Transactional(readOnly = true)
    public List<OpcionResponse> provincias(Long departamentoId) {
        return provinciaRepository.findByDepartamentoIdAndEstadoOrderByNombreAsc(departamentoId, EstadoRegistro.ACTIVO)
                .stream().map(p -> new OpcionResponse(p.getId(), p.getNombre())).toList();
    }

    @Transactional(readOnly = true)
    public List<OpcionResponse> distritos(Long provinciaId) {
        return distritoRepository.findByProvinciaIdAndEstadoOrderByNombreAsc(provinciaId, EstadoRegistro.ACTIVO)
                .stream().map(d -> new OpcionResponse(d.getId(), d.getNombre())).toList();
    }

    // ---- Ayudas ----

    private PerfilResponse respuesta(Usuario usuario, DatosPersonales datos) {
        Distrito distrito = datos.getDistrito() == null ? null
                : distritoRepository.findWithUbicacionById(datos.getDistrito().getId()).orElse(null);
        return PerfilResponse.desde(usuario, datos, distrito, PrivacidadService.motivoNoEliminable(usuario));
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario " + id + " no existe"));
    }

    /** null si no eligió nada; si eligió, tiene que existir y estar activo. */
    private static <T extends AuditableConEstado> T opcional(Long id, JpaRepository<T, Long> repositorio,
            String mensaje) {
        if (id == null) {
            return null;
        }
        Function<T, T> activo = valor -> valor.estaActivo() ? valor : null;
        T valor = repositorio.findById(id).map(activo).orElse(null);
        if (valor == null) {
            throw new DatosInvalidosException(mensaje);
        }
        return valor;
    }

    private static void validarFechaNacimiento(LocalDate fecha) {
        if (fecha == null) {
            return;
        }
        int edad = Period.between(fecha, LocalDate.now()).getYears();
        if (edad < EDAD_MINIMA || edad > EDAD_MAXIMA) {
            throw new DatosInvalidosException("Revisa la fecha de nacimiento: la edad tiene que estar entre "
                    + EDAD_MINIMA + " y " + EDAD_MAXIMA + " años");
        }
    }
}
