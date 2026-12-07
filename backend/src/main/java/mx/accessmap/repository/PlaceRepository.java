package mx.accessmap.repository;

import mx.accessmap.model.AccessLevel;
import mx.accessmap.model.Place;
import mx.accessmap.model.PlaceSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface PlaceRepository extends JpaRepository<Place, Long>, JpaSpecificationExecutor<Place> {

    /** Lugares con baño adaptado en un área (para calcular el más cercano). */
    List<Place> findByFeaturesBanoTrueAndLatBetweenAndLngBetween(double south, double north, double west, double east);

    List<Place> findByOsmIdIn(Collection<Long> osmIds);

    long countBySource(PlaceSource source);

    long countByLevelNot(AccessLevel level);

    long countByCategory(String category);

    @Query("select p.category, count(p) from Place p group by p.category")
    List<Object[]> countGroupedByCategory();

    @Query("select p.level, count(p) from Place p group by p.level")
    List<Object[]> countGroupedByLevel();
}
