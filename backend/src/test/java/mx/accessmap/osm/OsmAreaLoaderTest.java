package mx.accessmap.osm;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OsmAreaLoaderTest {

    private static final OsmProperties MX = new OsmProperties("x", "x", "x", "MX", "14.3,-118.7,32.8,-86.5",
            false, true, 30);
    private final OsmAreaLoader loader = new OsmAreaLoader(MX, null, null);

    @Test
    void splitsTheVisibleAreaInTenthOfDegreeTiles() {
        // Centro de Cuernavaca: 18.90–18.95, -99.25 – -99.20 cabe en un solo cuadro (18.9–19.0, -99.3 – -99.2)
        List<String> ids = loader.tilesIn(new double[]{18.90, -99.25, 18.95, -99.20});
        assertEquals(List.of("189:-993"), ids);
        assertEquals(List.of("189:-993", "189:-992"), loader.tilesIn(new double[]{18.90, -99.25, 18.95, -99.15}));
        assertArrayEquals(new double[]{18.9, -99.3, 19.0, -99.2}, OsmAreaLoader.bounds(ids), 1e-9);
    }

    @Test
    void ignoresAreasOutsideTheCountry() {
        assertTrue(loader.tilesIn(new double[]{40.0, -74.1, 40.1, -74.0}).isEmpty(), "Nueva York");
        // Una zona que cruza la frontera solo pide la parte dentro del rectángulo del país
        List<String> border = loader.tilesIn(new double[]{32.7, -117.2, 32.9, -117.1});
        assertTrue(border.stream().allMatch(id -> Integer.parseInt(id.split(":")[0]) <= 327));
    }
}
