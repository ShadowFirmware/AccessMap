package mx.accessmap.model;

/**
 * Roles del sistema:
 * <ul>
 *   <li>{@code USER}: consulta el mapa, deja reseñas, levanta reportes y administra su perfil.</li>
 *   <li>{@code SUPERADMIN}: además administra los catálogos de lugares y categorías,
 *       resuelve cualquier reporte, borra reseñas e importa de OpenStreetMap.</li>
 * </ul>
 */
public enum Role {
    USER, SUPERADMIN
}
