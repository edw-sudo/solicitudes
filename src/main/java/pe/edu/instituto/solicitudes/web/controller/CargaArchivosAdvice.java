package pe.edu.instituto.solicitudes.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Si la carga supera los límites del servidor, vuelve al formulario de origen con un mensaje claro. */
@ControllerAdvice
public class CargaArchivosAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoDemasiadoGrande(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("error", "Los archivos superan el tamaño permitido: máximo 3 archivos de 5 MB cada uno.");
        return "redirect:" + volverA(request);
    }

    /** Solo rutas internas del estudiante; nunca una URL externa (evita redirecciones abiertas). */
    private static String volverA(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String base = request.getContextPath();
        if (uri != null && uri.startsWith(base + "/estudiante/solicitudes/") && uri.endsWith("/subsanar")) {
            String ruta = uri.substring(base.length(), uri.length() - "/subsanar".length());
            if (ruta.matches("/estudiante/solicitudes/\\d+")) {
                return ruta;
            }
        }
        return "/estudiante/solicitudes/nueva";
    }
}
