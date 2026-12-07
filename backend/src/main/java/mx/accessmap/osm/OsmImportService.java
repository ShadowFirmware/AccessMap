package mx.accessmap.osm;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import mx.accessmap.model.OsmTile;
import mx.accessmap.model.Place;
import mx.accessmap.model.PlaceSource;
import mx.accessmap.osm.OsmMapper.OsmPlace;
import mx.accessmap.repository.OsmTileRepository;
import mx.accessmap.repository.PlaceRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Importa y actualiza lugares reales desde OpenStreetMap.
 * <ul>
 *   <li>Al arrancar: los lugares de todo el país que ya tienen datos de accesibilidad.</li>
 *   <li>Por zonas: el resto, cuando alguien mira esa parte del mapa ({@link OsmAreaLoader}).</li>
 *   <li>A mano: un administrador puede importar o actualizar la zona visible.</li>
 * </ul>
 * En lugares existentes se actualizan nombre, categoría, ubicación y contacto; las instalaciones
 * solo se actualizan si nadie de la comunidad las ha editado.
 */
@Service
@Slf4j
public class OsmImportService {

    /** Área máxima de una importación manual (grados), para no sobrecargar Overpass. */
    public static final double MAX_SPAN = 0.6;

    /** Marca de que ya se importaron los lugares con datos de accesibilidad de todo el país. */
    static String countryMarker(String country) {
        return "pais:" + country + ":accesibles";
    }

    private static final int CHUNK = 1000;

    public record ImportResult(int fetched, int created, int updated, int skipped, String area) {}

    private final OsmClient client;
    private final OsmProperties props;
    private final PlaceRepository places;
    private final OsmTileRepository tiles;
    private final OsmAreaLoader areaLoader;
    private final TransactionTemplate tx;
    private final ReentrantLock manualImport = new ReentrantLock();
    private volatile String countryImportStatus = "pendiente";

    public OsmImportService(OsmClient client, OsmProperties props, PlaceRepository places, OsmTileRepository tiles,
                            @Lazy OsmAreaLoader areaLoader, TransactionTemplate tx) {
        this.client = client;
        this.props = props;
        this.places = places;
        this.tiles = tiles;
        this.areaLoader = areaLoader;
        this.tx = tx;
    }

    /** Importación nacional, en segundo plano para no retrasar el arranque. */
    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartup() {
        String marker = countryMarker(props.country());
        if (tiles.existsById(marker)) { countryImportStatus = "completa"; return; }
        if (!props.importOnStartup()) { countryImportStatus = "desactivada"; return; }
        Thread t = new Thread(() -> {
            // Overpass se satura a menudo. Como pide su documentación, se reintenta con espera exponencial
            // (2, 4, 8… hasta 60 min) y sin rendirse: cada pasada continúa desde la región donde se quedó.
            long waitMinutes = 0;
            while (true) {
                try {
                    Thread.sleep(waitMinutes * 60_000);
                    if (importCountryRegions()) {
                        tiles.save(new OsmTile(marker, Instant.now()));
                        countryImportStatus = "completa";
                        log.info("Importación nacional de OpenStreetMap terminada.");
                        return;
                    }
                    waitMinutes = Math.min(Math.max(2, waitMinutes * 2), 60);
                    countryImportStatus = countryImportStatus + "; reintento en " + waitMinutes + " min";
                    log.warn("Importación nacional incompleta ({}).", countryImportStatus);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "osm-pais");
        t.setDaemon(true);
        t.start();
    }

    /** Regiones en que se divide el país para la importación nacional (filas × columnas). */
    static final int REGION_ROWS = 4, REGION_COLS = 4;

    /**
     * Importa, región por región, los lugares con datos de accesibilidad de todo el país. Cada región
     * terminada se registra, así que si Overpass falla a medias solo se repiten las que faltan.
     *
     * @return true si todas las regiones quedaron importadas
     */
    boolean importCountryRegions() throws InterruptedException {
        double[] c = props.countryBboxValues();
        double dLat = (c[2] - c[0]) / REGION_ROWS, dLng = (c[3] - c[1]) / REGION_COLS;
        int total = REGION_ROWS * REGION_COLS, done = 0, created = 0;
        for (int r = 0; r < REGION_ROWS; r++) {
            for (int k = 0; k < REGION_COLS; k++) {
                // "v2": las regiones guardadas antes de validar las respuestas de error de Overpass se rehacen.
                String id = countryMarker(props.country()) + ":v2:" + r + "-" + k;
                if (tiles.existsById(id)) { done++; continue; }
                double[] b = {c[0] + r * dLat, c[1] + k * dLng, c[0] + (r + 1) * dLat, c[1] + (k + 1) * dLng};
                countryImportStatus = "en curso (" + done + " de " + total + " regiones)";
                try {
                    ImportResult res = fetchAndSave(OsmMapper.accessibleInCountryQuery(props.country(), b),
                            Duration.ofMinutes(11), "región " + (done + 1) + " de " + total);
                    tiles.save(new OsmTile(id, Instant.now()));
                    done++;
                    created += res.created();
                    log.info("Importación nacional: región {} de {} lista ({} lugares nuevos, {} actualizados)",
                            done, total, res.created(), res.updated());
                } catch (IOException e) {
                    // Si Overpass no responde, probar las demás regiones solo alargaría la espera: se pausa
                    // la pasada y se reanuda desde aquí en el siguiente reintento.
                    log.warn("Importación nacional: falló una región ({}); se reintentará más tarde.", e.toString());
                    countryImportStatus = "incompleta (" + done + " de " + total + " regiones)";
                    return false;
                }
            }
        }
        countryImportStatus = done == total ? "completa" : "incompleta (" + done + " de " + total + " regiones)";
        if (created > 0) log.info("Importación nacional: {} lugares nuevos en esta pasada", created);
        return done == total;
    }

    public String countryImportStatus() {
        return countryImportStatus;
    }

    public boolean isRunning() {
        return manualImport.isLocked();
    }

    /** Importación manual de un área (botón del administrador). */
    public ImportResult importArea(double south, double west, double north, double east) {
        if (north - south > MAX_SPAN || east - west > MAX_SPAN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El área es demasiado grande. Acerca el mapa e inténtalo de nuevo.");
        }
        if (!manualImport.tryLock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una importación en curso.");
        }
        try {
            String area = String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.4f", south, west, north, east);
            ImportResult r = fetchAndSave(OsmMapper.query(props.country(), south, west, north, east), Duration.ofSeconds(180), area);
            areaLoader.markImported(south, west, north, east);
            return r;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Importación interrumpida");
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo consultar OpenStreetMap: " + e.getMessage());
        } finally {
            manualImport.unlock();
        }
    }

    /** Ejecuta una consulta de Overpass y guarda el resultado. */
    ImportResult fetchAndSave(String query, Duration timeout, String area) throws IOException, InterruptedException {
        JsonNode root = client.overpass(query, timeout);
        return save(root.path("elements"), area);
    }

    /** Guarda los elementos de una respuesta de Overpass (separado para poder probarlo sin red). */
    public ImportResult save(JsonNode elements, String area) {
        List<OsmPlace> mapped = new ArrayList<>();
        int skipped = 0;
        for (JsonNode el : elements) {
            Optional<OsmPlace> p = OsmMapper.map(el);
            if (p.isPresent()) mapped.add(p.get()); else skipped++;
        }
        // Un mismo elemento puede llegar dos veces si cumple varias reglas de la consulta.
        List<OsmPlace> unique = new ArrayList<>(mapped.stream()
                .collect(Collectors.toMap(p -> p.osmType() + "/" + p.osmId(), Function.identity(), (a, b) -> a, LinkedHashMap::new))
                .values());

        int created = 0, updated = 0;
        Instant now = Instant.now();
        // En lotes con su propia transacción: una importación nacional no carga miles de lugares en memoria a la vez.
        for (int i = 0; i < unique.size(); i += CHUNK) {
            List<OsmPlace> chunk = unique.subList(i, Math.min(i + CHUNK, unique.size()));
            int[] c;
            try {
                c = saveChunk(chunk, now);
            } catch (DataIntegrityViolationException e) {
                // Otra importación simultánea (p. ej. la de una zona) creó alguno de estos lugares: se reintenta
                // el lote, que ahora los encuentra y los actualiza.
                c = saveChunk(chunk, now);
            }
            created += c[0];
            updated += c[1];
        }
        return new ImportResult(elements.size(), created, updated, skipped, area);
    }

    private int[] saveChunk(List<OsmPlace> chunk, Instant now) {
        return tx.execute(status -> {
            int[] counts = new int[2]; // [creados, actualizados]
            List<Long> ids = chunk.stream().map(OsmPlace::osmId).toList();
            Map<String, Place> existing = places.findByOsmIdIn(ids).stream()
                    .collect(Collectors.toMap(p -> p.getOsmType() + "/" + p.getOsmId(), Function.identity(), (a, b) -> a));
            List<Place> toSave = new ArrayList<>(chunk.size());
            for (OsmPlace o : chunk) {
                Place p = existing.get(o.osmType() + "/" + o.osmId());
                if (p == null) {
                    p = new Place();
                    p.setSource(PlaceSource.OSM);
                    p.setOsmType(o.osmType());
                    p.setOsmId(o.osmId());
                    counts[0]++;
                } else {
                    counts[1]++;
                }
                p.setName(o.name());
                p.setCategory(o.category().name());
                p.setLat(o.lat());
                p.setLng(o.lng());
                if (o.address() != null) p.setAddress(o.address());
                p.setPhone(o.phone());
                p.setWebsite(o.website());
                p.setOpeningHours(o.openingHours());
                if (!p.isCommunityEdited()) {
                    p.setFeatures(o.features()); // también recalcula el nivel
                    p.setDescription(o.description());
                }
                p.setOsmSyncedAt(now);
                toSave.add(p);
            }
            places.saveAll(toSave);
            return counts;
        });
    }
}
