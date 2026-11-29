package pe.edu.instituto.solicitudes.web.controller;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.instituto.solicitudes.entity.Solicitud;
import pe.edu.instituto.solicitudes.service.ReglaNegocioException;
import pe.edu.instituto.solicitudes.service.SolicitudService;
import pe.edu.instituto.solicitudes.service.SolicitudService.ArchivoDescargado;
import pe.edu.instituto.solicitudes.web.form.SolicitudForm;

/**
 * Registro y seguimiento de solicitudes por el estudiante (Sprint 2: CU-11 a CU-13)
 * y respuesta a observaciones (Sprint 3: CU-18).
 * Solo ESTUDIANTE (ver SecurityConfig: /estudiante/**).
 */
@Controller
@RequestMapping("/estudiante/solicitudes")
public class EstudianteSolicitudController {

    private final SolicitudService solicitudService;

    public EstudianteSolicitudController(SolicitudService solicitudService) {
        this.solicitudService = solicitudService;
    }

    /** CU-12 Consultar mis solicitudes (PB-07), con búsqueda por código. */
    @GetMapping
    public String listar(@RequestParam(value = "codigo", required = false) String codigo,
                         Authentication auth, Model model) {
        model.addAttribute("solicitudes", solicitudService.listarDelEstudiante(auth.getName(), codigo));
        model.addAttribute("codigo", codigo == null ? "" : codigo.trim());
        return "estudiante/solicitudes/lista";
    }

    /** CU-11 Registrar solicitud (PB-04): formulario. */
    @GetMapping("/nueva")
    public String nueva(Model model) {
        model.addAttribute("form", new SolicitudForm());
        prepararFormulario(model);
        return "estudiante/solicitudes/nueva";
    }

    /** CU-11 Registrar solicitud (PB-04, PB-05, PB-06). */
    @PostMapping("/nueva")
    public String registrar(@Valid @ModelAttribute("form") SolicitudForm form, BindingResult result,
                            @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos,
                            Authentication auth, Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                Solicitud s = solicitudService.registrar(auth.getName(), form, archivos);
                flash.addFlashAttribute("ok", "Solicitud registrada. Su código de seguimiento es "
                        + s.getCodigoSeguimiento() + ".");
                return "redirect:/estudiante/solicitudes/" + s.getIdSolicitud();
            } catch (ReglaNegocioException e) {
                if ("archivos".equals(e.getCampo())) {
                    model.addAttribute("errorArchivos", e.getMessage());
                } else if (e.getCampo() != null) {
                    result.rejectValue(e.getCampo(), "regla", e.getMessage());
                } else {
                    result.reject("regla", e.getMessage());
                }
            }
        }
        prepararFormulario(model);
        return "estudiante/solicitudes/nueva";
    }

    /** CU-13 Consultar estado actual (PB-08): detalle, adjuntos e historial de una solicitud propia. */
    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Authentication auth, Model model, RedirectAttributes flash) {
        Solicitud s;
        try {
            s = solicitudService.obtenerDelEstudiante(auth.getName(), id);
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/estudiante/solicitudes";
        }
        model.addAttribute("s", s);
        model.addAttribute("adjuntos", solicitudService.adjuntosDe(id));
        model.addAttribute("historial", solicitudService.historialDe(id));
        model.addAttribute("observaciones", solicitudService.observacionesDe(id));
        model.addAttribute("maximoAdjuntos", SolicitudService.MAXIMO_ADJUNTOS);
        return "estudiante/solicitudes/detalle";
    }

    /** CU-18 Subsanar observación: respuesta y/o nuevos adjuntos cuando la solicitud está Observada. */
    @PostMapping("/{id}/subsanar")
    public String subsanar(@PathVariable Long id, @RequestParam(defaultValue = "") String comentario,
                           @RequestParam(value = "archivos", required = false) List<MultipartFile> archivos,
                           Authentication auth, RedirectAttributes flash) {
        try {
            solicitudService.subsanar(auth.getName(), id, comentario, archivos);
            flash.addFlashAttribute("ok", "Respuesta enviada. El responsable revisará la información.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/estudiante/solicitudes/" + id;
    }

    /** Descarga de un adjunto propio (el bucket de Storage es privado). */
    @GetMapping("/{id}/adjuntos/{idAdjunto}")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id, @PathVariable Long idAdjunto,
                                            Authentication auth) {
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

    private void prepararFormulario(Model model) {
        model.addAttribute("tipos", solicitudService.tiposVigentes());
        model.addAttribute("maximoAdjuntos", SolicitudService.MAXIMO_ADJUNTOS);
    }
}
