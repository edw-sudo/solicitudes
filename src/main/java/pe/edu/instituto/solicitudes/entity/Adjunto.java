package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Archivo de soporte de una solicitud (tabla adjunto). El archivo está en Supabase Storage. RF-06. */
@Entity
@Table(name = "adjunto")
public class Adjunto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_adjunto")
    private Long idAdjunto;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private Solicitud solicitud;

    @Column(name = "nombre_archivo", nullable = false, length = 255)
    private String nombreArchivo;

    /** Ruta del objeto dentro del bucket (no es una URL pública: el bucket es privado). */
    @Column(name = "url_storage", nullable = false, columnDefinition = "TEXT")
    private String urlStorage;

    @Column(name = "tipo_archivo", nullable = false, length = 100)
    private String tipoArchivo;

    @Column(name = "tamano_bytes", nullable = false)
    private Long tamanoBytes;

    @Column(name = "fecha_carga", nullable = false, updatable = false)
    private LocalDateTime fechaCarga;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "id_usuario_carga", nullable = false)
    private Usuario usuarioCarga;

    protected Adjunto() {
    }

    public Adjunto(Solicitud solicitud, String nombreArchivo, String urlStorage, String tipoArchivo,
                   long tamanoBytes, Usuario usuarioCarga) {
        this.solicitud = solicitud;
        this.nombreArchivo = nombreArchivo;
        this.urlStorage = urlStorage;
        this.tipoArchivo = tipoArchivo;
        this.tamanoBytes = tamanoBytes;
        this.usuarioCarga = usuarioCarga;
    }

    @PrePersist
    void alCrear() {
        if (fechaCarga == null) fechaCarga = LocalDateTime.now();
    }

    /** Tamaño legible: 245 KB, 1.2 MB. */
    public String getTamanoLegible() {
        if (tamanoBytes == null) return "";
        if (tamanoBytes < 1024 * 1024) return Math.max(1, Math.round(tamanoBytes / 1024.0)) + " KB";
        return String.format(java.util.Locale.ROOT, "%.1f MB", tamanoBytes / (1024.0 * 1024.0));
    }

    public Long getIdAdjunto() { return idAdjunto; }
    public Solicitud getSolicitud() { return solicitud; }
    public String getNombreArchivo() { return nombreArchivo; }
    public String getUrlStorage() { return urlStorage; }
    public String getTipoArchivo() { return tipoArchivo; }
    public Long getTamanoBytes() { return tamanoBytes; }
    public LocalDateTime getFechaCarga() { return fechaCarga; }
    public Usuario getUsuarioCarga() { return usuarioCarga; }
}
