package com.gams.finanzas.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.gams.finanzas.config.DatosIniciales;
import com.gams.finanzas.entity.DatosPersonales;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.DemasiadosIntentosException;
import com.gams.finanzas.repository.DatosPersonalesRepository;
import com.gams.finanzas.repository.UsuarioRepository;
import com.gams.finanzas.service.correo.Correo;
import com.gams.finanzas.service.correo.EnvioCorreo;
import com.gams.finanzas.service.correo.PlantillasCorreo;

import jakarta.annotation.PreDestroy;

/**
 * "¿Olvidaste tu contraseña?":
 * 1. La persona escribe su usuario o correo. La respuesta es SIEMPRE la misma, exista o no la cuenta: así nadie
 *    puede averiguar quién está registrado. El correo se envía en segundo plano, para que la respuesta tampoco
 *    tarde más cuando la cuenta existe.
 * 2. Le llega un enlace de un solo uso que vence en 30 minutos (en la base solo se guarda su huella).
 * 3. Con el enlace elige la contraseña nueva; se le quitan el bloqueo y los intentos fallidos (también los que
 *    se cuentan por IP en memoria: si no, seguiría sin poder entrar hasta 15 minutos).
 */
@Service
public class RecuperacionService {

    static final Duration VIGENCIA = Duration.ofMinutes(30);
    static final String ENLACE_INVALIDO = "El enlace no es válido o ya venció. Pide uno nuevo desde "
            + "\"¿Olvidaste tu contraseña?\".";

    // Pedidos desde una misma IP (frena a quien escribe correos al azar) y correos a una misma cuenta
    // (para que nadie pueda llenarle la bandeja a otra persona)
    private static final int MAXIMO_POR_IP = 5;
    private static final Duration ESPERA_IP = Duration.ofMinutes(15);
    private static final int MAXIMO_POR_CUENTA = 3;
    private static final Duration ESPERA_CUENTA = Duration.ofHours(1);
    private static final int MAXIMO_BYTES_PASSWORD = 72;

    private final UsuarioRepository usuarioRepository;
    private final DatosPersonalesRepository datosRepository;
    private final PasswordEncoder passwordEncoder;
    private final LimiteIntentos limiteIntentos;
    private final AuthService authService;
    private final EnvioCorreo envioCorreo;
    private final TransactionTemplate transaccion;
    private final String urlFrontend;
    // Hilos virtuales (Java 21): enviar un correo no ocupa un hilo del servidor mientras espera a Brevo
    private final ExecutorService enviador = Executors.newVirtualThreadPerTaskExecutor();

    public RecuperacionService(UsuarioRepository usuarioRepository, DatosPersonalesRepository datosRepository,
            PasswordEncoder passwordEncoder, LimiteIntentos limiteIntentos, AuthService authService,
            EnvioCorreo envioCorreo,
            PlatformTransactionManager transacciones, @Value("${app.url-frontend}") String urlFrontend) {
        this.usuarioRepository = usuarioRepository;
        this.datosRepository = datosRepository;
        this.passwordEncoder = passwordEncoder;
        this.limiteIntentos = limiteIntentos;
        this.authService = authService;
        this.envioCorreo = envioCorreo;
        this.transaccion = new TransactionTemplate(transacciones);
        this.urlFrontend = urlFrontend.endsWith("/") ? urlFrontend.substring(0, urlFrontend.length() - 1)
                : urlFrontend;
    }

    /** Paso 1. No lanza nada que dependa de si la cuenta existe (solo el límite por IP, igual para todos). */
    public void solicitar(String identificador, String ip) {
        String claveIp = "recuperar:" + ip;
        limiteIntentos.verificar(claveIp, MAXIMO_POR_IP);
        limiteIntentos.registrar(claveIp, ESPERA_IP);
        // Primero se guarda la huella (la transacción termina) y recién después se envía el correo
        Correo correo = transaccion.execute(estado -> prepararCorreo(identificador));
        if (correo != null) {
            enviador.execute(() -> envioCorreo.enviar(correo));
        }
    }

    /** El correo para esa cuenta, o null si no hay que enviar nada (no existe, desactivada, demo...). */
    private Correo prepararCorreo(String identificador) {
        String buscado = identificador.trim().toLowerCase(Locale.ROOT);
        Optional<Usuario> cuenta = NombresDeUsuario.esCorreo(buscado) ? usuarioRepository.findByEmail(buscado)
                : usuarioRepository.findByNombreUsuario(buscado);
        if (cuenta.isEmpty()) {
            return null;
        }
        Usuario usuario = cuenta.get();
        // La demo la comparten todos: nadie debe poder cambiarle la contraseña (y su correo no existe)
        if (!usuario.estaActivo() || DatosIniciales.EMAIL_DEMO.equals(usuario.getEmail())) {
            return null;
        }
        String claveCuenta = "recuperar-cuenta:" + usuario.getId();
        try {
            limiteIntentos.verificar(claveCuenta, MAXIMO_POR_CUENTA);
        } catch (DemasiadosIntentosException e) {
            return null; // sin aviso: avisar revelaría que la cuenta existe
        }
        limiteIntentos.registrar(claveCuenta, ESPERA_CUENTA);

        TokenRecuperacion.Generado token = TokenRecuperacion.generar();
        usuario.prepararRecuperacion(token.huella(), Instant.now().plus(VIGENCIA));
        String nombre = datosRepository.findByUsuarioId(usuario.getId()).map(DatosPersonales::getNombres)
                .orElse(usuario.getNombreUsuario());
        String enlace = urlFrontend + "/restablecer?token=" + token.token();
        return PlantillasCorreo.recuperacion(usuario.getEmail(), nombre, usuario.getNombreUsuario(), enlace,
                VIGENCIA.toMinutes());
    }

    /** Paso 3. El enlace sirve una sola vez: al usarlo se borra su huella. */
    @Transactional
    public void restablecer(String token, String nueva, String ip) {
        String claveIp = "restablecer:" + ip;
        limiteIntentos.verificar(claveIp, MAXIMO_POR_IP * 2);
        Instant ahora = Instant.now();
        Usuario usuario = usuarioRepository.findByTokenRecuperacion(TokenRecuperacion.huella(token.trim()))
                .filter(u -> u.recuperacionVigente(ahora))
                .filter(Usuario::estaActivo)
                .orElse(null);
        if (usuario == null) {
            limiteIntentos.registrar(claveIp, ESPERA_IP);
            throw new DatosInvalidosException(ENLACE_INVALIDO);
        }
        // BCrypt acepta hasta 72 bytes, no 72 caracteres: una tilde o una ñ ocupan 2 bytes
        if (nueva.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES_PASSWORD) {
            throw new DatosInvalidosException(
                    "La contraseña es demasiado larga: usa una más corta (las tildes y la ñ cuentan doble)");
        }
        usuario.restablecerPassword(passwordEncoder.encode(nueva));
        authService.olvidarIntentosDeLogin(usuario);
    }

    @PreDestroy
    void cerrar() {
        enviador.close();
    }
}
