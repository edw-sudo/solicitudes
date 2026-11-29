package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Observación de atención registrada sobre una solicitud (tabla observacion). RF-12. */
@Entity
@Table(name = "observacion")
public class Observacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_observacion")
    private Long idObservacion;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private Solicitud solicitud;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "descripcion", nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    protected Observacion() {
    }

    public Observacion(Solicitud solicitud, Usuario usuario, String descripcion) {
        this.solicitud = solicitud;
        this.usuario = usuario;
        this.descripcion = descripcion;
    }

    @PrePersist
    void alCrear() {
        if (fechaRegistro == null) fechaRegistro = LocalDateTime.now();
    }

    public Long getIdObservacion() { return idObservacion; }
    public Solicitud getSolicitud() { return solicitud; }
    public Usuario getUsuario() { return usuario; }
    public String getDescripcion() { return descripcion; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
}
