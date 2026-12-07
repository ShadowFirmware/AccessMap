package mx.accessmap.repository;

import mx.accessmap.model.Report;
import mx.accessmap.model.ReportStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    @EntityGraph(attributePaths = {"place", "user", "resolvedBy"})
    List<Report> findByStatusOrderByCreatedAtDesc(ReportStatus status);

    @EntityGraph(attributePaths = {"place", "user", "resolvedBy"})
    List<Report> findAllByOrderByCreatedAtDesc();

    long countByStatus(ReportStatus status);

    @EntityGraph(attributePaths = {"place", "user", "resolvedBy"})
    List<Report> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, ReportStatus status);

    /** Filas: [placeId, reportes con el estado indicado]. */
    @Query("select r.place.id, count(r) from Report r where r.status = :status group by r.place.id")
    List<Object[]> countByPlaceAndStatus(@Param("status") ReportStatus status);
}
