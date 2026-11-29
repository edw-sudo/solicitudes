package pe.edu.instituto.solicitudes.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.instituto.solicitudes.entity.AsignacionSolicitud;
import pe.edu.instituto.solicitudes.entity.EstadoSolicitud;
import pe.edu.instituto.solicitudes.entity.HistorialSolicitud;
import pe.edu.instituto.solicitudes.entity.Observacion;
import pe.edu.instituto.solicitudes.entity.Solicitud;
import pe.edu.instituto.solicitudes.entity.Usuario;
import pe.edu.instituto.solicitudes.repository.AsignacionSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.EstadoSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.HistorialSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.ObservacionRepository;
import pe.edu.instituto.solicitudes.repository.SolicitudRepository;
import pe.edu.instituto.solicitudes.repository.UsuarioRepository;

/**
 * Gestión administrativa de solicitudes (Sprint 3).
 * PB-09 Bandeja, PB-10 Asignar o derivar, PB-11 Actualizar estado, PB-12 Observaciones,
 * PB-13 Trazabilidad, PB-14 Cierre.
 * Cada operación deja un evento en historial_solicitud y un registro en la auditoría.
 */
@Service
public class GestionSolicitudService {

    public static final Set<String> ALCANCES = Set.of("TODAS", "MIAS", "SIN_ASIGNAR");
    private static final int MAXIMO_TEXTO = 1000;

    private final SolicitudRepository solicitudRepository;
    private final EstadoSolicitudRepository estadoRepository;
    private final HistorialSolicitudRepository historialRepository;
    private final ObservacionRepository observacionRepository;
    private final AsignacionSolicitudRepository asignacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoria;

    public GestionSolicitudService(SolicitudRepository solicitudRepository,
                                   EstadoSolicitudRepository estadoRepository,
                                   HistorialSolicitudRepository historialRepository,
                                   ObservacionRepository observacionRepository,
                                   AsignacionSolicitudRepository asignacionRepository,
                                   UsuarioRepository usuarioRepository, AuditoriaService auditoria) {
        this.solicitudRepository = solicitudRepository;
        this.estadoRepository = estadoRepository;
        this.historialRepository = historialRepository;
        this.observacionRepository = observacionRepository;
        this.asignacionRepository = asignacionRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoria = auditoria;
    }

    // ------------------------------------------------------------------ CU-14 Bandeja

    /** Bandeja con filtros. Estado TODOS: sin filtro de estado. Sin fechas: desde el inicio hasta hoy. */
    @Transactional(readOnly = true)
    public List<Solicitud> bandeja(String username, String codigo, Long idTipo, String estado,
                                   LocalDate desde, LocalDate hasta, String alcance) {
        LocalDateTime inicio = desde != null ? desde.atStartOfDay() : LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime fin = (hasta != null ? hasta : LocalDate.now()).plusDays(1).atStartOfDay();
        return solicitudRepository.bandeja(
                codigo == null ? "" : codigo.trim(),
                idTipo == null ? 0L : idTipo,
                (estado == null || "TODOS".equals(estado)) ? "" : estado.trim(),
                inicio, fin,
                ALCANCES.contains(alcance) ? alcance : "TODAS",
                username);
    }

    @Transactional(readOnly = true)
    public Solicitud obtener(Long idSolicitud) {
        return solicitudRepository.findById(idSolicitud)
                .orElseThrow(() -> new ReglaNegocioException("La solicitud no existe."));
    }

    /** Para operaciones que modifican: bloquea la fila mientras dura la transacción. */
    private Solicitud bloquear(Long idSolicitud) {
        return solicitudRepository.bloquear(idSolicitud)
                .orElseThrow(() -> new ReglaNegocioException("La solicitud no existe."));
    }

    @Transactional(readOnly = true)
    public List<Usuario> responsablesDisponibles() {
        return usuarioRepository.activosConRol(Roles.PERSONAL_ADMINISTRATIVO);
    }

    @Transactional(readOnly = true)
    public List<EstadoSolicitud> estados() {
        return estadoRepository.findAll().stream()
                .sorted((a, b) -> a.getIdEstado().compareTo(b.getIdEstado()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Observacion> observacionesDe(Long idSolicitud) {
        return observacionRepository.findBySolicitudIdSolicitudOrderByFechaRegistroAscIdObservacionAsc(idSolicitud);
    }

    @Transactional(readOnly = true)
    public List<AsignacionSolicitud> asignacionesDe(Long idSolicitud) {
        return asignacionRepository.findBySolicitudIdSolicitudOrderByFechaAsignacionAscIdAsignacionAsc(idSolicitud);
    }

    // ------------------------------------------------------------------ permisos

    /** Gestiona la solicitud quien es su responsable o el administrador. */
    public boolean puedeGestionar(Solicitud s, Usuario actor) {
        return actor.tieneRol(Roles.ADMINISTRADOR) || s.tieneResponsable(actor.getIdUsuario());
    }

    /** Asignar (PENDIENTE): cualquier personal. Derivar (EN_PROCESO): el responsable o el administrador. */
    public boolean puedeAsignar(Solicitud s, Usuario actor) {
        if (s.estaEn(EstadosSolicitud.PENDIENTE)) return true;
        return s.estaEn(EstadosSolicitud.EN_PROCESO) && puedeGestionar(s, actor);
    }

    /** Observaciones: en solicitudes abiertas, el responsable, el administrador o cualquiera si aún no hay responsable. */
    public boolean puedeObservar(Solicitud s, Usuario actor) {
        if (Boolean.TRUE.equals(s.getEstadoActual().getEsFinal())) return false;
        return s.getResponsable() == null || puedeGestionar(s, actor);
    }

    public List<String> cambiosPermitidos(Solicitud s, Usuario actor) {
        return puedeGestionar(s, actor) ? EstadosSolicitud.cambiosManuales(s.getEstadoActual().getNombre()) : List.of();
    }

    public boolean puedeCerrar(Solicitud s, Usuario actor) {
        return s.estaEn(EstadosSolicitud.ATENDIDA) && puedeGestionar(s, actor);
    }

    // ------------------------------------------------------------------ CU-15 Asignar o derivar

    /**
     * PENDIENTE: asigna el primer responsable y pasa a EN_PROCESO.
     * EN_PROCESO: deriva a otro responsable (EN_PROCESO a EN_PROCESO); el motivo es obligatorio.
     */
    @Transactional
    public Solicitud asignar(String username, Long idSolicitud, Long idDestino, String motivo) {
        Usuario actor = usuario(username);
        Solicitud s = bloquear(idSolicitud);
        if (!s.estaEn(EstadosSolicitud.PENDIENTE) && !s.estaEn(EstadosSolicitud.EN_PROCESO)) {
            throw new ReglaNegocioException("Solo se puede asignar o derivar una solicitud Pendiente o En proceso.");
        }
        if (!puedeAsignar(s, actor)) {
            throw new ReglaNegocioException("Solo el responsable actual o el administrador puede derivar la solicitud.");
        }
        if (idDestino == null) {
            throw new ReglaNegocioException("Seleccione el responsable.");
        }
        Usuario destino = usuarioRepository.findById(idDestino)
                .filter(u -> Boolean.TRUE.equals(u.getActivo()) && u.tieneRol(Roles.PERSONAL_ADMINISTRATIVO))
                .orElseThrow(() -> new ReglaNegocioException("El responsable debe ser personal administrativo activo."));
        if (s.tieneResponsable(destino.getIdUsuario())) {
            throw new ReglaNegocioException("La solicitud ya está asignada a " + destino.getNombreCompleto() + ".");
        }
        boolean derivacion = s.estaEn(EstadosSolicitud.EN_PROCESO);
        String texto = limpiar(motivo);
        if (derivacion && texto == null) {
            throw new ReglaNegocioException("Indique el motivo de la derivación.");
        }

        EstadoSolicitud enProceso = estado(EstadosSolicitud.EN_PROCESO);
        String anterior = s.getResponsable() != null ? s.getResponsable().getUsername() : null;
        s.setResponsable(destino);
        s.cambiarEstado(enProceso);
        asignacionRepository.save(new AsignacionSolicitud(s, actor, destino, texto));

        String detalle = (derivacion ? "Derivada de " + anterior + " a " : "Asignada a ") + destino.getUsername()
                + (texto != null ? ". Motivo: " + texto : "");
        historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.ASIGNACION, enProceso, actor, detalle));
        auditoria.registrar(AccionAuditoria.EDITAR, "SOLICITUD", s.getIdSolicitud(),
                s.getCodigoSeguimiento() + ": " + detalle);
        return s;
    }

    // ------------------------------------------------------------------ CU-16 Actualizar estado

    /** EN_PROCESO a OBSERVADA o ATENDIDA; OBSERVADA a EN_PROCESO. Observar exige indicar qué se debe subsanar. */
    @Transactional
    public Solicitud cambiarEstado(String username, Long idSolicitud, String nuevoEstado, String comentario) {
        Usuario actor = usuario(username);
        Solicitud s = bloquear(idSolicitud);
        if (!puedeGestionar(s, actor)) {
            throw new ReglaNegocioException("Solo el responsable de la solicitud o el administrador puede cambiar su estado.");
        }
        String actual = s.getEstadoActual().getNombre();
        if (nuevoEstado == null || !EstadosSolicitud.cambiosManuales(actual).contains(nuevoEstado)) {
            throw new ReglaNegocioException("No se permite pasar de " + s.getEstadoActual().getEtiqueta()
                    + " al estado elegido.");
        }
        String texto = limpiar(comentario);
        if (EstadosSolicitud.OBSERVADA.equals(nuevoEstado) && (texto == null || texto.length() < 10)) {
            throw new ReglaNegocioException("Indique qué debe subsanar el estudiante (mínimo 10 caracteres).");
        }

        EstadoSolicitud nuevo = estado(nuevoEstado);
        s.cambiarEstado(nuevo);
        if (EstadosSolicitud.OBSERVADA.equals(nuevoEstado)) {
            observacionRepository.save(new Observacion(s, actor, texto));
        }
        String detalle = "De " + estadoLegible(actual) + " a " + nuevo.getEtiqueta() + (texto != null ? ": " + texto : "");
        historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.CAMBIO_ESTADO, nuevo, actor, detalle));
        auditoria.registrar(AccionAuditoria.EDITAR, "SOLICITUD", s.getIdSolicitud(),
                s.getCodigoSeguimiento() + ": cambio de estado " + actual + " a " + nuevoEstado);
        return s;
    }

    // ------------------------------------------------------------------ CU-17 Registrar observación

    @Transactional
    public Observacion registrarObservacion(String username, Long idSolicitud, String descripcion) {
        Usuario actor = usuario(username);
        Solicitud s = bloquear(idSolicitud);
        if (Boolean.TRUE.equals(s.getEstadoActual().getEsFinal())) {
            throw new ReglaNegocioException("La solicitud está cerrada y no admite observaciones.");
        }
        if (!puedeObservar(s, actor)) {
            throw new ReglaNegocioException("Solo el responsable de la solicitud o el administrador puede registrar observaciones.");
        }
        String texto = limpiar(descripcion);
        if (texto == null || texto.length() < 5) {
            throw new ReglaNegocioException("Escriba la observación (mínimo 5 caracteres).");
        }
        Observacion o = observacionRepository.save(new Observacion(s, actor, texto));
        historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.OBSERVACION, s.getEstadoActual(), actor, texto));
        auditoria.registrar(AccionAuditoria.EDITAR, "SOLICITUD", s.getIdSolicitud(),
                s.getCodigoSeguimiento() + ": observación registrada");
        return o;
    }

    // ------------------------------------------------------------------ CU-19 Cerrar solicitud

    /** ATENDIDA a CERRADA: registra la fecha de cierre; después no admite cambios. */
    @Transactional
    public Solicitud cerrar(String username, Long idSolicitud, String comentario) {
        Usuario actor = usuario(username);
        Solicitud s = bloquear(idSolicitud);
        if (!s.estaEn(EstadosSolicitud.ATENDIDA)) {
            throw new ReglaNegocioException("Solo se puede cerrar una solicitud Atendida.");
        }
        if (!puedeGestionar(s, actor)) {
            throw new ReglaNegocioException("Solo el responsable de la solicitud o el administrador puede cerrarla.");
        }
        EstadoSolicitud cerrada = estado(EstadosSolicitud.CERRADA);
        s.cambiarEstado(cerrada);
        s.setFechaCierre(LocalDateTime.now());
        String texto = limpiar(comentario);
        historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.CIERRE, cerrada, actor,
                texto != null ? texto : "Cierre de la solicitud"));
        auditoria.registrar(AccionAuditoria.EDITAR, "SOLICITUD", s.getIdSolicitud(),
                s.getCodigoSeguimiento() + ": solicitud cerrada");
        return s;
    }

    // ------------------------------------------------------------------ apoyo

    public Usuario usuario(String username) {
        return usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));
    }

    private EstadoSolicitud estado(String nombre) {
        return estadoRepository.findByNombre(nombre)
                .orElseThrow(() -> new IllegalStateException("Falta el estado " + nombre + " en estado_solicitud"));
    }

    private String estadoLegible(String nombre) {
        return estadoRepository.findByNombre(nombre).map(EstadoSolicitud::getEtiqueta).orElse(nombre);
    }

    /** Recorta espacios y limita la longitud; texto vacío se trata como null. */
    private static String limpiar(String texto) {
        if (texto == null) return null;
        String t = texto.trim();
        if (t.isEmpty()) return null;
        if (t.length() > MAXIMO_TEXTO) {
            throw new ReglaNegocioException("El texto no debe superar los " + MAXIMO_TEXTO + " caracteres.");
        }
        return t;
    }
}
