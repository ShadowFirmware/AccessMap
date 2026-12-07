package mx.accessmap.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.Review;

import java.time.Instant;

public final class ReviewDtos {

    private ReviewDtos() {}

    public record ReviewRequest(
            @NotNull(message = "La calificación es obligatoria")
            @Min(value = 1, message = "Mínimo 1 estrella") @Max(value = 5, message = "Máximo 5 estrellas") Integer rating,
            @Size(max = 500) String comment) {}

    public record ReviewDto(Long id, Long placeId, Long userId, String author, int rating, String comment, Instant createdAt) {
        public static ReviewDto of(Review r) {
            return new ReviewDto(r.getId(), r.getPlace().getId(), r.getUser().getId(), r.getUser().getName(),
                    r.getRating(), r.getComment(), r.getCreatedAt());
        }
    }
}
