package mx.accessmap.osm;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de la integración con OpenStreetMap (prefijo {@code app.osm}).
 *
 * @param overpassUrl     endpoints de la API Overpass, separados por comas
 * @param nominatimUrl    endpoint de Nominatim (búsqueda de ciudades y direcciones)
 * @param userAgent       identificación de la app ante los servidores de OSM (lo exigen sus políticas de uso)
 * @param country         país que cubre el mapa (código ISO 3166-1, p. ej. MX)
 * @param countryBbox     rectángulo que contiene al país: "sur,oeste,norte,este"
 * @param importOnStartup al arrancar, importar de todo el país los lugares que ya tienen datos de accesibilidad
 * @param autoLoad        importar automáticamente cada zona del mapa la primera vez que alguien la mira
 * @param refreshDays     días tras los que una zona se vuelve a sincronizar con OSM
 */
@ConfigurationProperties(prefix = "app.osm")
public record OsmProperties(String overpassUrl, String nominatimUrl, String userAgent,
                            String country, String countryBbox,
                            boolean importOnStartup, boolean autoLoad, int refreshDays) {

    public double[] countryBboxValues() {
        return parseBbox(countryBbox);
    }

    public static double[] parseBbox(String raw) {
        String[] p = raw.split(",");
        if (p.length != 4) throw new IllegalArgumentException("bbox debe ser sur,oeste,norte,este");
        double[] v = new double[4];
        for (int i = 0; i < 4; i++) v[i] = Double.parseDouble(p[i].trim());
        if (v[0] >= v[2] || v[1] >= v[3]) throw new IllegalArgumentException("bbox inválido: sur<norte y oeste<este");
        return v;
    }
}
