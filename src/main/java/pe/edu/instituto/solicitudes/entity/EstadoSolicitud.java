package pe.edu.instituto.solicitudes.entity;

import jakarta.persistence.*;

/** Catálogo de estados de la solicitud (tabla estado_solicitud, Tabla 16). */
@Entity
@Table(name = "estado_solicitud")
public class EstadoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado")
    private Long idEstado;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "es_final", nullable = false)
    private Boolean esFinal = false;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    public Long getIdEstado() { return idEstado; }
    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public Boolean getEsFinal() { return esFinal; }
    public Boolean getActivo() { return activo; }

    /** Nombre para mostrar: EN_PROCESO -> "En proceso". */
    public String getEtiqueta() {
        if (nombre == null || nombre.isEmpty()) return "";
        String t = nombre.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }
}
