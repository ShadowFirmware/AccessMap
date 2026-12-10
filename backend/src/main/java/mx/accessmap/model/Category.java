package mx.accessmap.model;

/**
 * Categorías base. Son las que asigna la importación de OpenStreetMap ({@code OsmMapper}) y con las que se
 * siembra el catálogo {@link PlaceCategory} la primera vez. El superadministrador puede renombrarlas,
 * cambiarles el icono o desactivarlas, y agregar categorías nuevas para los lugares de la comunidad.
 */
public enum Category {
    RESTAURANTE("Restaurante", "🍽️"),
    CAFE("Cafetería", "☕"),
    TIENDA("Tienda / comercio", "🛍️"),
    SALUD("Salud", "🏥"),
    EDUCACION("Educación", "🎓"),
    CULTURA("Cultura / museo", "🏛️"),
    GOBIERNO("Oficina de gobierno", "🏢"),
    TRANSPORTE("Transporte", "🚌"),
    BANCO("Banco", "🏦"),
    HOTEL("Hotel", "🏨"),
    PARQUE("Parque", "🌳"),
    SANITARIO("Sanitario público", "🚻");

    private final String label;
    private final String icon;

    Category(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public String icon() {
        return icon;
    }

    public static boolean isBuiltIn(String code) {
        for (Category c : values()) if (c.name().equals(code)) return true;
        return false;
    }
}
