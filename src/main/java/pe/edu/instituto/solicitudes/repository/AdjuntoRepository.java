package pe.edu.instituto.solicitudes.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.instituto.solicitudes.entity.Adjunto;

public interface AdjuntoRepository extends JpaRepository<Adjunto, Long> {

    List<Adjunto> findBySolicitudIdSolicitudOrderByFechaCargaAsc(Long idSolicitud);
}
