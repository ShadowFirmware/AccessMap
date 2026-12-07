package mx.accessmap.model;

/**
 * Roles del sistema, de menor a mayor privilegio. Cada rol incluye los permisos de los anteriores:
 * <ul>
 *   <li>{@code USER}: agrega y edita lugares, deja reseñas y reportes.</li>
 *   <li>{@code ADMIN} (moderador): además elimina lugares, reseñas, resuelve cualquier reporte e importa de OSM.</li>
 *   <li>{@code SUPERADMIN}: además administra los catálogos (usuarios y categorías).</li>
 * </ul>
 */
public enum Role {
    USER, ADMIN, SUPERADMIN;

    /** true si este rol tiene al menos los permisos de {@code other}. */
    public boolean includes(Role other) {
        return compareTo(other) >= 0;
    }
}
