package pe.edu.instituto.solicitudes.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.instituto.solicitudes.entity.Solicitud;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    /** CU-12 Consultar mis solicitudes: solo las del estudiante conectado, la más reciente primero. */
    @Query("""
           SELECT s FROM Solicitud s
           WHERE s.solicitante.username = :username
             AND (:codigo = '' OR UPPER(s.codigoSeguimiento) LIKE CONCAT('%', UPPER(:codigo), '%'))
           ORDER BY s.fechaRegistro DESC
           """)
    List<Solicitud> buscarDelSolicitante(@Param("username") String username, @Param("codigo") String codigo);

    Optional<Solicitud> findByCodigoSeguimiento(String codigoSeguimiento);

    /** Último código del año, para generar el siguiente correlativo SOL-AAAA-NNNN. */
    @Query("""
           SELECT MAX(s.codigoSeguimiento) FROM Solicitud s
           WHERE s.codigoSeguimiento LIKE CONCAT(:prefijo, '%')
           """)
    String ultimoCodigo(@Param("prefijo") String prefijo);

    /**
     * CU-14 Bandeja administrativa (PB-09): filtros por código, tipo, estado, rango de fechas y responsable.
     * tipo = 0L: todos; estado = '': todos, 'ABIERTAS': los que no son finales; alcance: TODAS, MIAS o SIN_ASIGNAR.
     * La más antigua primero, para atender en orden de llegada.
     */
    @Query("""
           SELECT s FROM Solicitud s LEFT JOIN s.responsable r
           WHERE (:codigo = '' OR UPPER(s.codigoSeguimiento) LIKE CONCAT('%', UPPER(:codigo), '%'))
             AND (:tipo = 0L OR s.tipoSolicitud.idTipoSolicitud = :tipo)
             AND (:estado = ''
                  OR (:estado = 'ABIERTAS' AND s.estadoActual.esFinal = false)
                  OR s.estadoActual.nombre = :estado)
             AND s.fechaRegistro >= :desde
             AND s.fechaRegistro < :hasta
             AND (:alcance = 'TODAS'
                  OR (:alcance = 'MIAS' AND r.username = :username)
                  OR (:alcance = 'SIN_ASIGNAR' AND r IS NULL))
           ORDER BY s.fechaRegistro ASC
           """)
    List<Solicitud> bandeja(@Param("codigo") String codigo,
                            @Param("tipo") Long tipo,
                            @Param("estado") String estado,
                            @Param("desde") LocalDateTime desde,
                            @Param("hasta") LocalDateTime hasta,
                            @Param("alcance") String alcance,
                            @Param("username") String username);

    /**
     * Lee la solicitud bloqueando su fila hasta el fin de la transacción (SELECT ... FOR UPDATE).
     * Evita que dos operaciones simultáneas (por ejemplo, un doble clic) cambien la misma solicitud a la vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Solicitud s WHERE s.idSolicitud = :id")
    Optional<Solicitud> bloquear(@Param("id") Long id);
}
