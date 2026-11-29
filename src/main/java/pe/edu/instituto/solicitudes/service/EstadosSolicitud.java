package pe.edu.instituto.solicitudes.service;

import java.util.List;
import java.util.Map;

/** Nombres de estado tal como están guardados en la tabla estado_solicitud y sus transiciones (Tabla 16). */
public final class EstadosSolicitud {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String EN_PROCESO = "EN_PROCESO";
    public static final String OBSERVADA = "OBSERVADA";
    public static final String ATENDIDA = "ATENDIDA";
    public static final String CERRADA = "CERRADA";

    /**
     * Transiciones permitidas del ciclo de vida (Tabla 16).
     * PENDIENTE pasa a EN_PROCESO solo al asignar un responsable; EN_PROCESO a EN_PROCESO es la derivación;
     * ATENDIDA pasa a CERRADA solo con el cierre formal.
     */
    public static final Map<String, List<String>> TRANSICIONES = Map.of(
            PENDIENTE, List.of(EN_PROCESO),
            EN_PROCESO, List.of(EN_PROCESO, OBSERVADA, ATENDIDA),
            OBSERVADA, List.of(EN_PROCESO),
            ATENDIDA, List.of(CERRADA),
            CERRADA, List.of());

    private EstadosSolicitud() {
    }

    public static boolean permite(String origen, String destino) {
        return TRANSICIONES.getOrDefault(origen, List.of()).contains(destino);
    }

    /** Estados a los que se llega con "Cambiar estado" (sin la asignación, la derivación ni el cierre). */
    public static List<String> cambiosManuales(String origen) {
        return TRANSICIONES.getOrDefault(origen, List.of()).stream()
                .filter(d -> !d.equals(origen) && !d.equals(CERRADA) && !PENDIENTE.equals(origen))
                .toList();
    }
}
