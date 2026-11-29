package pe.edu.instituto.solicitudes.web.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.instituto.solicitudes.entity.Solicitud;
import pe.edu.instituto.solicitudes.entity.Usuario;
import pe.edu.instituto.solicitudes.service.GestionSolicitudService;
import pe.edu.instituto.solicitudes.service.ReglaNegocioException;
import pe.edu.instituto.solicitudes.service.SolicitudService;
import pe.edu.instituto.solicitudes.service.SolicitudService.ArchivoDescargado;
import pe.edu.instituto.solicitudes.service.TipoSolicitudService;

/**
 * Gestión administrativa de solicitudes (Sprint 3: CU-14 a CU-19).
 * PERSONAL_ADMINISTRATIVO y ADMINISTRADOR (ver SecurityConfig: /administrativo/**).
 */
@Controller
@RequestMapping("/administrativo/solicitudes")
public class BandejaController {

    private final GestionSolicitudService gestion;
    private final SolicitudService solicitudService;
    private final TipoSolicitudService tipoService;

    public BandejaController(GestionSolicitudService gestion, SolicitudService solicitudService,
                             TipoSolicitudService tipoService) {
        this.gestion = gestion;
        this.solicitudService = solicitudService;
        this.tipoService = tipoService;
    }

    /** CU-14 Revisar bandeja (PB-09). Por defecto muestra las solicitudes abiertas. */
    @GetMapping
    public String bandeja(@RequestParam(defaultValue = "") String codigo,
                          @RequestParam(required = false) Long tipo,
                          @RequestParam(defaultValue = "ABIERTAS") String estado,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                          @RequestParam(defaultValue = "TODAS") String alcance,
                          Authentication auth, Model model) {
        model.addAttribute("solicitudes",
                gestion.bandeja(auth.getName(), codigo, tipo, estado, desde, hasta, alcance));
        model.addAttribute("tipos", tipoService.listar());
        model.addAttribute("estados", gestion.estados());
        model.addAttribute("codigo", codigo.trim());
        model.addAttribute("tipo", tipo);
        model.addAttribute("estado", estado);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("alcance", alcance);
        return "administrativo/solicitudes/bandeja";
    }

    /** Detalle con las acciones permitidas y la trazabilidad completa (CU-18, PB-13). */
    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Authentication auth, Model model, RedirectAttributes flash) {
        Solicitud s;
        try {
            s = gestion.obtener(id);
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/administrativo/solicitudes";
        }
        Usuario actor = gestion.usuario(auth.getName());
        model.addAttribute("s", s);
        model.addAttribute("adjuntos", solicitudService.adjuntosDe(id));
        model.addAttribute("historial", solicitudService.historialDe(id));
        model.addAttribute("observaciones", gestion.observacionesDe(id));
        model.addAttribute("asignaciones", gestion.asignacionesDe(id));
        model.addAttribute("responsables", gestion.responsablesDisponibles());
        model.addAttribute("estados", gestion.estados());
        model.addAttribute("puedeAsignar", gestion.puedeAsignar(s, actor));
        model.addAttribute("cambiosPermitidos", gestion.cambiosPermitidos(s, actor));
        model.addAttribute("puedeObservar", gestion.puedeObservar(s, actor));
        model.addAttribute("puedeCerrar", gestion.puedeCerrar(s, actor));
        return "administrativo/solicitudes/detalle";
    }

    /** CU-15 Asignar o derivar (PB-10). */
    @PostMapping("/{id}/asignar")
    public String asignar(@PathVariable Long id, @RequestParam(required = false) Long idResponsable,
                          @RequestParam(defaultValue = "") String motivo,
                          Authentication auth, RedirectAttributes flash) {
        return ejecutar(id, flash, () -> {
            Solicitud s = gestion.asignar(auth.getName(), id, idResponsable, motivo);
            return "Solicitud asignada a " + s.getResponsable().getNombreCompleto() + ".";
        });
    }

    /** CU-16 Actualizar estado (PB-11). */
    @PostMapping("/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, @RequestParam(defaultValue = "") String nuevoEstado,
                                @RequestParam(defaultValue = "") String comentario,
                                Authentication auth, RedirectAttributes flash) {
        return ejecutar(id, flash, () -> {
            Solicitud s = gestion.cambiarEstado(auth.getName(), id, nuevoEstado, comentario);
            return "Estado actualizado a " + s.getEstadoActual().getEtiqueta() + ".";
        });
    }

    /** CU-17 Registrar observación (PB-12). */
    @PostMapping("/{id}/observaciones")
    public String observar(@PathVariable Long id, @RequestParam(defaultValue = "") String descripcion,
                           Authentication auth, RedirectAttributes flash) {
        return ejecutar(id, flash, () -> {
            gestion.registrarObservacion(auth.getName(), id, descripcion);
            return "Observación registrada.";
        });
    }

    /** CU-19 Cerrar solicitud (PB-14). */
    @PostMapping("/{id}/cerrar")
    public String cerrar(@PathVariable Long id, @RequestParam(defaultValue = "") String comentario,
                         Authentication auth, RedirectAttributes flash) {
        return ejecutar(id, flash, () -> {
            gestion.cerrar(auth.getName(), id, comentario);
            return "Solicitud cerrada.";
        });
    }

    /** Descarga de adjuntos por el personal (el bucket de Storage es privado). */
    @GetMapping("/{id}/adjuntos/{idAdjunto}")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id, @PathVariable Long idAdjunto, Authentication auth) {
        try {
            ArchivoDescargado a = solicitudService.descargarAdjunto(auth.getName(),
                    UsuarioActualAdvice.rolDe(auth), id, idAdjunto);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(a.tipo()))
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename(a.nombre(), StandardCharsets.UTF_8).build().toString())
                    .body(a.contenido());
        } catch (ReglaNegocioException e) {
            return ResponseEntity.notFound().build();
        }
    }

    private interface Accion {
        String ejecutar();
    }

    /** Ejecuta la acción y vuelve al detalle con el mensaje de éxito o de error. */
    private String ejecutar(Long id, RedirectAttributes flash, Accion accion) {
        try {
            flash.addFlashAttribute("ok", accion.ejecutar());
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/administrativo/solicitudes/" + id;
    }
}
