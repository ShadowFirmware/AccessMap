package mx.accessmap.web;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import mx.accessmap.osm.OsmAreaLoader;
import mx.accessmap.osm.OsmClient;
import mx.accessmap.osm.OsmImportService;
import mx.accessmap.osm.OsmImportService.ImportResult;
import mx.accessmap.osm.OsmProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Integración con OpenStreetMap: importación de lugares y direcciones. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OsmController {

    private final OsmImportService importService;
    private final OsmClient client;
    private final OsmProperties props;
    private final OsmAreaLoader areaLoader;

    public record ImportRequest(Double south, Double west, Double north, Double east) {}

    /**
     * Un resultado de la búsqueda de ciudades y direcciones.
     *
     * @param kind tipo en español: Ciudad, Estado, Colonia, Calle…
     */
    public record GeoResult(String name, String kind, String detail, double lat, double lng, double[] bbox) {}

    /** Tipos de Nominatim (addresstype) → [etiqueta, prioridad]. Primero ciudades; los estados, al final. */
    private static final Map<String, Object[]> KINDS = Map.ofEntries(
            Map.entry("city", new Object[]{"Ciudad", 0}), Map.entry("town", new Object[]{"Ciudad", 0}),
            Map.entry("village", new Object[]{"Pueblo", 0}), Map.entry("hamlet", new Object[]{"Pueblo", 1}),
            Map.entry("municipality", new Object[]{"Municipio", 1}), Map.entry("county", new Object[]{"Municipio", 1}),
            Map.entry("borough", new Object[]{"Alcaldía", 1}), Map.entry("city_district", new Object[]{"Alcaldía", 1}),
            Map.entry("suburb", new Object[]{"Colonia", 1}), Map.entry("neighbourhood", new Object[]{"Colonia", 1}),
            Map.entry("quarter", new Object[]{"Colonia", 1}),
            Map.entry("road", new Object[]{"Calle", 2}), Map.entry("state", new Object[]{"Estado", 3}));

    /** Últimas búsquedas, para no repetir consultas a Nominatim (su política de uso lo pide). */
    private final Map<String, List<GeoResult>> searchCache = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<GeoResult>> e) {
                    return size() > 500;
                }
            });

    /** Importa/actualiza lugares de OSM en el área indicada (zona visible del mapa del administrador). */
    @PostMapping("/admin/osm/import")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public ImportResult importArea(@RequestBody ImportRequest req) {
        if (req == null || req.south() == null || req.west() == null || req.north() == null || req.east() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el área: south, west, north, east");
        }
        return importService.importArea(req.south(), req.west(), req.north(), req.east());
    }

    @GetMapping("/admin/osm/status")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public Map<String, Object> status() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("country", props.country());
        out.put("countryImport", importService.countryImportStatus());
        out.put("manualImportRunning", importService.isRunning());
        out.put("autoLoad", props.autoLoad());
        out.put("zonesLoading", areaLoader.pendingCount());
        return out;
    }

    /** Busca ciudades, colonias o direcciones del país para mover el mapa allí. */
    @GetMapping("/geo/search")
    public List<GeoResult> search(@RequestParam String q) {
        String text = q.trim();
        if (text.length() < 3 || text.length() > 120) return List.of();
        String key = text.toLowerCase(java.util.Locale.ROOT);
        List<GeoResult> cached = searchCache.get(key);
        if (cached != null) return cached;
        try {
            List<GeoResult> out = new ArrayList<>();
            Map<GeoResult, Integer> priority = new java.util.IdentityHashMap<>();
            for (JsonNode r : client.search(text)) {
                String full = r.path("display_name").asText("");
                int comma = full.indexOf(',');
                String name = r.path("name").asText("");
                if (name.isBlank()) name = comma > 0 ? full.substring(0, comma) : full;
                String detail = comma > 0 ? full.substring(comma + 1).trim().replaceAll(",\\s*México$", "") : "";
                if (detail.equals("México")) detail = "";
                double[] bbox = null;
                JsonNode bb = r.path("boundingbox"); // [sur, norte, oeste, este]
                if (bb.isArray() && bb.size() == 4) {
                    bbox = new double[]{bb.get(0).asDouble(), bb.get(2).asDouble(), bb.get(1).asDouble(), bb.get(3).asDouble()};
                }
                Object[] kind = KINDS.getOrDefault(r.path("addresstype").asText(""), new Object[]{"Lugar", 2});
                GeoResult g = new GeoResult(name, (String) kind[0], detail, r.path("lat").asDouble(), r.path("lon").asDouble(), bbox);
                out.add(g);
                priority.put(g, (Integer) kind[1]);
            }
            out.sort(java.util.Comparator.comparingInt(priority::get)); // estable: respeta el orden de Nominatim
            searchCache.put(key, out);
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Búsqueda interrumpida");
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo buscar la ubicación");
        }
    }

    /** Dirección aproximada de unas coordenadas (para el formulario de "Agregar lugar"). */
    @GetMapping("/geo/reverse")
    public Map<String, String> reverse(@RequestParam double lat, @RequestParam double lng) {
        try {
            JsonNode r = client.reverse(lat, lng);
            JsonNode a = r.path("address");
            String street = first(a, "road", "pedestrian", "footway");
            String number = first(a, "house_number");
            String area = first(a, "suburb", "neighbourhood", "quarter", "city_district");
            String city = first(a, "city", "town", "village", "municipality");
            StringBuilder sb = new StringBuilder();
            if (street != null) sb.append(street);
            if (number != null) sb.append(sb.isEmpty() ? "" : " ").append(number);
            if (area != null) sb.append(sb.isEmpty() ? "" : ", ").append(area);
            if (city != null) sb.append(sb.isEmpty() ? "" : ", ").append(city);
            Map<String, String> out = new LinkedHashMap<>();
            out.put("address", sb.isEmpty() ? r.path("display_name").asText("") : sb.toString());
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Consulta interrumpida");
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo obtener la dirección");
        }
    }

    private static String first(JsonNode n, String... keys) {
        for (String k : keys) {
            String v = n.path(k).asText(null);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}
