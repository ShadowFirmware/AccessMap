package mx.accessmap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import mx.accessmap.model.PlaceCategory;

public final class CategoryDtos {

    private CategoryDtos() {}

    /** {@code code} solo se usa al crear; al editar se ignora. */
    public record CategoryRequest(
            @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,19}$",
                    message = "La clave va en mayúsculas, sin espacios ni acentos (2 a 20 caracteres)") String code,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 60) String label,
            @NotBlank(message = "El icono es obligatorio") @Size(max = 16) String icon,
            @NotNull(message = "Indica si está activa") Boolean active,
            Integer sortOrder) {}

    public record CategoryDto(String code, String label, String icon, boolean active, int sortOrder,
                              boolean builtIn, long places) {
        public static CategoryDto of(PlaceCategory c, long places) {
            return new CategoryDto(c.getCode(), c.getLabel(), c.getIcon(), c.isActive(), c.getSortOrder(),
                    c.isBuiltIn(), places);
        }
    }
}
