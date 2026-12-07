package mx.accessmap.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "places",
        indexes = {
                @Index(name = "idx_place_category", columnList = "category"),
                @Index(name = "idx_place_level", columnList = "level"),
                @Index(name = "idx_place_lat_lng", columnList = "lat, lng")
        },
        uniqueConstraints = @UniqueConstraint(name = "uk_place_osm", columnNames = {"osm_type", "osm_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Place {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    /** De dónde vienen los datos: importado de OpenStreetMap o agregado por la comunidad. */
    // Columna nullable a propósito: así "ddl-auto: update" puede agregarla a una tabla que ya tiene filas.
    // LegacyDataCleanup rellena los valores faltantes al arrancar.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR y no ENUM de SQL: así se pueden agregar valores nuevos
    @Column(length = 20)
    private PlaceSource source = PlaceSource.COMUNIDAD;

    /** Tipo de elemento en OSM: node, way o relation (solo si source = OSM). */
    @Column(name = "osm_type", length = 10)
    private String osmType;

    @Column(name = "osm_id")
    private Long osmId;

    /** Última sincronización con OpenStreetMap. */
    private Instant osmSyncedAt;

    /**
     * true si alguien de la comunidad editó la accesibilidad: a partir de ahí la
     * sincronización con OSM ya no sobrescribe el nivel ni las instalaciones.
     */
    @Column
    private Boolean communityEdited = false;

    public boolean isCommunityEdited() {
        return Boolean.TRUE.equals(communityEdited);
    }

    @Column(length = 40)
    private String phone;

    @Column(length = 255)
    private String website;

    @Column(length = 255)
    private String openingHours;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR y no ENUM de SQL: así se pueden agregar valores nuevos
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(length = 150)
    private String address;

    @Column(nullable = false)
    private double lat;

    @Column(nullable = false)
    private double lng;

    /**
     * Nivel de accesibilidad. No se asigna a mano: siempre se calcula a partir de las instalaciones
     * ({@link Features#computeLevel()}). Se guarda en la base para poder filtrar y ordenar.
     */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR y no ENUM de SQL: así se pueden agregar valores nuevos
    @Column(nullable = false, length = 20)
    @Setter(lombok.AccessLevel.NONE)
    private AccessLevel level = AccessLevel.DESCONOCIDO;

    @Column(length = 500)
    private String description;

    @Embedded
    private Features features = new Features();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant updatedAt;

    /**
     * Hibernate devuelve {@code null} para un @Embedded cuyas columnas son todas nulas
     * (un lugar sin ningún dato de instalaciones); aquí se normaliza a un objeto vacío.
     */
    public Features getFeatures() {
        if (features == null) features = new Features();
        return features;
    }

    public void setFeatures(Features features) {
        this.features = features != null ? features : new Features();
        this.level = this.features.computeLevel();
    }

    /** Por si alguien modificó las instalaciones directamente (getFeatures().setX(...)). */
    @PrePersist
    @PreUpdate
    void syncLevel() {
        level = getFeatures().computeLevel();
    }

    @OneToMany(mappedBy = "place", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<Review> reviews = new ArrayList<>();

    @OneToMany(mappedBy = "place", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<Report> reports = new ArrayList<>();
}
