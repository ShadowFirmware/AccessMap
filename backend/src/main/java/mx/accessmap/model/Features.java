package mx.accessmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Instalaciones de accesibilidad. Cada valor puede ser
 * {@code true} (sí tiene), {@code false} (no tiene) o {@code null} (sin datos).
 */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Features {

    /** Nombres de campo válidos para filtrar. */
    public static final Set<String> KEYS =
            Set.of("rampa", "elevador", "bano", "estacionamiento", "puerta", "braille", "lsm", "perro");

    /** Instalaciones necesarias para "Totalmente accesible" (de 8). */
    public static final int MIN_TOTAL = 5;

    @Column(name = "f_rampa")           private Boolean rampa;
    @Column(name = "f_elevador")        private Boolean elevador;
    @Column(name = "f_bano")            private Boolean bano;
    @Column(name = "f_estacionamiento") private Boolean estacionamiento;
    @Column(name = "f_puerta")          private Boolean puerta;
    @Column(name = "f_braille")         private Boolean braille;
    @Column(name = "f_lsm")             private Boolean lsm;
    @Column(name = "f_perro")           private Boolean perro;

    private List<Boolean> values() {
        return Arrays.asList(rampa, elevador, bano, estacionamiento, puerta, braille, lsm, perro);
    }

    /** Cuántas instalaciones están confirmadas ("sí"). */
    public int countAvailable() {
        return (int) values().stream().filter(Boolean.TRUE::equals).count();
    }

    /**
     * Nivel de accesibilidad según cuántas instalaciones tiene el lugar:
     * <ul>
     *   <li>5 a 8 → totalmente accesible</li>
     *   <li>1 a 4 → parcialmente accesible</li>
     *   <li>0, con al menos un dato ("no") → no accesible</li>
     *   <li>ningún dato → sin información</li>
     * </ul>
     * La misma regla está en {@code constants.js} (frontend) y en {@code LegacyDataCleanup} (SQL).
     */
    public AccessLevel computeLevel() {
        int yes = countAvailable();
        if (yes >= MIN_TOTAL) return AccessLevel.TOTAL;
        if (yes >= 1) return AccessLevel.PARCIAL;
        return values().stream().anyMatch(Objects::nonNull) ? AccessLevel.NO_ACCESIBLE : AccessLevel.DESCONOCIDO;
    }
}
