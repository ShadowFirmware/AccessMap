package mx.accessmap.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import mx.accessmap.model.AccessLevel;
import mx.accessmap.model.Category;
import mx.accessmap.model.Features;
import mx.accessmap.model.PlaceSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class PlaceDtos {

    private PlaceDtos() {}

    /** Datos para crear o editar un lugar. El nivel no se envía: se calcula a partir de {@code features}. */
    public record PlaceRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 150) String name,
            @NotNull(message = "La categoría es obligatoria") Category category,
            @Size(max = 150) String address,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
            @Size(max = 500) String description,
            @NotNull @Valid Features features,
            @Size(max = 40) String phone,
            @Size(max = 255) String website,
            @Size(max = 255) String openingHours) {}

    /** Versión resumida para la lista y los marcadores del mapa. */
    public record PlaceSummary(
            Long id, String name, Category category, AccessLevel level, String address,
            double lat, double lng, Features features,
            Double avgRating, long reviewCount, long openReports) {}

    public record Nearest(Long id, String name, double distance) {}

    public record PlaceDetail(
            Long id, String name, Category category, AccessLevel level, String address,
            double lat, double lng, Features features, String description,
            String phone, String website, String openingHours,
            PlaceSource source, String osmUrl, Instant osmSyncedAt, boolean communityEdited,
            Double avgRating, long reviewCount, long openReports,
            Long createdById, String createdByName, Instant createdAt,
            String updatedByName, Instant updatedAt,
            Nearest nearestBathroom,
            List<ReviewDtos.ReviewDto> reviews,
            List<ReportDtos.ReportDto> reports) {}

    /** Resultado de búsqueda: los lugares (ya recortados a {@code limit}) y el total que coincide. */
    public record SearchResult(List<PlaceSummary> places, long total) {}

    public record Stats(long totalPlaces, long osmPlaces, long withAccessData, Map<AccessLevel, Long> byLevel,
                        long openReports, long reviews, long users) {}
}
