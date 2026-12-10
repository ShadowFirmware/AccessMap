package mx.accessmap.repository;

import mx.accessmap.model.PlaceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlaceCategoryRepository extends JpaRepository<PlaceCategory, String> {

    List<PlaceCategory> findAllByOrderBySortOrderAscLabelAsc();

    boolean existsByCodeAndActiveTrue(String code);
}
