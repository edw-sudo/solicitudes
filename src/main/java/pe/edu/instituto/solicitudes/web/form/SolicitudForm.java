package pe.edu.instituto.solicitudes.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos del formulario Registrar solicitud (CU-11). Los archivos llegan aparte (multipart). */
public class SolicitudForm {

    @NotNull(message = "Seleccione el tipo de solicitud")
    private Long idTipoSolicitud;

    @NotBlank(message = "Describa su solicitud")
    @Size(min = 10, max = 2000, message = "La descripción debe tener entre 10 y 2000 caracteres")
    private String descripcion;

    public Long getIdTipoSolicitud() { return idTipoSolicitud; }
    public void setIdTipoSolicitud(Long idTipoSolicitud) { this.idTipoSolicitud = idTipoSolicitud; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
