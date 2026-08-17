package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class BurstGeometryTest {

    private static final double DELTA = 1e-6;

    private RandomGenerator fast() {
        return new Random(42L);
    }

    @Test
    void alleFormerGirBedtOmAntall() {
        for (BurstShape form : BurstShape.values()) {
            assertEquals(20, BurstGeometry.punkter(form, 20, 1.5, fast()).size(),
                    form + " ga feil antall punkter");
        }
    }

    @Test
    void alleFormerTaalerAntallNull() {
        for (BurstShape form : BurstShape.values()) {
            assertTrue(BurstGeometry.punkter(form, 0, 1.5, fast()).isEmpty());
        }
    }

    @Test
    void punktLiggerInnenforRadien() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.PUNKT, 200, 1.5, fast())) {
            assertTrue(p.lengde() <= 1.5 + DELTA, "punkt utenfor radius: " + p.lengde());
        }
    }

    @Test
    void ringLiggerPaaRadien() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.RING, 24, 1.5, fast())) {
            assertEquals(1.5, p.lengdeXZ(), DELTA);
        }
    }

    @Test
    void ringErFlat() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.RING, 24, 1.5, fast())) {
            assertEquals(0.0, p.y(), DELTA);
        }
    }

    @Test
    void kuleLiggerPaaOverflaten() {
        for (Vec3 p : BurstGeometry.punkter(BurstShape.KULE, 50, 1.5, fast())) {
            assertEquals(1.5, p.lengde(), 1e-3);
        }
    }

    @Test
    void soeyleStigerOgHolderSegSmal() {
        List<Vec3> p = BurstGeometry.punkter(BurstShape.SOEYLE, 20, 1.5, fast());
        for (int i = 1; i < p.size(); i++) {
            assertTrue(p.get(i).y() >= p.get(i - 1).y(), "søylen skal stige");
        }
        for (Vec3 v : p) {
            assertTrue(v.lengdeXZ() <= 1.5 * 0.3 + DELTA, "søylen skal være smal");
            assertTrue(v.y() <= 1.5 * 2.0 + DELTA, "søylen skal ikke vokse forbi høyden");
        }
    }

    @Test
    void erDeterministiskMedSammeFroe() {
        assertEquals(
                BurstGeometry.punkter(BurstShape.PUNKT, 10, 1.0, new Random(7L)),
                BurstGeometry.punkter(BurstShape.PUNKT, 10, 1.0, new Random(7L)));
    }

    @Test
    void radiusNullKollapserTilOrigo() {
        for (BurstShape form : BurstShape.values()) {
            for (Vec3 p : BurstGeometry.punkter(form, 5, 0.0, fast())) {
                assertEquals(0.0, p.lengde(), DELTA, form + " skal kollapse ved radius 0");
            }
        }
    }
}
