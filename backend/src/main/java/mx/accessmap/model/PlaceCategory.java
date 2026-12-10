package mx.accessmap.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Catálogo de categorías de lugares. {@code Place.category} guarda el {@link #code}. */
@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
public class PlaceCategory {

    /** Clave en mayúsculas, p. ej. RESTAURANTE. No cambia una vez creada. */
    @Id
    @Column(length = 20)
    private String code;

    @Column(nullable = false, length = 60)
    private String label;

    /** Emoji que se muestra en el mapa y en la lista. */
    @Column(nullable = false, length = 16)
    private String icon;

    /** Una categoría inactiva ya no se ofrece al agregar lugares; los que ya la tienen la conservan. */
    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public PlaceCategory(String code, String label, String icon, int sortOrder) {
        this.code = code;
        this.label = label;
        this.icon = icon;
        this.sortOrder = sortOrder;
    }

    /** Las categorías base las usa la importación de OpenStreetMap: se pueden editar pero no eliminar. */
    public boolean isBuiltIn() {
        return Category.isBuiltIn(code);
    }
}
