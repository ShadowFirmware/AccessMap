package mx.accessmap.osm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mx.accessmap.model.AccessLevel;
import mx.accessmap.model.Category;
import mx.accessmap.osm.OsmMapper.OsmPlace;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class OsmMapperTest {

    private final ObjectMapper json = new ObjectMapper();

    private Optional<OsmPlace> map(String element) throws Exception {
        return OsmMapper.map(json.readTree(element));
    }

    @Test
    void wheelchairYesMeansStepFreeEntrance() throws Exception {
        OsmPlace p = map("""
                {"type":"node","id":1,"lat":18.93,"lon":-99.23,
                 "tags":{"amenity":"cafe","name":"Café","wheelchair":"yes","toilets:wheelchair":"yes",
                         "addr:street":"Av. Morelos","addr:housenumber":"10","addr:city":"Cuernavaca"}}""").orElseThrow();
        assertEquals(Category.CAFE, p.category());
        // Entrada sin escalones + baño adaptado = 2 instalaciones → parcial (total requiere 5)
        assertEquals(AccessLevel.PARCIAL, p.features().computeLevel());
        assertTrue(p.features().getRampa());
        assertTrue(p.features().getBano());
        assertNull(p.features().getElevador(), "sin etiqueta elevator = sin datos");
        assertEquals("Av. Morelos 10, Cuernavaca", p.address());
    }

    @Test
    void limitedAndNoLevels() throws Exception {
        // "limited" no dice qué instalación hay: queda sin datos, con una nota para la comunidad
        OsmPlace limited = map("""
                {"type":"node","id":2,"lat":1,"lon":1,"tags":{"shop":"bakery","name":"P","wheelchair":"limited"}}""").orElseThrow();
        assertEquals(AccessLevel.DESCONOCIDO, limited.features().computeLevel());
        assertTrue(limited.description().contains("limitado"));
        OsmPlace no = map("""
                {"type":"node","id":3,"lat":1,"lon":1,"tags":{"amenity":"bank","name":"B","wheelchair":"no"}}""").orElseThrow();
        assertEquals(AccessLevel.NO_ACCESIBLE, no.features().computeLevel());
        assertFalse(no.features().getRampa());
    }

    @Test
    void missingTagsMeanNoData() throws Exception {
        OsmPlace p = map("""
                {"type":"node","id":4,"lat":1,"lon":1,"tags":{"amenity":"pharmacy","name":"Farmacia"}}""").orElseThrow();
        assertEquals(AccessLevel.DESCONOCIDO, p.features().computeLevel());
        assertNull(p.features().getRampa());
        assertNull(p.features().getBano());
        assertNull(p.address());
    }

    @Test
    void waysUseCenterAndUnnamedToiletsGetDefaultName() throws Exception {
        OsmPlace park = map("""
                {"type":"way","id":5,"center":{"lat":18.9,"lon":-99.2},"tags":{"leisure":"park","name":"Parque"}}""").orElseThrow();
        assertEquals("way", park.osmType());
        assertEquals(18.9, park.lat());
        assertEquals(Category.PARQUE, park.category());

        OsmPlace wc = map("""
                {"type":"node","id":6,"lat":1,"lon":1,"tags":{"amenity":"toilets","wheelchair":"yes"}}""").orElseThrow();
        assertEquals("Sanitario público", wc.name());
        assertTrue(wc.features().getBano());
    }

    @Test
    void parsesParkingDoorWidthAndTactilePaving() throws Exception {
        OsmPlace p = map("""
                {"type":"node","id":7,"lat":1,"lon":1,"tags":{"shop":"supermarket","name":"Súper",
                 "capacity:disabled":"2","entrance:width":"85 cm","tactile_paving":"yes","elevator":"no"}}""").orElseThrow();
        assertTrue(p.features().getEstacionamiento());
        assertFalse(p.features().getPuerta(), "85 cm < 90 cm");
        assertTrue(p.features().getBraille());
        assertFalse(p.features().getElevador());
        assertEquals(1.2, OsmMapper.widthMeters("1.2"));
        assertEquals(0.9, OsmMapper.widthMeters("90"));
    }

    @Test
    void skipsUnnamedOrUnsupportedElements() throws Exception {
        assertTrue(map("""
                {"type":"node","id":8,"lat":1,"lon":1,"tags":{"shop":"kiosk"}}""").isEmpty());
        assertTrue(map("""
                {"type":"node","id":9,"lat":1,"lon":1,"tags":{"highway":"bus_stop","name":"Parada"}}""").isEmpty());
    }

    @Test
    void queriesAreLimitedToTheCountry() {
        String q = OsmMapper.query("MX", 18.8, -99.32, 19.0, -99.1);
        assertTrue(q.startsWith("[out:json]"));
        assertTrue(q.contains("area[\"ISO3166-1\"=\"MX\"][admin_level=2]->.pais;"));
        assertTrue(q.contains("(area.pais)(18.80000,-99.32000,19.00000,-99.10000)"));

        String national = OsmMapper.accessibleInCountryQuery("MX");
        assertTrue(national.contains("[\"wheelchair\"](area.pais)"));
        assertTrue(national.contains("[\"toilets:wheelchair\"](area.pais)"));
        assertTrue(national.contains(")->.a;(nwr.a[\"amenity\"~"), "primero accesibilidad, luego tipo de lugar");
        assertTrue(OsmMapper.accessibleInCountryQuery("MX", new double[]{14.3, -118.7, 18.9, -110.8})
                .contains("[\"wheelchair\"](area.pais)(14.30000,-118.70000,18.90000,-110.80000);"));
        assertThrows(IllegalArgumentException.class, () -> OsmMapper.query("MX\"];out;", 0, 0, 1, 1));
    }

    @Test
    void realFixtureFromCuernavaca() throws Exception {
        JsonNode root = json.readTree(getClass().getResourceAsStream("/osm/cuernavaca-muestra.json"));
        long mapped = 0, total = 0;
        for (JsonNode el : root.get("elements")) {
            Optional<OsmPlace> p = OsmMapper.map(el);
            if (p.isPresent()) { mapped++; if (p.get().features().computeLevel() != AccessLevel.DESCONOCIDO) total++; }
        }
        assertEquals(35, mapped, "35 elementos (uno repetido a propósito)");
        // 14 wheelchair=yes + 2 wheelchair=no, uno repetido; los 2 "limited" no indican instalaciones
        assertEquals(17, total);
    }
}
