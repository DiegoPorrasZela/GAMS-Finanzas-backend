package com.gams.finanzas.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.config.DatosIniciales;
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
import com.gams.finanzas.service.correo.CorreoEnSegundoPlano;
import com.gams.finanzas.service.correo.PlantillasCorreo;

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
    private final CorreoEnSegundoPlano correos;
    private final String urlFrontend;

    public PerfilService(UsuarioRepository usuarioRepository, DatosPersonalesRepository datosRepository,
            SexoRepository sexoRepository, EstadoCivilRepository estadoCivilRepository,
            DepartamentoRepository departamentoRepository, ProvinciaRepository provinciaRepository,
            DistritoRepository distritoRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
            CorreoEnSegundoPlano correos, @Value("${app.url-frontend}") String urlFrontend) {
        this.usuarioRepository = usuarioRepository;
        this.datosRepository = datosRepository;
        this.sexoRepository = sexoRepository;
        this.estadoCivilRepository = estadoCivilRepository;
        this.departamentoRepository = departamentoRepository;
        this.provinciaRepository = provinciaRepository;
        this.distritoRepository = distritoRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.correos = correos;
        this.urlFrontend = urlFrontend.endsWith("/") ? urlFrontend.substring(0, urlFrontend.length() - 1)
                : urlFrontend;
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
        return respuesta(usuario, datos);
    }

    /** Devuelve una sesión nueva: el token lleva el nombre de usuario y se usa para la auditoría. */
    @Transactional
    public AuthResponse cambiarNombreUsuario(Long usuarioId, String pedido) {
        Usuario usuario = buscarUsuario(usuarioId);
        protegerDemo(usuario);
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

    /**
     * Si la contraseña actual no coincide se responde 400 (no 401: no es que la sesión haya vencido).
     * Cierra las sesiones abiertas en otros equipos y devuelve una nueva para esta, y avisa por correo.
     */
    @Transactional
    public AuthResponse cambiarPassword(Long usuarioId, String actual, String nueva) {
        Usuario usuario = buscarUsuario(usuarioId);
        protegerDemo(usuario);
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
        usuario.cambiarPassword(passwordEncoder.encode(nueva), Instant.now());
        correos.enviar(PlantillasCorreo.passwordCambiada(usuario.getEmail(), datosDe(usuario).getNombres(),
                usuario.getNombreUsuario(), urlFrontend + "/recuperar"));
        Jwt token = jwtService.generar(usuario);
        return new AuthResponse(token.getTokenValue(), token.getExpiresAt(), UsuarioResponse.desde(usuario));
    }

    /** La demo la comparten todos: si alguien le cambiara el usuario o la contraseña, nadie más podría entrar. */
    private static void protegerDemo(Usuario usuario) {
        if (DatosIniciales.esCuentaDemo(usuario)) {
            throw new ConflictoException("La cuenta demo la comparten todos los visitantes: no se puede cambiar su "
                    + "usuario ni su contraseña.");
        }
    }

    /** Los datos personales del usuario (si por algún motivo no tuviera, se crean con lo mínimo). */
    @Transactional
    public DatosPersonales datosDe(Usuario usuario) {
        return datosRepository.findByUsuarioId(usuario.getId())
                .orElseGet(() -> datosRepository.save(DatosPersonales.minimos(usuario)));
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
        return PerfilResponse.desde(usuario, datos, distrito, PrivacidadService.motivoNoEliminable(usuario),
                DatosIniciales.esCuentaDemo(usuario));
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
