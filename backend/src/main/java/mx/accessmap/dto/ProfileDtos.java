package mx.accessmap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.Review;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;

import java.time.Instant;

/** Perfil del usuario que inició sesión. */
public final class ProfileDtos {

    private ProfileDtos() {}

    public record ProfileDto(Long id, String name, String email, Role role, Instant createdAt,
                             long reviews, long reports, long openReports) {
        public static ProfileDto of(User u, long reviews, long reports, long openReports) {
            return new ProfileDto(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getCreatedAt(),
                    reviews, reports, openReports);
        }
    }

    /** El correo no se cambia: es el usuario con el que se inicia sesión y el que va en el token. */
    public record ProfileUpdateRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String name) {}

    public record PasswordChangeRequest(
            @NotBlank(message = "Escribe tu contraseña actual") String currentPassword,
            @NotBlank(message = "Escribe la nueva contraseña")
            @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres") String newPassword) {}

    /** Reseña propia, con el lugar al que pertenece. */
    public record MyReviewDto(Long id, Long placeId, String placeName, String placeCategory,
                              int rating, String comment, Instant createdAt) {
        public static MyReviewDto of(Review r) {
            return new MyReviewDto(r.getId(), r.getPlace().getId(), r.getPlace().getName(), r.getPlace().getCategory(),
                    r.getRating(), r.getComment(), r.getCreatedAt());
        }
    }
}
