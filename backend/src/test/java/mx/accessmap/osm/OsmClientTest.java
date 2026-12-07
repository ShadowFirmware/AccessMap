package mx.accessmap.osm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** Overpass a veces responde HTTP 200 con un error: no debe tomarse como una importación correcta. */
class OsmClientTest {

    private final OsmClient client = new OsmClient(
            new OsmProperties("x", "x", "x", "MX", "14.3,-118.7,32.8,-86.5", false, false, 30), new ObjectMapper());

    @Test
    void acceptsNormalJson() throws Exception {
        assertEquals(1, client.parse("{\"elements\":[{\"type\":\"node\",\"id\":1}]}", "Overpass").path("elements").size());
    }

    @Test
    void rejectsHtmlErrorPage() {
        // Respuesta real de un espejo con su base de datos caída
        String html = """
                <?xml version="1.0" encoding="UTF-8"?><html><body>
                <p><strong style="color:#FF0000">Error</strong>: runtime error: open64: 2 No such file or directory /opt/osm/db//osm3s_osm_base Unix_Socket::7 </p>
                </body></html>""";
        IOException e = assertThrows(IOException.class, () -> client.parse(html, "Overpass"));
        assertFalse(e.getMessage().isBlank());
    }

    @Test
    void rejectsJsonWithRuntimeErrorRemark() {
        String partial = """
                {"elements":[],"remark":"runtime error: Query timed out in \\"query\\" at line 1 after 181 seconds."}""";
        IOException e = assertThrows(IOException.class, () -> client.parse(partial, "Overpass"));
        assertTrue(e.getMessage().contains("timed out"));
    }
}
