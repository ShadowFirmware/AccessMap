package mx.accessmap.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.Role;
import mx.accessmap.model.User;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo no válido") @Size(max = 120) String email,
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres") String password) {}

    public record LoginRequest(
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo no válido") String email,
            @NotBlank(message = "La contraseña es obligatoria") String password) {}

    public record UserDto(Long id, String name, String email, Role role) {
        public static UserDto of(User u) {
            return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole());
        }
    }

    public record AuthResponse(String token, UserDto user) {}
}
