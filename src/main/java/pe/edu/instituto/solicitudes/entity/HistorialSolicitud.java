package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Immutable;

/** Evento de la trazabilidad de una solicitud (tabla historial_solicitud). Solo se inserta. */
@Entity
@Immutable
@Table(name = "historial_solicitud")
public class HistorialSolicitud {

    /** Valores permitidos por el CHECK de la tabla. */
    public static final String REGISTRO = "REGISTRO";
    public static final String ASIGNACION = "ASIGNACION";
    public static final String CAMBIO_ESTADO = "CAMBIO_ESTADO";
    public static final String OBSERVACION = "OBSERVACION";
    public static final String ADJUNTO = "ADJUNTO";
    public static final String CIERRE = "CIERRE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_historial")
    private Long idHistorial;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private Solicitud solicitud;

    @Column(name = "tipo_evento", nullable = false, length = 30)
    private String tipoEvento;

    /** Estado de la solicitud en el momento del evento. */
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_estado", nullable = false)
    private EstadoSolicitud estado;

    /** Usuario que realizó el evento. */
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_responsable", nullable = false)
    private Usuario usuario;

    @Column(name = "fecha_evento", nullable = false, updatable = false)
    private LocalDateTime fechaEvento;

    @Column(name = "observacion", columnDefinition = "TEXT")
    private String observacion;

    protected HistorialSolicitud() {
    }

    public HistorialSolicitud(Solicitud solicitud, String tipoEvento, EstadoSolicitud estado,
                              Usuario usuario, String observacion) {
        this.solicitud = solicitud;
        this.tipoEvento = tipoEvento;
        this.estado = estado;
        this.usuario = usuario;
        this.observacion = observacion;
        this.fechaEvento = LocalDateTime.now();
    }

    /** Nombre para mostrar del evento. */
    public String getEventoLegible() {
        return switch (tipoEvento) {
            case REGISTRO -> "Registro";
            case ASIGNACION -> "Asignación";
            case CAMBIO_ESTADO -> "Cambio de estado";
            case OBSERVACION -> "Observación";
            case ADJUNTO -> "Adjunto";
            case CIERRE -> "Cierre";
            default -> tipoEvento;
        };
    }

    public Long getIdHistorial() { return idHistorial; }
    public Solicitud getSolicitud() { return solicitud; }
    public String getTipoEvento() { return tipoEvento; }
    public EstadoSolicitud getEstado() { return estado; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getFechaEvento() { return fechaEvento; }
    public String getObservacion() { return observacion; }
}
