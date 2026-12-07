package mx.accessmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mx.accessmap.osm.OsmImportService;
import mx.accessmap.osm.OsmImportService.ImportResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Pruebas de la API con una muestra REAL de OpenStreetMap (Cuernavaca, © colaboradores de OSM, ODbL),
 * guardada en src/test/resources/osm para no depender de internet.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ApiIntegrationTests {

    /**
     * Lugares únicos en la muestra real de Cuernavaca. En OSM casi ningún lugar registra 5 o más instalaciones,
     * así que con la regla por número de instalaciones los que tienen wheelchair=yes quedan como "parcial".
     */
    static final int PLACES = 34, PARTIAL = 14;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OsmImportService osm;

    ImportResult firstImport;

    @BeforeEach
    void importRealSample() throws Exception {
        JsonNode root = json.readTree(getClass().getResourceAsStream("/osm/cuernavaca-muestra.json"));
        firstImport = osm.save(root.get("elements"), "muestra");
    }

    private JsonNode body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String register(String name, String email) throws Exception {
        JsonNode r = body(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"secreto1\"}"))
                .andExpect(status().isCreated()));
        return "Bearer " + r.get("token").asText();
    }

    private String login(String email, String password) throws Exception {
        JsonNode r = body(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()));
        return "Bearer " + r.get("token").asText();
    }

    private long idOf(String query) throws Exception {
        return body(mvc.perform(get("/api/places").param("q", query))).get(0).get("id").asLong();
    }

    @Test
    void importsRealPlacesAndDeduplicates() throws Exception {
        assertEquals(PLACES, firstImport.created());
        mvc.perform(get("/api/places").param("limit", "1000"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", String.valueOf(PLACES)))
                .andExpect(jsonPath("$", hasSize(PLACES)))
                .andExpect(jsonPath("$[*].features", everyItem(notNullValue())));

        mvc.perform(get("/api/stats"))
                .andExpect(jsonPath("$.osmPlaces").value(PLACES))
                // 14 con wheelchair=yes (parcial) y 2 con wheelchair=no; los 2 "limited" quedan sin datos
                .andExpect(jsonPath("$.withAccessData").value(16))
                .andExpect(jsonPath("$.reviews").value(0))
                .andExpect(jsonPath("$.users").value(1)); // solo el administrador
    }

    @Test
    void reimportUpdatesInsteadOfDuplicating() throws Exception {
        JsonNode root = json.readTree(getClass().getResourceAsStream("/osm/cuernavaca-muestra.json"));
        ImportResult again = osm.save(root.get("elements"), "muestra");
        assertEquals(0, again.created());
        assertEquals(PLACES, again.updated());
    }

    @Test
    void filtersByLevelBboxAndLimit() throws Exception {
        mvc.perform(get("/api/places").param("levels", "PARCIAL").param("limit", "1000"))
                .andExpect(jsonPath("$", hasSize(PARTIAL)))
                .andExpect(jsonPath("$[*].level", everyItem(is("PARCIAL"))));

        // Centro de Cuernavaca: incluye "El Paraíso del Café" (18.9222,-99.2367) pero no el Hotel Racquet (18.9656)
        mvc.perform(get("/api/places").param("bbox", "18.91,-99.25,18.93,-99.22"))
                .andExpect(jsonPath("$[*].name", hasItem("El Paraíso del Café")))
                .andExpect(jsonPath("$[*].name", not(hasItem("Hotel Racquet Cuernavaca"))))
                .andExpect(header().string("X-Osm-Pending", "0")); // en pruebas no se carga nada de internet

        // Búsqueda por texto con "near": primero el más cercano a ese punto
        mvc.perform(get("/api/places").param("q", "a").param("near", "18.9222,-99.2367").param("limit", "1"))
                .andExpect(jsonPath("$[0].name").value("El Paraíso del Café"));

        // limit recorta, pero X-Total-Count dice el total; primero salen los que tienen datos
        mvc.perform(get("/api/places").param("limit", "5"))
                .andExpect(header().string("X-Total-Count", String.valueOf(PLACES)))
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].level", everyItem(not("DESCONOCIDO"))));

        mvc.perform(get("/api/places").param("bbox", "1,2,3"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailShowsOsmSourceAndNearestAccessibleToilet() throws Exception {
        long id = idOf("Paraíso del Café");
        mvc.perform(get("/api/places/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("OSM"))
                .andExpect(jsonPath("$.osmUrl").value("https://www.openstreetmap.org/node/8613738384"))
                .andExpect(jsonPath("$.level").value("NO_ACCESIBLE"))
                .andExpect(jsonPath("$.reviews", hasSize(0)));
    }

    @Test
    void adminEditsSurviveOsmResync() throws Exception {
        String token = login("admin@test.mx", "admin-pruebas"); // solo el superadministrador edita lugares
        long id = idOf("Paraíso del Café");
        JsonNode d = body(mvc.perform(get("/api/places/" + id)));

        String edit = """
                {"name":%s,"category":"CAFE","lat":%s,"lng":%s,
                 "features":{"rampa":true,"bano":false},"description":"Pusieron una rampa portátil"}"""
                .formatted(json.writeValueAsString(d.get("name").asText()), d.get("lat"), d.get("lng"));
        mvc.perform(put("/api/places/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.communityEdited").value(true));

        JsonNode root = json.readTree(getClass().getResourceAsStream("/osm/cuernavaca-muestra.json"));
        osm.save(root.get("elements"), "muestra"); // OSM aún dice wheelchair=no

        mvc.perform(get("/api/places/" + id))
                .andExpect(jsonPath("$.level").value("PARCIAL"))
                .andExpect(jsonPath("$.features.rampa").value(true))
                .andExpect(jsonPath("$.description").value("Pusieron una rampa portátil"));
    }

    @Test
    void writingRequiresAuthentication() throws Exception {
        mvc.perform(post("/api/places").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/geo/reverse").param("lat", "18.9").param("lng", "-99.2"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminManagesPlacesAndUserReviewsAndReports() throws Exception {
        String token = register("Prueba", "prueba@test.mx");
        String admin = login("admin@test.mx", "admin-pruebas");

        // Un usuario normal no da de alta lugares: solo reseña y reporta
        mvc.perform(post("/api/places").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"category\":\"TIENDA\",\"lat\":18.92,\"lng\":-99.23,\"features\":{}}"))
                .andExpect(status().isForbidden());

        String created = mvc.perform(post("/api/places").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Tienda Nueva","category":"TIENDA","lat":18.92,"lng":-99.23,"level":"NO_ACCESIBLE",
                                 "features":{"rampa":true,"puerta":true,"bano":true,"elevador":true,"estacionamiento":true,
                                             "lsm":false},"phone":"777 000 0000"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.level").value("TOTAL")) // 5 instalaciones; el nivel enviado a mano se ignora
                .andExpect(jsonPath("$.source").value("COMUNIDAD"))
                .andExpect(jsonPath("$.phone").value("777 000 0000"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        // Al quitar instalaciones el nivel se recalcula: 1 instalación = parcial, ninguna (con datos) = no accesible
        String base = "{\"name\":\"Tienda Nueva\",\"category\":\"TIENDA\",\"lat\":18.92,\"lng\":-99.23,\"features\":%s}";
        mvc.perform(put("/api/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("{\"rampa\":true,\"bano\":false}")))
                .andExpect(jsonPath("$.level").value("PARCIAL"));
        mvc.perform(put("/api/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("{\"rampa\":false}")))
                .andExpect(jsonPath("$.level").value("NO_ACCESIBLE"));
        mvc.perform(put("/api/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("{}")))
                .andExpect(jsonPath("$.level").value("DESCONOCIDO"));

        mvc.perform(post("/api/places/" + id + "/reviews").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4,\"comment\":\"Bien\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/places/" + id + "/reviews").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":2}"))
                .andExpect(status().isOk());

        long reportId = body(mvc.perform(post("/api/places/" + id + "/reports").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"OBSTACULO\",\"description\":\"Jardinera\"}"))
                .andExpect(status().isCreated())).get("id").asLong();

        JsonNode detail = body(mvc.perform(get("/api/places/" + id)));
        assertEquals(1, detail.get("reviews").size());
        assertEquals(2.0, detail.get("avgRating").asDouble());
        assertEquals(1, detail.get("openReports").asInt());

        mvc.perform(patch("/api/reports/" + reportId + "/resolve").header("Authorization", token))
                .andExpect(jsonPath("$.status").value("RESUELTO"));

        mvc.perform(delete("/api/places/" + id).header("Authorization", token))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/places/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(base.formatted("{}")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/places/" + id).header("Authorization", admin))
                .andExpect(status().isNoContent());
    }

    @Test
    void onlyAdminCanImportFromOsm() throws Exception {
        String token = register("Usuario", "usuario@test.mx");
        mvc.perform(post("/api/admin/osm/import").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"south\":18.9,\"west\":-99.3,\"north\":19.0,\"east\":-99.2}"))
                .andExpect(status().isForbidden());
        // Área demasiado grande: se rechaza antes de llamar a OSM
        mvc.perform(post("/api/admin/osm/import").header("Authorization", login("admin@test.mx", "admin-pruebas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"south\":18,\"west\":-100,\"north\":20,\"east\":-98}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void citySearchIsPublic() throws Exception {
        // Menos de 3 letras: responde vacío sin consultar Nominatim
        mvc.perform(get("/api/geo/search").param("q", "ab"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsInvalidData() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"no-es-correo\",\"password\":\"1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@test.mx\",\"password\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void superAdminManagesCategoriesCatalog() throws Exception {
        String user = register("Usuario", "usuario@test.mx");
        String superAdmin = login("admin@test.mx", "admin-pruebas");

        // Lectura pública con las 12 categorías base y cuántos lugares tiene cada una
        mvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[?(@.code=='CAFE')].builtIn").value(true));

        String mercado = "{\"code\":\"MERCADO\",\"label\":\"Mercado\",\"icon\":\"🧺\",\"active\":true}";
        mvc.perform(post("/api/admin/categories").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content(mercado))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/categories").header("Authorization", superAdmin)
                        .contentType(MediaType.APPLICATION_JSON).content(mercado))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/categories").header("Authorization", superAdmin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"con espacio\",\"label\":\"x\",\"icon\":\"x\",\"active\":true}"))
                .andExpect(status().isBadRequest());

        // Se puede usar en un lugar nuevo; con un lugar asignado ya no se puede eliminar
        String place = "{\"name\":\"Mercado Adolfo López Mateos\",\"category\":\"%s\",\"lat\":18.92,\"lng\":-99.23,\"features\":{}}";
        mvc.perform(post("/api/places").header("Authorization", superAdmin).contentType(MediaType.APPLICATION_JSON)
                        .content(place.formatted("MERCADO")))
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/admin/categories/MERCADO").header("Authorization", superAdmin))
                .andExpect(status().isConflict());

        // Desactivada: ya no se ofrece para lugares nuevos
        mvc.perform(put("/api/admin/categories/MERCADO").header("Authorization", superAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Mercado público\",\"icon\":\"🧺\",\"active\":false}"))
                .andExpect(jsonPath("$.label").value("Mercado público"))
                .andExpect(jsonPath("$.places").value(1));
        mvc.perform(post("/api/places").header("Authorization", superAdmin).contentType(MediaType.APPLICATION_JSON)
                        .content(place.formatted("MERCADO")))
                .andExpect(status().isBadRequest());

        // Las categorías base no se eliminan
        mvc.perform(delete("/api/admin/categories/CAFE").header("Authorization", superAdmin))
                .andExpect(status().isConflict());
    }

    @Test
    void eachUserHasOwnProfile() throws Exception {
        String ana = register("Ana", "ana@test.mx");
        String beto = register("Beto", "beto@test.mx");
        long id = idOf("Paraíso del Café");

        mvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/places/" + id + "/reviews").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"comment\":\"Muy amable\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/places/" + id + "/reports").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"OBSTACULO\"}"))
                .andExpect(status().isCreated());

        // Ana ve su actividad; Beto no ve la de Ana
        mvc.perform(get("/api/profile").header("Authorization", ana))
                .andExpect(jsonPath("$.email").value("ana@test.mx"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.reviews").value(1))
                .andExpect(jsonPath("$.openReports").value(1));
        mvc.perform(get("/api/profile/reviews").header("Authorization", ana))
                .andExpect(jsonPath("$[0].placeName").value("El Paraíso del Café"));
        mvc.perform(get("/api/profile/reports").header("Authorization", beto))
                .andExpect(jsonPath("$", hasSize(0)));

        // Cambiar nombre y contraseña
        mvc.perform(put("/api/profile").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Ana López\"}"))
                .andExpect(jsonPath("$.name").value("Ana López"));
        mvc.perform(put("/api/profile/password").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currentPassword\":\"mal\",\"newPassword\":\"nueva123\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/profile/password").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currentPassword\":\"secreto1\",\"newPassword\":\"nueva123\"}"))
                .andExpect(status().isNoContent());
        login("ana@test.mx", "nueva123");
    }
}
