package pe.edu.instituto.solicitudes.web.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Si la carga supera los límites del servidor, vuelve al formulario con un mensaje claro. */
@ControllerAdvice
public class CargaArchivosAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoDemasiadoGrande(RedirectAttributes flash) {
        flash.addFlashAttribute("error", "Los archivos superan el tamaño permitido: máximo 3 archivos de 5 MB cada uno.");
        return "redirect:/estudiante/solicitudes/nueva";
    }
}
