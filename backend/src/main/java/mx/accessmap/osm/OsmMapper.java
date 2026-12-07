package mx.accessmap.osm;

import com.fasterxml.jackson.databind.JsonNode;
import mx.accessmap.model.Category;
import mx.accessmap.model.Features;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Convierte elementos de OpenStreetMap (respuesta JSON de Overpass) en datos de AccessMap.
 * Solo usa lo que dicen las etiquetas reales de OSM: si una etiqueta no existe, el valor queda en "sin datos".
 *
 * @see <a href="https://wiki.openstreetmap.org/wiki/Key:wheelchair">Key:wheelchair</a>
 */
public final class OsmMapper {

    private OsmMapper() {}

    /** Datos de un lugar extraídos de OSM. */
    public record OsmPlace(String osmType, long osmId, String name, Category category, double lat, double lng,
                           Features features, String address, String description,
                           String phone, String website, String openingHours) {}

    private static final Map<String, Category> AMENITY = Map.ofEntries(
            Map.entry("restaurant", Category.RESTAURANTE), Map.entry("fast_food", Category.RESTAURANTE),
            Map.entry("food_court", Category.RESTAURANTE), Map.entry("bar", Category.RESTAURANTE),
            Map.entry("pub", Category.RESTAURANTE),
            Map.entry("cafe", Category.CAFE), Map.entry("ice_cream", Category.CAFE),
            Map.entry("pharmacy", Category.SALUD), Map.entry("hospital", Category.SALUD),
            Map.entry("clinic", Category.SALUD), Map.entry("doctors", Category.SALUD), Map.entry("dentist", Category.SALUD),
            Map.entry("school", Category.EDUCACION), Map.entry("university", Category.EDUCACION),
            Map.entry("college", Category.EDUCACION), Map.entry("library", Category.EDUCACION),
            Map.entry("kindergarten", Category.EDUCACION),
            Map.entry("theatre", Category.CULTURA), Map.entry("cinema", Category.CULTURA),
            Map.entry("arts_centre", Category.CULTURA), Map.entry("community_centre", Category.CULTURA),
            Map.entry("townhall", Category.GOBIERNO), Map.entry("courthouse", Category.GOBIERNO),
            Map.entry("police", Category.GOBIERNO), Map.entry("post_office", Category.GOBIERNO),
            Map.entry("bus_station", Category.TRANSPORTE),
            Map.entry("bank", Category.BANCO),
            Map.entry("marketplace", Category.TIENDA),
            Map.entry("toilets", Category.SANITARIO));

    private static final Map<String, Category> TOURISM = Map.of(
            "museum", Category.CULTURA, "gallery", Category.CULTURA, "attraction", Category.CULTURA,
            "hotel", Category.HOTEL, "hostel", Category.HOTEL, "guest_house", Category.HOTEL, "motel", Category.HOTEL);

    private static final Set<String> YES = Set.of("yes", "designated", "true");

    /** Filtros de Overpass QL que traen los tipos de lugar de arriba. Deben coincidir con {@link #category}. */
    private static List<String> filters() {
        return List.of(
                "[\"amenity\"~\"^(" + String.join("|", AMENITY.keySet()) + ")$\"]",
                "[\"shop\"][\"name\"]",
                "[\"tourism\"~\"^(" + String.join("|", TOURISM.keySet()) + ")$\"][\"name\"]",
                "[\"leisure\"=\"park\"][\"name\"]",
                "[\"healthcare\"][\"name\"]",
                "[\"office\"=\"government\"][\"name\"]",
                "[\"public_transport\"=\"station\"][\"name\"]");
    }

    /** Área de Overpass del país (código ISO 3166-1, p. ej. MX), guardada en el conjunto {@code .pais}. */
    private static String countryArea(String country) {
        if (!country.matches("[A-Z]{2}")) throw new IllegalArgumentException("Código de país inválido: " + country);
        return "area[\"ISO3166-1\"=\"" + country + "\"][admin_level=2]->.pais;";
    }

    /** Todos los lugares del área indicada que estén dentro del país. */
    public static String query(String country, double south, double west, double north, double east) {
        String bbox = String.format(Locale.ROOT, "(%.5f,%.5f,%.5f,%.5f)", south, west, north, east);
        StringBuilder q = new StringBuilder("[out:json][timeout:120];").append(countryArea(country)).append('(');
        for (String f : filters()) q.append("nwr").append(f).append("(area.pais)").append(bbox).append(';');
        return q.append(");out center tags;").toString();
    }

    /**
     * Lugares de todo el país que ya tienen datos de accesibilidad en OSM (etiquetas {@code wheelchair}
     * o {@code toilets:wheelchair}). Son relativamente pocos, así que se pueden traer de una vez.
     */
    public static String accessibleInCountryQuery(String country) {
        return accessibleInCountryQuery(country, null);
    }

    /** Igual, pero solo en una región del país ({@code bbox} = sur, oeste, norte, este; null = todo el país). */
    public static String accessibleInCountryQuery(String country, double[] bbox) {
        String box = bbox == null ? "" : String.format(Locale.ROOT, "(%.5f,%.5f,%.5f,%.5f)", bbox[0], bbox[1], bbox[2], bbox[3]);
        // Primero se buscan (una sola vez) los elementos con etiquetas de accesibilidad y después se filtran
        // por tipo de lugar en ese conjunto pequeño: es mucho más ligero para el servidor que repetir la
        // búsqueda por cada tipo de lugar.
        StringBuilder q = new StringBuilder("[out:json][timeout:600][maxsize:1073741824];")
                .append(countryArea(country))
                .append("(nwr[\"wheelchair\"](area.pais)").append(box)
                .append(";nwr[\"toilets:wheelchair\"](area.pais)").append(box).append(";)->.a;(");
        for (String f : filters()) q.append("nwr.a").append(f).append(';');
        return q.append(");out center tags;").toString();
    }

    public static Optional<OsmPlace> map(JsonNode el) {
        JsonNode tags = el.path("tags");
        if (tags.isMissingNode()) return Optional.empty();

        Optional<Category> category = category(tags);
        if (category.isEmpty()) return Optional.empty();

        String name = text(tags, "name:es");
        if (name == null) name = text(tags, "name");
        if (name == null) {
            if (category.get() != Category.SANITARIO) return Optional.empty(); // sin nombre no es útil, salvo sanitarios
            name = "Sanitario público";
        }

        double lat, lng;
        if (el.has("lat")) { lat = el.get("lat").asDouble(); lng = el.get("lon").asDouble(); }
        else if (el.has("center")) { lat = el.get("center").get("lat").asDouble(); lng = el.get("center").get("lon").asDouble(); }
        else return Optional.empty();

        String description = text(tags, "wheelchair:description:es");
        if (description == null) description = text(tags, "wheelchair:description");
        if (description == null && "limited".equals(text(tags, "wheelchair"))) {
            // "limited" no indica qué instalación tiene; se conserva como nota para la comunidad.
            description = "Según OpenStreetMap, el acceso en silla de ruedas es limitado.";
        }

        return Optional.of(new OsmPlace(
                el.path("type").asText(), el.path("id").asLong(), truncate(name, 150), category.get(), lat, lng,
                features(tags), truncate(address(tags), 150), truncate(description, 500),
                truncate(firstOf(tags, "phone", "contact:phone"), 40),
                truncate(firstOf(tags, "website", "contact:website"), 255),
                truncate(text(tags, "opening_hours"), 255)));
    }

    static Optional<Category> category(JsonNode tags) {
        String amenity = text(tags, "amenity");
        if (amenity != null && AMENITY.containsKey(amenity)) return Optional.of(AMENITY.get(amenity));
        String tourism = text(tags, "tourism");
        if (tourism != null && TOURISM.containsKey(tourism)) return Optional.of(TOURISM.get(tourism));
        if (text(tags, "healthcare") != null) return Optional.of(Category.SALUD);
        if ("government".equals(text(tags, "office"))) return Optional.of(Category.GOBIERNO);
        if ("park".equals(text(tags, "leisure"))) return Optional.of(Category.PARQUE);
        if ("station".equals(text(tags, "public_transport"))) return Optional.of(Category.TRANSPORTE);
        if (text(tags, "shop") != null) return Optional.of(Category.TIENDA);
        return Optional.empty();
    }

    static Features features(JsonNode tags) {
        Features f = new Features();
        String w = text(tags, "wheelchair");

        // Entrada sin escalones / rampa
        Boolean ramp = yesNo(firstOf(tags, "ramp:wheelchair", "ramp"));
        if (ramp == null && w != null) {
            if (YES.contains(w)) ramp = true;
            else if (w.equals("no")) ramp = false;
        }
        f.setRampa(ramp);

        f.setElevador(yesNo(text(tags, "elevator")));

        Boolean toilets = yesNo(text(tags, "toilets:wheelchair"));
        if (toilets == null && "toilets".equals(text(tags, "amenity")) && w != null) {
            toilets = YES.contains(w) ? Boolean.TRUE : w.equals("no") ? Boolean.FALSE : null;
        }
        f.setBano(toilets);

        String disabledParking = firstOf(tags, "capacity:disabled", "parking:disabled");
        if (disabledParking != null) {
            if (disabledParking.matches("\\d+")) f.setEstacionamiento(Integer.parseInt(disabledParking) > 0);
            else f.setEstacionamiento(yesNo(disabledParking));
        }

        Double width = widthMeters(firstOf(tags, "entrance:width", "door:width", "width:door"));
        if (width != null) f.setPuerta(width >= 0.9);

        f.setBraille(yesNo(firstOf(tags, "tactile_paving", "braille")));
        // LSM y perros de asistencia no tienen etiquetas estándar en OSM: los aporta la comunidad.
        return f;
    }

    static String address(JsonNode tags) {
        String street = text(tags, "addr:street");
        String number = text(tags, "addr:housenumber");
        String area = firstOf(tags, "addr:suburb", "addr:neighbourhood", "addr:city");
        StringBuilder sb = new StringBuilder();
        if (street != null) sb.append(street);
        if (number != null) sb.append(sb.isEmpty() ? "" : " ").append(number);
        if (area != null) sb.append(sb.isEmpty() ? "" : ", ").append(area);
        if (sb.isEmpty()) {
            String full = text(tags, "addr:full");
            return full;
        }
        return sb.toString();
    }

    private static final Pattern WIDTH = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*(cm|m)?");

    static Double widthMeters(String raw) {
        if (raw == null) return null;
        Matcher m = WIDTH.matcher(raw.trim().toLowerCase());
        if (!m.find()) return null;
        double v = Double.parseDouble(m.group(1).replace(',', '.'));
        return "cm".equals(m.group(2)) || v > 10 ? v / 100 : v;
    }

    private static Boolean yesNo(String v) {
        if (v == null) return null;
        if (YES.contains(v)) return true;
        if (v.equals("no") || v.equals("false")) return false;
        return null;
    }

    private static String text(JsonNode tags, String key) {
        JsonNode n = tags.get(key);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        return s.isEmpty() ? null : s;
    }

    private static String firstOf(JsonNode tags, String... keys) {
        for (String k : keys) {
            String v = text(tags, k);
            if (v != null) return v;
        }
        return null;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
