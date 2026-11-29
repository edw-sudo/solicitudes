package pe.edu.instituto.solicitudes.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.instituto.solicitudes.entity.EstadoSolicitud;

public interface EstadoSolicitudRepository extends JpaRepository<EstadoSolicitud, Long> {

    Optional<EstadoSolicitud> findByNombre(String nombre);
}
