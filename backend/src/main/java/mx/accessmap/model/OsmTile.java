package mx.accessmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Zona del mapa ya importada de OpenStreetMap. El mapa se divide en cuadros de 0.1° (unos 11 km);
 * cuando alguien mira una zona que aún no está, se importa en ese momento.
 * También guarda marcas especiales, como la importación nacional de lugares con datos de accesibilidad.
 */
@Entity
@Table(name = "osm_tiles")
@Getter
@Setter
@NoArgsConstructor
public class OsmTile {

    /** "fila:columna" del cuadro, o el nombre de una marca especial (p. ej. "pais:MX:accesibles"). */
    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false)
    private Instant importedAt;


    public OsmTile(String id, Instant importedAt) {
        this.id = id;
        this.importedAt = importedAt;
    }
}
