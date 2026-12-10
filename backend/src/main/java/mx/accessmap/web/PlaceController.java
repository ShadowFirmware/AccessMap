package mx.accessmap.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.PlaceDtos.*;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.dto.ReportDtos.ReportRequest;
import mx.accessmap.dto.ReviewDtos.ReviewDto;
import mx.accessmap.dto.ReviewDtos.ReviewRequest;
import mx.accessmap.model.AccessLevel;
import mx.accessmap.model.User;
import mx.accessmap.service.PlaceService;
import mx.accessmap.service.ReportService;
import mx.accessmap.service.ReviewService;
import mx.accessmap.osm.OsmAreaLoader;
import mx.accessmap.osm.OsmProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {

    private final PlaceService placeService;
    private final ReviewService reviewService;
    private final ReportService reportService;
    private final OsmAreaLoader areaLoader;

    /**
     * Busca lugares. Ejemplo:
     * {@code GET /api/places?bbox=18.90,-99.25,18.94,-99.21&levels=TOTAL,PARCIAL&features=rampa,bano}
     * <ul>
     *   <li>{@code bbox} = sur,oeste,norte,este (área visible del mapa). Si esa zona aún no se ha importado de
     *       OpenStreetMap, se importa en segundo plano y el encabezado {@code X-Osm-Pending} indica cuántos
     *       cuadros faltan: conviene repetir la consulta unos segundos después. {@code X-Osm-Unavailable} indica
     *       cuántos no se pudieron traer porque OpenStreetMap no respondió (se reintentan más tarde).</li>
     *   <li>{@code near} = lat,lng: con una búsqueda por texto, devuelve primero los lugares más cercanos.</li>
     *   <li>El encabezado {@code X-Total-Count} indica cuántos lugares coinciden aunque la respuesta se recorte
     *       a {@code limit}.</li>
     * </ul>
     */
    @GetMapping
    public ResponseEntity<List<PlaceSummary>> search(@RequestParam(required = false) String q,
                                                     @RequestParam(required = false) String category,
                                                     @RequestParam(required = false) Set<AccessLevel> levels,
                                                     @RequestParam(required = false) Set<String> features,
                                                     @RequestParam(required = false) String bbox,
                                                     @RequestParam(required = false) String near,
                                                     @RequestParam(defaultValue = "400") int limit) {
        double[] box = null;
        if (bbox != null && !bbox.isBlank()) {
            try {
                box = OsmProperties.parseBbox(bbox);
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parámetro bbox inválido");
            }
        }
        double[] point = null;
        if (near != null && !near.isBlank()) {
            try {
                String[] p = near.split(",");
                point = new double[]{Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim())};
            } catch (RuntimeException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parámetro near inválido (lat,lng)");
            }
        }
        OsmAreaLoader.ZoneStatus zone = box != null ? areaLoader.request(box) : new OsmAreaLoader.ZoneStatus(0, 0);
        SearchResult r = placeService.search(q, category, levels, features, box, point, Math.max(1, Math.min(limit, 1000)));
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(r.total()))
                .header("X-Osm-Pending", String.valueOf(zone.loading()))
                .header("X-Osm-Unavailable", String.valueOf(zone.unavailable()))
                .body(r.places());
    }

    @GetMapping("/{id}")
    public PlaceDetail get(@PathVariable Long id) {
        return placeService.get(id);
    }

    /* Catálogo de lugares: alta, edición y baja solo del superadministrador.
       Los usuarios avisan de datos incorrectos con un reporte (POST /{id}/reports). */

    @PostMapping
    @PreAuthorize("hasRole('SUPERADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public PlaceDetail create(@Valid @RequestBody PlaceRequest req, @AuthenticationPrincipal User user) {
        return placeService.create(req, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public PlaceDetail update(@PathVariable Long id, @Valid @RequestBody PlaceRequest req,
                              @AuthenticationPrincipal User user) {
        return placeService.update(id, req, user);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        placeService.delete(id);
    }

    @PostMapping("/{id}/reviews")
    public ReviewDto review(@PathVariable Long id, @Valid @RequestBody ReviewRequest req,
                            @AuthenticationPrincipal User user) {
        return reviewService.upsert(id, req, user);
    }

    @PostMapping("/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDto report(@PathVariable Long id, @Valid @RequestBody ReportRequest req,
                            @AuthenticationPrincipal User user) {
        return reportService.create(id, req, user);
    }
}
