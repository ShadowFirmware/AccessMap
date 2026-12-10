package mx.accessmap.repository;

import mx.accessmap.model.Review;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Optional<Review> findByPlaceIdAndUserId(Long placeId, Long userId);

    @EntityGraph(attributePaths = {"place"})
    List<Review> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    /** Filas: [placeId, promedio, total]. */
    @Query("select r.place.id, avg(r.rating), count(r) from Review r group by r.place.id")
    List<Object[]> ratingStats();
}
