package mx.accessmap.repository;

import jakarta.persistence.criteria.Predicate;
import mx.accessmap.model.AccessLevel;
import mx.accessmap.model.Category;
import mx.accessmap.model.Features;
import mx.accessmap.model.Place;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Filtros dinámicos para la búsqueda de lugares. */
public final class PlaceSpecifications {

    private PlaceSpecifications() {}

    /**
     * @param bbox área visible del mapa [sur, oeste, norte, este] o {@code null} para no limitar
     */
    public static Specification<Place> filter(String query, Category category,
                                              Collection<AccessLevel> levels, Collection<String> features,
                                              double[] bbox) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (bbox != null) {
                predicates.add(cb.between(root.get("lat"), bbox[0], bbox[2]));
                predicates.add(cb.between(root.get("lng"), bbox[1], bbox[3]));
            }

            if (query != null && !query.isBlank()) {
                String like = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("address")), like)));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (levels != null && !levels.isEmpty()) {
                predicates.add(root.get("level").in(levels));
            }
            if (features != null) {
                for (String f : features) {
                    if (Features.KEYS.contains(f)) {
                        predicates.add(cb.isTrue(root.get("features").get(f)));
                    }
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
