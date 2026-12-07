package mx.accessmap.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;

import java.time.Instant;

/** Catálogo de usuarios (solo superadministrador). */
public final class UserAdminDtos {

    private UserAdminDtos() {}

    public record UserCreateRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo no válido") @Size(max = 120) String email,
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres") String password,
            @NotNull(message = "El rol es obligatorio") Role role) {}

    /** {@code password} es opcional: si viene vacía, se conserva la actual. */
    public record UserUpdateRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo no válido") @Size(max = 120) String email,
            @Size(max = 72, message = "La contraseña debe tener máximo 72 caracteres") String password,
            @NotNull(message = "El rol es obligatorio") Role role,
            @NotNull(message = "Indica si la cuenta está activa") Boolean active) {}

    public record AdminUserDto(Long id, String name, String email, Role role, boolean active, Instant createdAt) {
        public static AdminUserDto of(User u) {
            return new AdminUserDto(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.isActive(), u.getCreatedAt());
        }
    }
}
