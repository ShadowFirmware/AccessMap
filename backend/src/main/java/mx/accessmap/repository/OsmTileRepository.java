package mx.accessmap.repository;

import mx.accessmap.model.OsmTile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface OsmTileRepository extends JpaRepository<OsmTile, String> {

    /** Cuadros ya importados y vigentes (importados después de {@code since}). */
    List<OsmTile> findByIdInAndImportedAtAfter(Collection<String> ids, Instant since);
}
