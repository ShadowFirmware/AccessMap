package mx.accessmap.service;

import lombok.RequiredArgsConstructor;
import mx.accessmap.dto.PlaceDtos.*;
import mx.accessmap.dto.ReportDtos.ReportDto;
import mx.accessmap.dto.ReviewDtos.ReviewDto;
import mx.accessmap.model.*;
import mx.accessmap.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceService {

    private final PlaceRepository places;
    private final ReviewRepository reviews;
    private final ReportRepository reports;
    private final UserRepository users;
    private final CategoryService categories;

    /** Radio (grados, ~5 km) en el que se busca el baño adaptado más cercano. */
    private static final double NEAREST_RADIUS = 0.05;

    /**
     * Busca lugares, paginando en la base de datos. Si hay más de {@code limit} resultados se devuelven:
     * <ul>
     *   <li>con {@code near} (búsqueda por texto): los más cercanos a ese punto;</li>
     *   <li>sin {@code near}: primero los que ya tienen datos de accesibilidad.</li>
     * </ul>
     * {@code total} indica cuántos coinciden en realidad.
     */
    public SearchResult search(String q, String category, Set<AccessLevel> levels, Set<String> features,
                               double[] bbox, double[] near, int limit) {
        Specification<Place> spec = PlaceSpecifications.filter(q, category, levels, features, bbox)
                .and((root, cq, cb) -> {
                    if (cq.getResultType() == Long.class || cq.getResultType() == long.class) return null; // conteo
                    if (near != null) {
                        var dLat = cb.diff(root.<Double>get("lat"), near[0]);
                        var dLng = cb.diff(root.<Double>get("lng"), near[1]);
                        cq.orderBy(cb.asc(cb.sum(cb.prod(dLat, dLat), cb.prod(dLng, dLng))));
                    } else {
                        cq.orderBy(
                                cb.asc(cb.selectCase().when(cb.equal(root.get("level"), AccessLevel.DESCONOCIDO), 1).otherwise(0)),
                                cb.asc(cb.lower(root.get("name"))));
                    }
                    return null;
                });
        Page<Place> page = places.findAll(spec, PageRequest.of(0, limit));
        List<Place> all = page.getContent();
        if (all.isEmpty()) return new SearchResult(List.of(), 0);

        Map<Long, Object[]> ratings = reviews.ratingStats().stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> r));
        Map<Long, Long> open = reports.countByPlaceAndStatus(ReportStatus.ABIERTO).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));

        List<PlaceSummary> list = all.stream()
                .map(p -> {
                    Object[] r = ratings.get(p.getId());
                    Double avg = r != null ? ((Number) r[1]).doubleValue() : null;
                    long count = r != null ? ((Number) r[2]).longValue() : 0;
                    return new PlaceSummary(p.getId(), p.getName(), p.getCategory(), p.getLevel(), p.getAddress(),
                            p.getLat(), p.getLng(), p.getFeatures(), avg, count, open.getOrDefault(p.getId(), 0L));
                })
                .toList();
        return new SearchResult(list, page.getTotalElements());
    }

    public PlaceDetail get(Long id) {
        return toDetail(find(id));
    }

    @Transactional
    public PlaceDetail create(PlaceRequest req, User user) {
        categories.requireUsable(req.category(), null);
        Place p = new Place();
        apply(p, req);
        p.setSource(PlaceSource.COMUNIDAD);
        p.setCommunityEdited(true);
        p.setCreatedBy(user);
        return toDetail(places.save(p));
    }

    @Transactional
    public PlaceDetail update(Long id, PlaceRequest req, User user) {
        Place p = find(id);
        categories.requireUsable(req.category(), p.getCategory());
        apply(p, req);
        p.setCommunityEdited(true); // la sincronización con OSM ya no sobrescribe esta información
        p.setUpdatedBy(user);
        p.setUpdatedAt(Instant.now());
        return toDetail(p);
    }

    @Transactional
    public void delete(Long id) {
        places.delete(find(id));
    }

    public Stats stats() {
        Map<AccessLevel, Long> byLevel = new EnumMap<>(AccessLevel.class);
        for (AccessLevel l : AccessLevel.values()) byLevel.put(l, 0L);
        for (Object[] row : places.countGroupedByLevel()) byLevel.put((AccessLevel) row[0], (Long) row[1]);
        return new Stats(places.count(), places.countBySource(PlaceSource.OSM),
                places.countByLevelNot(AccessLevel.DESCONOCIDO), byLevel,
                reports.countByStatus(ReportStatus.ABIERTO), reviews.count(), users.count());
    }

    /* ---------- auxiliares ---------- */

    Place find(Long id) {
        return places.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lugar no encontrado"));
    }

    private void apply(Place p, PlaceRequest req) {
        p.setName(req.name().trim());
        p.setCategory(req.category());
        p.setAddress(blankToNull(req.address()));
        p.setLat(req.lat());
        p.setLng(req.lng());
        p.setDescription(blankToNull(req.description()));
        p.setFeatures(req.features() != null ? req.features() : new Features());
        p.setPhone(blankToNull(req.phone()));
        p.setWebsite(blankToNull(req.website()));
        p.setOpeningHours(blankToNull(req.openingHours()));
    }

    private PlaceDetail toDetail(Place p) {
        List<ReviewDto> rv = p.getReviews().stream().map(ReviewDto::of).toList();
        List<ReportDto> rp = p.getReports().stream().map(ReportDto::of).toList();
        Double avg = rv.isEmpty() ? null : rv.stream().mapToInt(ReviewDto::rating).average().orElse(0);
        long open = rp.stream().filter(r -> r.status() == ReportStatus.ABIERTO).count();
        Nearest nearest = Boolean.TRUE.equals(p.getFeatures().getBano()) ? null : nearestBathroom(p);
        User c = p.getCreatedBy();
        User u = p.getUpdatedBy();
        return new PlaceDetail(p.getId(), p.getName(), p.getCategory(), p.getLevel(), p.getAddress(),
                p.getLat(), p.getLng(), p.getFeatures(), p.getDescription(),
                p.getPhone(), p.getWebsite(), p.getOpeningHours(),
                p.getSource(),
                p.getOsmId() != null ? "https://www.openstreetmap.org/" + p.getOsmType() + "/" + p.getOsmId() : null,
                p.getOsmSyncedAt(), p.isCommunityEdited(),
                avg, rv.size(), open,
                c != null ? c.getId() : null, c != null ? c.getName() : null, p.getCreatedAt(),
                u != null ? u.getName() : null, p.getUpdatedAt(),
                nearest, rv, rp);
    }

    private Nearest nearestBathroom(Place from) {
        double r = NEAREST_RADIUS;
        return places.findByFeaturesBanoTrueAndLatBetweenAndLngBetween(
                        from.getLat() - r, from.getLat() + r, from.getLng() - r, from.getLng() + r).stream()
                .filter(q -> !q.getId().equals(from.getId()))
                .map(q -> new Nearest(q.getId(), q.getName(), distanceMeters(from.getLat(), from.getLng(), q.getLat(), q.getLng())))
                .min(Comparator.comparingDouble(Nearest::distance))
                .orElse(null);
    }

    /** Distancia en metros (fórmula de Haversine). */
    static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6_371_000, dLat = Math.toRadians(lat2 - lat1), dLng = Math.toRadians(lng2 - lng1);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
