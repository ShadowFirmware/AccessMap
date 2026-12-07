package mx.accessmap.osm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/** Cliente HTTP para Overpass (lugares) y Nominatim (direcciones). */
@Component
@lombok.extern.slf4j.Slf4j
public class OsmClient {

    private final OsmProperties props;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public OsmClient(OsmProperties props, ObjectMapper json) {
        this.props = props;
        this.json = json;
    }

    /**
     * Ejecuta una consulta Overpass QL y devuelve el JSON.
     * Los servidores públicos de Overpass se saturan a menudo (HTTP 429/502/503/504): se reintenta y,
     * si {@code app.osm.overpass-url} tiene varias URLs separadas por comas, se prueba la siguiente.
     */
    public JsonNode overpass(String query) throws IOException, InterruptedException {
        return overpass(query, Duration.ofSeconds(180));
    }

    /** Igual que {@link #overpass(String)}, con otro tiempo máximo de espera por intento. */
    public JsonNode overpass(String query, Duration timeout) throws IOException, InterruptedException {
        String body = "data=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        IOException last = null;
        for (String url : props.overpassUrl().split(",")) {
            for (int attempt = 1; attempt <= 2; attempt++) {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url.trim()))
                        .timeout(timeout)
                        .header("User-Agent", props.userAgent())
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                try {
                    return send(req, "Overpass (" + URI.create(url.trim()).getHost() + ")");
                } catch (IOException e) {
                    last = e;
                    String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    log.warn("Overpass falló ({}), intento {} de 2", msg, attempt);
                    // HTTP 429: esta IP ya usa todos sus turnos en Overpass; hay que esperar a que se libere uno.
                    Thread.sleep(msg.contains("HTTP 429") ? attempt * 30_000L : attempt * 4_000L);
                }
            }
        }
        throw last != null ? last : new IOException("No hay servidores Overpass configurados");
    }

    /** Geocodificación inversa: coordenadas → dirección legible. */
    public JsonNode reverse(double lat, double lng) throws IOException, InterruptedException {
        String url = String.format(Locale.ROOT, "%s/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1",
                props.nominatimUrl(), lat, lng);
        return nominatim(url);
    }

    /** Busca ciudades, colonias o direcciones dentro del país configurado. */
    public JsonNode search(String text) throws IOException, InterruptedException {
        String url = props.nominatimUrl() + "/search?format=jsonv2&limit=6&countrycodes="
                + props.country().toLowerCase(Locale.ROOT) + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
        return nominatim(url);
    }

    private long lastNominatimCall;

    /** La política de uso de Nominatim pide como máximo una petición por segundo. */
    private JsonNode nominatim(String url) throws IOException, InterruptedException {
        synchronized (this) {
            long wait = lastNominatimCall + 1100 - System.currentTimeMillis();
            if (wait > 0) Thread.sleep(wait);
            lastNominatimCall = System.currentTimeMillis();
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", props.userAgent())
                .header("Accept-Language", "es")
                .GET()
                .build();
        return send(req, "Nominatim");
    }

    private JsonNode send(HttpRequest req, String service) throws IOException, InterruptedException {
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() != 200) {
            throw new IOException(service + " respondió HTTP " + res.statusCode());
        }
        return parse(res.body(), service);
    }

    private static final java.util.regex.Pattern HTML_ERROR =
            java.util.regex.Pattern.compile("Error:\\s*(.*?)\\s*<", java.util.regex.Pattern.DOTALL);

    /**
     * Overpass a veces responde HTTP 200 con un error: una página HTML (p. ej. si su base de datos no está
     * disponible) o un JSON con {@code "remark": "runtime error: ..."} y resultados incompletos (p. ej. si la
     * consulta excedió el tiempo). Ambos se tratan como fallo, para no guardar una zona con datos incompletos.
     */
    JsonNode parse(String body, String service) throws IOException {
        String start = body.stripLeading();
        if (!start.startsWith("{") && !start.startsWith("[")) {
            var m = HTML_ERROR.matcher(body);
            throw new IOException(service + " respondió con un error: "
                    + (m.find() ? m.group(1) : "respuesta que no es JSON"));
        }
        JsonNode root = json.readTree(body);
        String remark = root.path("remark").asText("");
        if (remark.toLowerCase(Locale.ROOT).contains("error")) {
            throw new IOException(service + " no completó la consulta: " + remark);
        }
        return root;
    }
}
