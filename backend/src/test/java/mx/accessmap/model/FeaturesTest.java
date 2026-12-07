package mx.accessmap.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Regla del nivel: 5–8 instalaciones = total, 1–4 = parcial, 0 = no accesible, sin datos = sin información. */
class FeaturesTest {

    private static Features withYes(int n) {
        Boolean[] v = new Boolean[8];
        for (int i = 0; i < n; i++) v[i] = true;
        return new Features(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]);
    }

    @Test
    void levelDependsOnHowManyFeaturesThePlaceHas() {
        for (int n = 5; n <= 8; n++) assertEquals(AccessLevel.TOTAL, withYes(n).computeLevel(), n + " instalaciones");
        for (int n = 1; n <= 4; n++) assertEquals(AccessLevel.PARCIAL, withYes(n).computeLevel(), n + " instalaciones");
    }

    @Test
    void zeroFeaturesIsNotAccessibleOnlyIfThereIsData() {
        assertEquals(AccessLevel.DESCONOCIDO, new Features().computeLevel(), "todo sin datos");
        Features allNo = new Features(false, false, false, false, false, false, false, false);
        assertEquals(AccessLevel.NO_ACCESIBLE, allNo.computeLevel());
        Features oneNo = new Features();
        oneNo.setRampa(false);
        assertEquals(AccessLevel.NO_ACCESIBLE, oneNo.computeLevel(), "un \"no\" y el resto sin datos");
    }

    @Test
    void unknownValuesDoNotCount() {
        Features f = withYes(4);
        f.setLsm(false);
        assertEquals(AccessLevel.PARCIAL, f.computeLevel());
        f.setPerro(true);
        assertEquals(AccessLevel.TOTAL, f.computeLevel());
    }
}
