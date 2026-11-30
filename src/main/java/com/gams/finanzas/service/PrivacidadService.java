package com.gams.finanzas.service;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gams.finanzas.config.DatosIniciales;
import com.gams.finanzas.dto.MisDatosResponse;
import com.gams.finanzas.dto.MovimientoResponse;
import com.gams.finanzas.dto.UsuarioResponse;
import com.gams.finanzas.entity.ActividadDiaria;
import com.gams.finanzas.entity.Usuario;
import com.gams.finanzas.exception.ConflictoException;
import com.gams.finanzas.exception.DatosInvalidosException;
import com.gams.finanzas.exception.RecursoNoEncontradoException;
import com.gams.finanzas.repository.ActividadDiariaRepository;
import com.gams.finanzas.repository.MovimientoRepository;
import com.gams.finanzas.repository.RegistroAccesoRepository;
import com.gams.finanzas.repository.UsuarioRepository;

/**
 * Privacidad de cada persona sobre sus propios datos (Ley N.° 29733 de Protección de Datos Personales):
 * aceptar la política, descargar todo lo que la app guarda de ella y eliminar su cuenta.
 */
@Service
public class PrivacidadService {

    private static final Logger log = LoggerFactory.getLogger(PrivacidadService.class);

    public static final String POLITICA_CAMBIO =
            "La política de privacidad se actualizó: recarga la página y revísala de nuevo";

    // Contraseñas equivocadas al confirmar la eliminación: tras 5, se espera 15 minutos
    // (si alguien tomó una sesión abierta, no puede probar contraseñas sin parar)
    private static final int MAXIMO_INTENTOS = 5;
    private static final Duration ESPERA = Duration.ofMinutes(15);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final LimiteIntentos limiteIntentos;
    private final PerfilService perfilService;
    private final MovimientoRepository movimientoRepository;
    private final RecurrenteService recurrenteService;
    private final PresupuestoService presupuestoService;
    private final MetaAhorroService metaService;
    private final RegistroAccesoRepository registroAccesoRepository;
    private final ActividadDiariaRepository actividadRepository;

    public PrivacidadService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            LimiteIntentos limiteIntentos, PerfilService perfilService, MovimientoRepository movimientoRepository,
            RecurrenteService recurrenteService, PresupuestoService presupuestoService, MetaAhorroService metaService,
            RegistroAccesoRepository registroAccesoRepository, ActividadDiariaRepository actividadRepository) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.limiteIntentos = limiteIntentos;
        this.perfilService = perfilService;
        this.movimientoRepository = movimientoRepository;
        this.recurrenteService = recurrenteService;
        this.presupuestoService = presupuestoService;
        this.metaService = metaService;
        this.registroAccesoRepository = registroAccesoRepository;
        this.actividadRepository = actividadRepository;
    }

    /** Solo se acepta la versión vigente: si el frontend mostraba otra, la persona no leyó la que rige. */
    @Transactional
    public UsuarioResponse aceptarPolitica(Long usuarioId, String version) {
        if (!PoliticaPrivacidad.esVigente(version)) {
            throw new ConflictoException(POLITICA_CAMBIO);
        }
        Usuario usuario = buscar(usuarioId);
        if (!usuario.aceptoPolitica(PoliticaPrivacidad.VERSION)) {
            usuario.aceptarPolitica(PoliticaPrivacidad.VERSION, Instant.now());
        }
        return UsuarioResponse.desde(usuario);
    }

    /**
     * Todo lo de la persona. Los movimientos se leen directo de la base (no con MovimientoService.listar, que
     * además registra los automáticos pendientes): descargar los datos no debe cambiarlos.
     */
    @Transactional
    public MisDatosResponse misDatos(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        MisDatosResponse.Cuenta cuenta = new MisDatosResponse.Cuenta(usuario.getNombreUsuario(), usuario.getEmail(),
                usuario.getRol().getNombre(), usuario.getEstado().name(), usuario.getFechaCreacion(),
                usuario.getUltimoAcceso(), usuario.getVersionPolitica(), usuario.getFechaAceptacionPolitica());
        return new MisDatosResponse(Instant.now(), cuenta, perfilService.obtener(usuarioId),
                movimientoRepository.findByUsuarioIdOrderByFechaDescIdDesc(usuarioId).stream()
                        .map(MovimientoResponse::desde).toList(),
                recurrenteService.listar(usuarioId),
                presupuestoService.listar(usuarioId),
                metaService.listar(usuarioId),
                registroAccesoRepository.findByUsuarioIdOrderByIdDesc(usuarioId).stream()
                        .map(a -> new MisDatosResponse.Acceso(a.getFechaCreacion(), a.isExitoso(), a.getMotivo().name()))
                        .toList(),
                actividadRepository.findByUsuarioIdOrderByFechaAsc(usuarioId).stream()
                        .map(ActividadDiaria::getFecha).toList());
    }

    /**
     * Elimina la cuenta DEFINITIVAMENTE con todos sus datos (ON DELETE CASCADE en la base). Pide la contraseña:
     * una sesión abierta en otro equipo no basta para borrarlo todo.
     */
    @Transactional
    public void eliminarCuenta(Long usuarioId, String password) {
        Usuario usuario = buscar(usuarioId);
        String motivo = motivoNoEliminable(usuario);
        if (motivo != null) {
            throw new ConflictoException(motivo);
        }
        String claveIntentos = "eliminar-cuenta:" + usuarioId;
        limiteIntentos.verificar(claveIntentos, MAXIMO_INTENTOS);
        if (!passwordEncoder.matches(password, usuario.getPassword())) {
            limiteIntentos.registrar(claveIntentos, ESPERA);
            // 400 y no 401: la sesión sigue siendo válida, solo se equivocó de contraseña
            throw new DatosInvalidosException("La contraseña no es correcta");
        }
        limiteIntentos.olvidar(claveIntentos);
        usuarioRepository.delete(usuario);
        log.info("La cuenta {} se eliminó a pedido de su dueño", usuarioId);
    }

    /**
     * null si la persona puede eliminar su cuenta; si no, el motivo (PerfilService lo envía para mostrarlo).
     * - La cuenta demo la comparten todos los visitantes: si alguien la borra, nadie más podría probar la app.
     * - Un administrador no se elimina a sí mismo: podría quedar la app sin nadie que la gestione.
     */
    public static String motivoNoEliminable(Usuario usuario) {
        if (DatosIniciales.EMAIL_DEMO.equals(usuario.getEmail())) {
            return "La cuenta demo la comparten todos los visitantes, por eso no se puede eliminar.";
        }
        if (usuario.esAdministrador()) {
            return "Un administrador no puede eliminar su propia cuenta: otro administrador puede hacerlo desde "
                    + "Administración.";
        }
        return null;
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario " + id + " no existe"));
    }
}
