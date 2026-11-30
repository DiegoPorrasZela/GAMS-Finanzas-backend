package com.gams.finanzas.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.config.DatosIniciales;
import com.gams.finanzas.dto.AuthResponse;
import com.gams.finanzas.dto.LoginRequest;
import com.gams.finanzas.dto.RegistroRequest;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.entity.DatosPersonales;
import com.gams.finanzas.entity.RegistroAcceso;
import com.gams.finanzas.entity.Rol;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.exception.ConflictoException;
import com.gams.finanzas.exception.CredencialesInvalidasException;
import com.gams.finanzas.exception.CuentaBloqueadaException;
import com.gams.finanzas.exception.CuentaInactivaException;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.repository.DatosPersonalesRepository;
import com.gams.finanzas.repository.RegistroAccesoRepository;
import com.gams.finanzas.repository.RolRepository;
import com.gams.finanzas.repository.UsuarioRepository;

/**
 * Registro e inicio de sesión. Se inicia sesión con el nombre de usuario (o con el correo, por si alguien no
 * recuerda su usuario). Las cuentas nuevas siempre tienen el rol USUARIO.
 * Los intentos se limitan por dirección IP para que nadie pruebe contraseñas ni cree cuentas sin parar.
 */
@Service
public class AuthService {

    private static final int MAXIMO_BYTES_PASSWORD = 72;

    // Contraseñas equivocadas seguidas: al llegar al máximo, la cuenta se bloquea ese tiempo
    // (también limita por IP en memoria, como antes)
    private static final int MAXIMO_LOGINS_FALLIDOS = 5;
    private static final Duration ESPERA_LOGIN = Duration.ofMinutes(15);
    // Cuentas nuevas desde una misma IP (holgado: en la universidad muchos comparten la misma IP)
    private static final int MAXIMO_REGISTROS = 20;
    private static final Duration ESPERA_REGISTRO = Duration.ofHours(1);

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LimiteIntentos limiteIntentos;
    private final RegistroAccesoRepository registroAccesoRepository;
    private final RegistroActividad registroActividad;
    private final DatosPersonalesRepository datosPersonalesRepository;

    public AuthService(UsuarioRepository usuarioRepository, RolRepository rolRepository,
            PasswordEncoder passwordEncoder, JwtService jwtService, LimiteIntentos limiteIntentos,
            RegistroAccesoRepository registroAccesoRepository, RegistroActividad registroActividad,
            DatosPersonalesRepository datosPersonalesRepository) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.limiteIntentos = limiteIntentos;
        this.registroAccesoRepository = registroAccesoRepository;
        this.registroActividad = registroActividad;
        this.datosPersonalesRepository = datosPersonalesRepository;
    }

    @Transactional
    public AuthResponse registrar(RegistroRequest datos, String ip) {
        String claveIntentos = "registro:" + ip;
        limiteIntentos.verificar(claveIntentos, MAXIMO_REGISTROS);

        String email = normalizar(datos.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictoException("Ya existe una cuenta con el correo " + email);
        }
        String nombreUsuario = nombreUsuarioParaRegistro(datos, email);
        // BCrypt acepta hasta 72 bytes, no 72 caracteres: una tilde o una ñ ocupan 2 bytes
        if (datos.password().getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES_PASSWORD) {
            throw new DatosInvalidosException(
                    "La contraseña es demasiado larga: usa una más corta (las tildes y la ñ cuentan doble)");
        }

        Rol rolUsuario = rolRepository.findByNombre(Rol.USUARIO).orElseThrow();
        DatosPersonales.Nombre persona = nombreDelRegistro(datos);
        Usuario nuevo = new Usuario(persona.completo(), nombreUsuario, email,
                passwordEncoder.encode(datos.password()), rolUsuario);
        nuevo.registradoPorSiMismo();
        if (datos.versionPolitica() != null) {
            if (!PoliticaPrivacidad.esVigente(datos.versionPolitica())) {
                throw new ConflictoException(PrivacidadService.POLITICA_CAMBIO);
            }
            nuevo.aceptarPolitica(datos.versionPolitica(), Instant.now());
        }
        Usuario usuario = usuarioRepository.save(nuevo);
        DatosPersonales datosPersonales = new DatosPersonales(usuario, persona.nombres(), persona.apellidos());
        datosPersonales.registradoPorSiMismo();
        datosPersonalesRepository.save(datosPersonales);
        limiteIntentos.registrar(claveIntentos, ESPERA_REGISTRO);
        return iniciarSesion(usuario);
    }

    /**
     * Orden de las comprobaciones:
     * 1. Si la cuenta está bloqueada, se rechaza SIN mirar la contraseña (si no, el bloqueo no frenaría a quien
     *    intenta adivinarla).
     * 2. Contraseña equivocada: suma un intento; al quinto, la cuenta se bloquea 15 minutos (la demo, no: es
     *    pública y cualquiera podría bloquearla a propósito).
     * 3. Cuenta desactivada: se informa solo a quien sabe la contraseña.
     * Cada intento queda en registro_acceso. noRollbackFor: aunque se rechace el inicio de sesión, el intento
     * fallido y el bloqueo SÍ deben guardarse.
     */
    @Transactional(noRollbackFor = { CredencialesInvalidasException.class, CuentaBloqueadaException.class,
            CuentaInactivaException.class })
    public AuthResponse login(LoginRequest datos, String ip) {
        String identificador = datos.identificador();
        if (identificador == null) {
            throw new DatosInvalidosException("Escribe tu usuario");
        }
        identificador = normalizar(identificador);
        // Por IP y cuenta: quien falla no bloquea esa cuenta a los demás (ej. la cuenta demo)
        String claveIntentos = "login:" + ip + ":" + identificador;
        limiteIntentos.verificar(claveIntentos, MAXIMO_LOGINS_FALLIDOS);

        Usuario usuario = buscarPorIdentificador(identificador).orElseThrow(() -> {
            limiteIntentos.registrar(claveIntentos, ESPERA_LOGIN);
            return new CredencialesInvalidasException();
        });

        Instant ahora = Instant.now();
        usuario.liberarBloqueoVencido(ahora);
        if (usuario.estaBloqueado(ahora)) {
            anotarAcceso(usuario, RegistroAcceso.Motivo.CUENTA_BLOQUEADA);
            throw CuentaBloqueadaException.yaBloqueada(usuario.getBloqueadoHasta());
        }
        if (!passwordEncoder.matches(datos.password(), usuario.getPassword())) {
            limiteIntentos.registrar(claveIntentos, ESPERA_LOGIN);
            anotarAcceso(usuario, RegistroAcceso.Motivo.CONTRASENA_INCORRECTA);
            if (!esCuentaDemo(usuario)
                    && usuario.registrarIntentoFallido(ahora, MAXIMO_LOGINS_FALLIDOS, ESPERA_LOGIN)) {
                throw CuentaBloqueadaException.recienBloqueada(usuario.getBloqueadoHasta());
            }
            throw new CredencialesInvalidasException();
        }
        if (!usuario.estaActivo()) {
            anotarAcceso(usuario, RegistroAcceso.Motivo.CUENTA_INACTIVA);
            throw new CuentaInactivaException();
        }
        if (!usuario.getRol().estaActivo()) {
            anotarAcceso(usuario, RegistroAcceso.Motivo.CUENTA_INACTIVA);
            throw new CuentaInactivaException("El rol de tu cuenta (" + usuario.getRol().getNombre()
                    + ") está desactivado. Comunícate con el administrador.");
        }

        limiteIntentos.olvidar(claveIntentos);
        usuario.registrarAccesoCorrecto(ahora);
        anotarAcceso(usuario, RegistroAcceso.Motivo.CORRECTO);
        registroActividad.registrar(usuario.getId());
        if (usuario.getNombreUsuario() == null) {
            usuario.asignarNombreUsuario(
                    NombresDeUsuario.desdeCorreo(usuario.getEmail(), usuarioRepository::existsByNombreUsuario));
        }
        return iniciarSesion(usuario);
    }

    /** Nombres y apellidos (frontend actual) o, si solo llegó el nombre completo (frontend anterior), repartido. */
    private static DatosPersonales.Nombre nombreDelRegistro(RegistroRequest datos) {
        if (datos.nombres() != null && !datos.nombres().isBlank()) {
            String apellidos = datos.apellidos() == null || datos.apellidos().isBlank() ? null : datos.apellidos().trim();
            return new DatosPersonales.Nombre(datos.nombres().trim(), apellidos);
        }
        if (datos.nombre() != null && !datos.nombre().isBlank()) {
            return DatosPersonales.repartir(datos.nombre());
        }
        throw new DatosInvalidosException("Escribe tus nombres");
    }

    /**
     * Olvida los intentos fallidos de inicio de sesión de una cuenta (desde cualquier IP, con su usuario o su
     * correo). Se usa al recuperar la contraseña: ya demostró que es la dueña, debe poder entrar de inmediato.
     */
    public void olvidarIntentosDeLogin(Usuario usuario) {
        Set<String> identificadores = new HashSet<>();
        identificadores.add(normalizar(usuario.getEmail()));
        if (usuario.getNombreUsuario() != null) {
            identificadores.add(usuario.getNombreUsuario());
        }
        limiteIntentos.olvidarSi(clave -> clave.startsWith("login:")
                && identificadores.contains(clave.substring(clave.lastIndexOf(':') + 1)));
    }

    private void anotarAcceso(Usuario usuario, RegistroAcceso.Motivo motivo) {
        registroAccesoRepository.save(new RegistroAcceso(usuario, motivo));
    }

    private static boolean esCuentaDemo(Usuario usuario) {
        return DatosIniciales.EMAIL_DEMO.equals(usuario.getEmail());
    }

    private Optional<Usuario> buscarPorIdentificador(String identificador) {
        return NombresDeUsuario.esCorreo(identificador)
                ? usuarioRepository.findByEmail(identificador)
                : usuarioRepository.findByNombreUsuario(identificador);
    }

    /** El que eligió (si está libre) o, si no envió ninguno, uno propuesto a partir del correo. */
    private String nombreUsuarioParaRegistro(RegistroRequest datos, String email) {
        if (datos.nombreUsuario() == null || datos.nombreUsuario().isBlank()) {
            return NombresDeUsuario.desdeCorreo(email, usuarioRepository::existsByNombreUsuario);
        }
        String nombreUsuario = NombresDeUsuario.normalizar(datos.nombreUsuario());
        if (usuarioRepository.existsByNombreUsuario(nombreUsuario)) {
            throw new ConflictoException("El usuario \"" + nombreUsuario + "\" ya está en uso: elige otro");
        }
        return nombreUsuario;
    }

    private AuthResponse iniciarSesion(Usuario usuario) {
        Jwt token = jwtService.generar(usuario);
        return new AuthResponse(token.getTokenValue(), token.getExpiresAt(), UsuarioResponse.desde(usuario));
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
