package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

/** Solicitud administrativa de un estudiante (tabla solicitud). RF-04, RF-05, RF-07, RF-08. */
@Entity
@Table(name = "solicitud")
public class Solicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud")
    private Long idSolicitud;

    @Column(name = "codigo_seguimiento", nullable = false, unique = true, length = 20)
    private String codigoSeguimiento;

    @Column(name = "descripcion", nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "fecha_cierre")
    private LocalDateTime fechaCierre;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_solicitante", nullable = false)
    private Usuario solicitante;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_tipo_solicitud", nullable = false)
    private TipoSolicitud tipoSolicitud;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_estado_actual", nullable = false)
    private EstadoSolicitud estadoActual;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_responsable")
    private Usuario responsable;

    @PrePersist
    void alCrear() {
        if (fechaRegistro == null) fechaRegistro = LocalDateTime.now();
    }

    // ---------- Métodos del diagrama de clases ----------
    public void cambiarEstado(EstadoSolicitud nuevo) { this.estadoActual = nuevo; }

    public boolean perteneceA(String username) {
        return solicitante != null && solicitante.getUsername().equals(username);
    }

    public boolean estaEn(String nombreEstado) {
        return estadoActual != null && estadoActual.getNombre().equals(nombreEstado);
    }

    public boolean tieneResponsable(Long idUsuario) {
        return responsable != null && responsable.getIdUsuario().equals(idUsuario);
    }

    /** Días desde el registro hasta el cierre (o hasta hoy si sigue abierta). */
    public long getDiasTranscurridos() {
        LocalDateTime fin = fechaCierre != null ? fechaCierre : LocalDateTime.now();
        return fechaRegistro == null ? 0 : Duration.between(fechaRegistro, fin).toDays();
    }

    // ---------- Getters y setters ----------
    public Long getIdSolicitud() { return idSolicitud; }
    public String getCodigoSeguimiento() { return codigoSeguimiento; }
    public void setCodigoSeguimiento(String codigoSeguimiento) { this.codigoSeguimiento = codigoSeguimiento; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(LocalDateTime fechaCierre) { this.fechaCierre = fechaCierre; }
    public Usuario getSolicitante() { return solicitante; }
    public void setSolicitante(Usuario solicitante) { this.solicitante = solicitante; }
    public TipoSolicitud getTipoSolicitud() { return tipoSolicitud; }
    public void setTipoSolicitud(TipoSolicitud tipoSolicitud) { this.tipoSolicitud = tipoSolicitud; }
    public EstadoSolicitud getEstadoActual() { return estadoActual; }
    public void setEstadoActual(EstadoSolicitud estadoActual) { this.estadoActual = estadoActual; }
    public Usuario getResponsable() { return responsable; }
    public void setResponsable(Usuario responsable) { this.responsable = responsable; }
}
