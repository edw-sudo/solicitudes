package pe.edu.instituto.solicitudes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.instituto.solicitudes.entity.AsignacionSolicitud;

public interface AsignacionSolicitudRepository extends JpaRepository<AsignacionSolicitud, Long> {

    List<AsignacionSolicitud> findBySolicitudIdSolicitudOrderByFechaAsignacionAscIdAsignacionAsc(Long idSolicitud);
}
