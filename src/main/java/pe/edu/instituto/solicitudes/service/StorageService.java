package pe.edu.instituto.solicitudes.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Integración con Supabase Storage mediante su API REST (RF-06).
 * El bucket es privado: los archivos solo se descargan a través de la aplicación,
 * que verifica antes si el usuario tiene permiso.
 */
@Service
public class StorageService {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final String url;
    private final String clave;
    private final String bucket;

    public StorageService(@Value("${app.storage.url:}") String url,
                          @Value("${app.storage.key:}") String clave,
                          @Value("${app.storage.bucket:adjuntos}") String bucket) {
        // Se acepta también la URL de la Data API (…/rest/v1): se deja solo https://<id>.supabase.co
        this.url = url == null ? "" : url.trim().replaceAll("/+$", "").replaceAll("/rest/v1$", "");
        this.clave = clave == null ? "" : clave.trim();
        this.bucket = bucket == null || bucket.isBlank() ? "adjuntos" : bucket.trim();
    }

    public boolean configurado() {
        return !url.isEmpty() && !clave.isEmpty();
    }

    /** Sube el archivo a la ruta indicada dentro del bucket. */
    public void subir(String ruta, byte[] contenido, String tipo) {
        verificarConfiguracion();
        HttpRequest req = base("/storage/v1/object/" + bucket + "/" + ruta)
                .header("Content-Type", tipo)
                .header("x-upsert", "false")
                .POST(HttpRequest.BodyPublishers.ofByteArray(contenido))
                .build();
        HttpResponse<String> res = enviar(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            throw new ReglaNegocioException("No se pudo guardar el archivo adjunto (Storage respondió "
                    + res.statusCode() + "). Intente nuevamente.");
        }
    }

    /** Descarga el contenido de un archivo del bucket. */
    public byte[] descargar(String ruta) {
        verificarConfiguracion();
        HttpRequest req = base("/storage/v1/object/authenticated/" + bucket + "/" + ruta).GET().build();
        HttpResponse<byte[]> res = enviar(req, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() / 100 != 2) {
            throw new ReglaNegocioException("No se pudo obtener el archivo adjunto.");
        }
        return res.body();
    }

    /** Elimina un archivo; se usa para limpiar si el registro de la solicitud falla. No lanza errores. */
    public void eliminarSilencioso(String ruta) {
        if (!configurado()) return;
        try {
            HttpRequest req = base("/storage/v1/object/" + bucket + "/" + ruta).DELETE().build();
            http.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (IOException | RuntimeException e) {
            // Sin acción: el archivo huérfano no afecta a los datos de la solicitud.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ apoyo

    private HttpRequest.Builder base(String path) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url + path))
                .timeout(Duration.ofSeconds(60))
                .header("apikey", clave);
        // Clave antigua service_role (JWT "eyJ..."): también va en Authorization.
        // Clave nueva secreta ("sb_secret_..."): solo en apikey; Supabase genera el token internamente.
        if (clave.startsWith("eyJ")) {
            b.header("Authorization", "Bearer " + clave);
        }
        return b;
    }

    private <T> HttpResponse<T> enviar(HttpRequest req, HttpResponse.BodyHandler<T> handler) {
        try {
            return http.send(req, handler);
        } catch (IOException e) {
            throw new ReglaNegocioException("No se pudo conectar con el almacenamiento de archivos.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReglaNegocioException("La operación con el almacenamiento de archivos fue interrumpida.");
        }
    }

    private void verificarConfiguracion() {
        if (!configurado()) {
            throw new ReglaNegocioException("El almacenamiento de adjuntos no está configurado "
                    + "(SUPABASE_URL y SUPABASE_SERVICE_KEY en secretos.properties).");
        }
    }
}
