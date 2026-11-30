package pe.edu.instituto.solicitudes.service;

import java.io.IOException;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.instituto.solicitudes.entity.Adjunto;
import pe.edu.instituto.solicitudes.entity.EstadoSolicitud;
import pe.edu.instituto.solicitudes.entity.HistorialSolicitud;
import pe.edu.instituto.solicitudes.entity.Observacion;
import pe.edu.instituto.solicitudes.entity.Solicitud;
import pe.edu.instituto.solicitudes.entity.TipoSolicitud;
import pe.edu.instituto.solicitudes.entity.Usuario;
import pe.edu.instituto.solicitudes.repository.AdjuntoRepository;
import pe.edu.instituto.solicitudes.repository.EstadoSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.HistorialSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.ObservacionRepository;
import pe.edu.instituto.solicitudes.repository.SolicitudRepository;
import pe.edu.instituto.solicitudes.repository.TipoSolicitudRepository;
import pe.edu.instituto.solicitudes.repository.UsuarioRepository;
import pe.edu.instituto.solicitudes.web.form.SolicitudForm;

/**
 * Registro y seguimiento de solicitudes por el estudiante (Sprint 2).
 * PB-04 Registrar solicitud, PB-05 Código de seguimiento, PB-06 Adjuntar archivos,
 * PB-07 Consultar mis solicitudes, PB-08 Consultar estado actual.
 * Sprint 3: respuesta del estudiante a una observación (ciclo OBSERVADA).
 */
@Service
public class SolicitudService {

    public static final long TAMANO_MAXIMO_BYTES = 5L * 1024 * 1024;   // RF-06: 5 MB
    public static final int MAXIMO_ADJUNTOS = 3;

    private final SolicitudRepository solicitudRepository;
    private final AdjuntoRepository adjuntoRepository;
    private final HistorialSolicitudRepository historialRepository;
    private final ObservacionRepository observacionRepository;
    private final EstadoSolicitudRepository estadoRepository;
    private final TipoSolicitudRepository tipoRepository;
    private final UsuarioRepository usuarioRepository;
    private final StorageService storage;
    private final AuditoriaService auditoria;

    public SolicitudService(SolicitudRepository solicitudRepository, AdjuntoRepository adjuntoRepository,
                            HistorialSolicitudRepository historialRepository,
                            ObservacionRepository observacionRepository,
                            EstadoSolicitudRepository estadoRepository, TipoSolicitudRepository tipoRepository,
                            UsuarioRepository usuarioRepository, StorageService storage,
                            AuditoriaService auditoria) {
        this.solicitudRepository = solicitudRepository;
        this.adjuntoRepository = adjuntoRepository;
        this.historialRepository = historialRepository;
        this.observacionRepository = observacionRepository;
        this.estadoRepository = estadoRepository;
        this.tipoRepository = tipoRepository;
        this.usuarioRepository = usuarioRepository;
        this.storage = storage;
        this.auditoria = auditoria;
    }

    // ------------------------------------------------------------------ CU-11 Registrar solicitud

    /** Registra la solicitud en estado PENDIENTE, genera su código y guarda los adjuntos. */
    @Transactional
    public Solicitud registrar(String username, SolicitudForm form, List<MultipartFile> archivos) {
        Usuario estudiante = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));

        TipoSolicitud tipo = tipoRepository.findById(form.getIdTipoSolicitud())
                .filter(t -> Boolean.TRUE.equals(t.getActivo()))
                .orElseThrow(() -> new ReglaNegocioException("idTipoSolicitud",
                        "Seleccione un tipo de solicitud vigente"));

        List<ArchivoValidado> validados = validarArchivos(archivos);
        EstadoSolicitud pendiente = estado(EstadosSolicitud.PENDIENTE);

        Solicitud s = new Solicitud();
        s.setCodigoSeguimiento(siguienteCodigo());
        s.setDescripcion(form.getDescripcion().trim());
        s.setSolicitante(estudiante);
        s.setTipoSolicitud(tipo);
        s.setEstadoActual(pendiente);
        Solicitud guardada = solicitudRepository.saveAndFlush(s);

        historialRepository.save(new HistorialSolicitud(guardada, HistorialSolicitud.REGISTRO, pendiente,
                estudiante, "Registro de la solicitud " + guardada.getCodigoSeguimiento()));

        guardarAdjuntos(guardada, validados, estudiante, pendiente);

        auditoria.registrar(AccionAuditoria.CREAR, "SOLICITUD", guardada.getIdSolicitud(),
                "Registro de la solicitud " + guardada.getCodigoSeguimiento() + " (" + tipo.getNombre() + ")");
        return guardada;
    }

    // ------------------------------------------------------------------ CU-13 / CU-14 Consultas

    /** Mis solicitudes, con filtro opcional por código. */
    @Transactional(readOnly = true)
    public List<Solicitud> listarDelEstudiante(String username, String codigo) {
        return solicitudRepository.buscarDelSolicitante(username, codigo == null ? "" : codigo.trim());
    }

    /** Detalle de una solicitud propia: estado actual, datos y adjuntos. */
    @Transactional(readOnly = true)
    public Solicitud obtenerDelEstudiante(String username, Long idSolicitud) {
        Solicitud s = solicitudRepository.findById(idSolicitud)
                .orElseThrow(() -> new ReglaNegocioException("La solicitud no existe."));
        if (!s.perteneceA(username)) {
            throw new ReglaNegocioException("La solicitud no existe.");
        }
        return s;
    }

    @Transactional(readOnly = true)
    public List<Adjunto> adjuntosDe(Long idSolicitud) {
        return adjuntoRepository.findBySolicitudIdSolicitudOrderByFechaCargaAsc(idSolicitud);
    }

    @Transactional(readOnly = true)
    public List<HistorialSolicitud> historialDe(Long idSolicitud) {
        return historialRepository.findBySolicitudIdSolicitudOrderByFechaEventoAscIdHistorialAsc(idSolicitud);
    }

    /** Descarga de un adjunto: el estudiante solo los de sus solicitudes; el personal y el administrador, todos. */
    @Transactional(readOnly = true)
    public ArchivoDescargado descargarAdjunto(String username, String rol, Long idSolicitud, Long idAdjunto) {
        Adjunto a = adjuntoRepository.findById(idAdjunto)
                .orElseThrow(() -> new ReglaNegocioException("El archivo no existe."));
        Solicitud s = a.getSolicitud();
        if (!s.getIdSolicitud().equals(idSolicitud)) {
            throw new ReglaNegocioException("El archivo no existe.");
        }
        if (Roles.ESTUDIANTE.equals(rol) && !s.perteneceA(username)) {
            throw new ReglaNegocioException("El archivo no existe.");
        }
        return new ArchivoDescargado(a.getNombreArchivo(), a.getTipoArchivo(), storage.descargar(a.getUrlStorage()));
    }

    // ------------------------------------------------------------------ CU-19 Subsanar observación

    /**
     * Solicitud OBSERVADA: el estudiante responde con un comentario y/o nuevos adjuntos.
     * El estado no cambia; el responsable revisa la respuesta y la devuelve a EN_PROCESO.
     */
    @Transactional
    public Solicitud subsanar(String username, Long idSolicitud, String comentario, List<MultipartFile> archivos) {
        Solicitud s = solicitudRepository.bloquear(idSolicitud)
                .filter(x -> x.perteneceA(username))
                .orElseThrow(() -> new ReglaNegocioException("La solicitud no existe."));
        if (!s.estaEn(EstadosSolicitud.OBSERVADA)) {
            throw new ReglaNegocioException("Solo puede responder cuando la solicitud está Observada.");
        }
        Usuario estudiante = s.getSolicitante();
        String texto = comentario == null ? "" : comentario.trim();
        if (texto.length() > 1000) {
            throw new ReglaNegocioException("La respuesta no debe superar los 1000 caracteres.");
        }
        List<ArchivoValidado> validados = validarArchivos(archivos);
        if (texto.length() < 5 && validados.isEmpty()) {
            throw new ReglaNegocioException("Escriba su respuesta (mínimo 5 caracteres) o adjunte al menos un archivo.");
        }
        if (!texto.isEmpty()) {
            observacionRepository.save(new Observacion(s, estudiante, texto));
            historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.OBSERVACION, s.getEstadoActual(),
                    estudiante, "Respuesta del estudiante: " + texto));
        }
        guardarAdjuntos(s, validados, estudiante, s.getEstadoActual());
        auditoria.registrar(AccionAuditoria.EDITAR, "SOLICITUD", s.getIdSolicitud(),
                s.getCodigoSeguimiento() + ": respuesta del estudiante a la observación");
        return s;
    }

    @Transactional(readOnly = true)
    public List<Observacion> observacionesDe(Long idSolicitud) {
        return observacionRepository.findBySolicitudIdSolicitudOrderByFechaRegistroAscIdObservacionAsc(idSolicitud);
    }

    @Transactional(readOnly = true)
    public List<TipoSolicitud> tiposVigentes() {
        return tipoRepository.findByActivoTrueOrderByNombreAsc();
    }

    // ------------------------------------------------------------------ reglas

    /** CU-11 / PB-05: código SOL-AAAA-NNNN, correlativo por año. */
    private String siguienteCodigo() {
        String prefijo = "SOL-" + Year.now().getValue() + "-";
        String ultimo = solicitudRepository.ultimoCodigo(prefijo);
        int siguiente = 1;
        if (ultimo != null) {
            try {
                siguiente = Integer.parseInt(ultimo.substring(prefijo.length())) + 1;
            } catch (NumberFormatException e) {
                siguiente = 1;
            }
        }
        return prefijo + String.format(Locale.ROOT, "%04d", siguiente);
    }

    /** Sube cada archivo a Storage y registra el adjunto y su evento; si algo falla, borra lo ya subido. */
    private void guardarAdjuntos(Solicitud s, List<ArchivoValidado> validados, Usuario usuario, EstadoSolicitud estado) {
        List<String> subidos = new ArrayList<>();
        try {
            for (ArchivoValidado a : validados) {
                String ruta = s.getCodigoSeguimiento() + "/" + UUID.randomUUID() + "." + a.extension();
                storage.subir(ruta, a.contenido(), a.tipo());
                subidos.add(ruta);
                adjuntoRepository.save(new Adjunto(s, a.nombre(), ruta, a.tipo(), a.contenido().length, usuario));
                historialRepository.save(new HistorialSolicitud(s, HistorialSolicitud.ADJUNTO, estado,
                        usuario, "Adjunto: " + a.nombre()));
            }
        } catch (RuntimeException e) {
            subidos.forEach(storage::eliminarSilencioso);
            throw e;
        }
    }

    private EstadoSolicitud estado(String nombre) {
        return estadoRepository.findByNombre(nombre)
                .orElseThrow(() -> new IllegalStateException("Falta el estado " + nombre
                        + " en la tabla estado_solicitud (ejecute docs/sql/sprint2_solicitudes.sql)"));
    }

    /** CU-12 Adjuntar archivos (RF-06): hasta 3 archivos PDF, JPG o PNG de máximo 5 MB; el tipo se verifica por su contenido. */
    private List<ArchivoValidado> validarArchivos(List<MultipartFile> archivos) {
        List<ArchivoValidado> validos = new ArrayList<>();
        if (archivos == null) return validos;
        for (MultipartFile f : archivos) {
            if (f == null || f.isEmpty()) continue;
            String nombre = nombreSeguro(f.getOriginalFilename());
            if (f.getSize() > TAMANO_MAXIMO_BYTES) {
                throw new ReglaNegocioException("archivos", "«" + nombre + "» supera el tamaño máximo de 5 MB");
            }
            byte[] contenido;
            try {
                contenido = f.getBytes();
            } catch (IOException e) {
                throw new ReglaNegocioException("archivos", "No se pudo leer el archivo «" + nombre + "»");
            }
            String tipo = tipoPorContenido(contenido);
            String extension = extension(nombre);
            boolean coincide = ("application/pdf".equals(tipo) && extension.equals("pdf"))
                    || ("image/png".equals(tipo) && extension.equals("png"))
                    || ("image/jpeg".equals(tipo) && (extension.equals("jpg") || extension.equals("jpeg")));
            if (!coincide) {
                throw new ReglaNegocioException("archivos",
                        "«" + nombre + "» no es un PDF, JPG o PNG válido");
            }
            validos.add(new ArchivoValidado(nombre, tipo, "jpeg".equals(extension) ? "jpg" : extension, contenido));
        }
        if (validos.size() > MAXIMO_ADJUNTOS) {
            throw new ReglaNegocioException("archivos", "Puede adjuntar como máximo " + MAXIMO_ADJUNTOS + " archivos");
        }
        return validos;
    }

    /** Firma de los primeros bytes: %PDF, PNG o JPEG. */
    private static String tipoPorContenido(byte[] b) {
        if (b.length >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') return "application/pdf";
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        return null;
    }

    private static String extension(String nombre) {
        int i = nombre.lastIndexOf('.');
        return i < 0 ? "" : nombre.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    /** Quita rutas y caracteres de control del nombre original y lo limita a 255 caracteres. */
    private static String nombreSeguro(String original) {
        String n = original == null ? "archivo" : original;
        n = n.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (n.isEmpty()) n = "archivo";
        return n.length() > 255 ? n.substring(n.length() - 255) : n;
    }

    private record ArchivoValidado(String nombre, String tipo, String extension, byte[] contenido) {
    }

    /** Contenido de un adjunto listo para enviarlo al navegador. */
    public record ArchivoDescargado(String nombre, String tipo, byte[] contenido) {
    }
}
