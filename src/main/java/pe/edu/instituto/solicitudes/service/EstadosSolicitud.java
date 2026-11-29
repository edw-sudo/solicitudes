package pe.edu.instituto.solicitudes.service;

/** Nombres de estado tal como están guardados en la tabla estado_solicitud (Tabla 16). */
public final class EstadosSolicitud {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String EN_PROCESO = "EN_PROCESO";
    public static final String OBSERVADA = "OBSERVADA";
    public static final String ATENDIDA = "ATENDIDA";
    public static final String CERRADA = "CERRADA";

    private EstadosSolicitud() {
    }
}
