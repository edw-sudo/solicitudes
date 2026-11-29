package pe.edu.instituto.solicitudes.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
