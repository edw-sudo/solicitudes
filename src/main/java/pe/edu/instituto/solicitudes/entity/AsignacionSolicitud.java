package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Asignación o derivación de una solicitud a un responsable (tabla asignacion_solicitud). RF-10. */
@Entity
@Table(name = "asignacion_solicitud")
public class AsignacionSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_asignacion")
    private Long idAsignacion;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private Solicitud solicitud;

    /** Quien asigna o deriva. */
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_origen", nullable = false)
    private Usuario usuarioOrigen;

    /** Nuevo responsable. */
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_destino", nullable = false)
    private Usuario usuarioDestino;

    @Column(name = "fecha_asignacion", nullable = false, updatable = false)
    private LocalDateTime fechaAsignacion;

    @Column(name = "motivo", columnDefinition = "TEXT")
    private String motivo;

    protected AsignacionSolicitud() {
    }

    public AsignacionSolicitud(Solicitud solicitud, Usuario usuarioOrigen, Usuario usuarioDestino, String motivo) {
        this.solicitud = solicitud;
        this.usuarioOrigen = usuarioOrigen;
        this.usuarioDestino = usuarioDestino;
        this.motivo = motivo;
    }

    @PrePersist
    void alCrear() {
        if (fechaAsignacion == null) fechaAsignacion = LocalDateTime.now();
    }

    public Long getIdAsignacion() { return idAsignacion; }
    public Solicitud getSolicitud() { return solicitud; }
    public Usuario getUsuarioOrigen() { return usuarioOrigen; }
    public Usuario getUsuarioDestino() { return usuarioDestino; }
    public LocalDateTime getFechaAsignacion() { return fechaAsignacion; }
    public String getMotivo() { return motivo; }
}
