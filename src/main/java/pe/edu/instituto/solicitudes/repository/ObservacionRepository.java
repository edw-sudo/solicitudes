package pe.edu.instituto.solicitudes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.instituto.solicitudes.entity.Observacion;

public interface ObservacionRepository extends JpaRepository<Observacion, Long> {

    List<Observacion> findBySolicitudIdSolicitudOrderByFechaRegistroAscIdObservacionAsc(Long idSolicitud);
}
