package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PatternMathTest {

    private static final double DELTA = 1e-6;

    @Nested
    class SkalertAntall {

        @Test
        void fullIntensitetGirUendretAntall() {
            assertEquals(6, PatternMath.skalertAntall(6, 1.0));
        }

        @Test
        void combatIntensitetReduserer() {
            // 6 * 0.35 = 2.1 -> 2
            assertEquals(2, PatternMath.skalertAntall(6, 0.35));
        }

        @Test
        void gaarAldriTilNullNaarAntalletErPositivt() {
            // En dempet effekt skal bli mindre, ikke forsvinne.
            assertEquals(1, PatternMath.skalertAntall(1, 0.01));
        }

        @Test
        void nullInnGirNullUt() {
            assertEquals(0, PatternMath.skalertAntall(0, 1.0));
        }
    }

    @Nested
    class Sirkel {

        @Test
        void girRiktigAntallPunkter() {
            assertEquals(6, PatternMath.punkter(Pattern.SIRKEL, 0L, 6, 1.0).size());
        }

        @Test
        void allePunkterHarSammeRadius() {
            for (Vec3 p : PatternMath.punkter(Pattern.SIRKEL, 13L, 8, 1.0)) {
                assertEquals(0.6, p.lengdeXZ(), DELTA);
            }
        }

        @Test
        void liggerVedFoettene() {
            for (Vec3 p : PatternMath.punkter(Pattern.SIRKEL, 13L, 8, 1.0)) {
                assertEquals(0.1, p.y(), DELTA);
            }
        }

        @Test
        void roterer() {
            Vec3 tidlig = PatternMath.punkter(Pattern.SIRKEL, 0L, 4, 1.0).getFirst();
            Vec3 senere = PatternMath.punkter(Pattern.SIRKEL, 25L, 4, 1.0).getFirst();
            assertTrue(Math.abs(tidlig.x() - senere.x()) > DELTA,
                    "sirkelen skal rotere over tid");
        }
    }

    @Nested
    class Spiral {

        @Test
        void stigerJevnt() {
            List<Vec3> p = PatternMath.punkter(Pattern.SPIRAL, 0L, 6, 1.0);
            for (int i = 1; i < p.size(); i++) {
                assertTrue(p.get(i).y() > p.get(i - 1).y(),
                        "y skal stige monotont gjennom spiralen");
            }
        }

        @Test
        void holderSegInnenforHoeyden() {
            for (Vec3 p : PatternMath.punkter(Pattern.SPIRAL, 7L, 10, 1.0)) {
                assertTrue(p.y() >= 0.0 && p.y() <= 2.0, "y utenfor [0, 2]: " + p.y());
            }
        }

        @Test
        void harKonstantRadius() {
            for (Vec3 p : PatternMath.punkter(Pattern.SPIRAL, 7L, 10, 1.0)) {
                assertEquals(0.5, p.lengdeXZ(), DELTA);
            }
        }
    }

    @Nested
    class Fotspor {

        @Test
        void girAldriMerEnnToPunkter() {
            assertEquals(2, PatternMath.punkter(Pattern.FOTSPOR, 0L, 12, 1.0).size());
        }

        @Test
        void vekslerSide() {
            double foerst = PatternMath.punkter(Pattern.FOTSPOR, 0L, 1, 1.0).getFirst().x();
            double senere = PatternMath.punkter(Pattern.FOTSPOR, 5L, 1, 1.0).getFirst().x();
            assertTrue(foerst * senere < 0, "fotsporene skal veksle mellom venstre og høyre");
        }

        @Test
        void liggerPaaBakken() {
            for (Vec3 p : PatternMath.punkter(Pattern.FOTSPOR, 0L, 2, 1.0)) {
                assertTrue(p.y() < 0.2, "fotspor skal ligge lavt, var " + p.y());
            }
        }
    }

    @Nested
    class Orbit {

        @Test
        void girAldriMerEnnTrePunkter() {
            assertEquals(3, PatternMath.punkter(Pattern.ORBIT, 0L, 9, 1.0).size());
        }

        @Test
        void liggerVedOverkroppen() {
            for (Vec3 p : PatternMath.punkter(Pattern.ORBIT, 3L, 3, 1.0)) {
                assertEquals(1.0, p.y(), DELTA);
            }
        }
    }

    @Nested
    class Puls {

        @Test
        void allePunkterIEnRenderHarSammeRadius() {
            List<Vec3> p = PatternMath.punkter(Pattern.PULS, 11L, 8, 1.0);
            double radius = p.getFirst().lengdeXZ();
            for (Vec3 v : p) {
                assertEquals(radius, v.lengdeXZ(), DELTA);
            }
        }

        @Test
        void radiusHolderSegInnenforGrensene() {
            for (long tick = 0; tick < 100; tick++) {
                for (Vec3 p : PatternMath.punkter(Pattern.PULS, tick, 4, 1.0)) {
                    double r = p.lengdeXZ();
                    assertTrue(r >= 0.2 - DELTA && r <= 1.2 + DELTA, "radius " + r);
                }
            }
        }

        @Test
        void radiusVarierer() {
            double a = PatternMath.punkter(Pattern.PULS, 0L, 4, 1.0).getFirst().lengdeXZ();
            double b = PatternMath.punkter(Pattern.PULS, 25L, 4, 1.0).getFirst().lengdeXZ();
            assertTrue(Math.abs(a - b) > 0.1, "pulsen skal utvide og trekke seg sammen");
        }
    }

    @Nested
    class Helix {

        @Test
        void deToTraadeneErIMotfase() {
            List<Vec3> p = PatternMath.punkter(Pattern.HELIX, 0L, 8, 1.0);
            // Indeks 0 og 1 tilhører hver sin tråd på samme høyde.
            Vec3 a = p.get(0);
            Vec3 b = p.get(1);
            assertEquals(a.y(), b.y(), DELTA, "tråd-parene skal ligge på samme høyde");
            assertEquals(-a.x(), b.x(), DELTA, "trådene skal være π ute av fase");
            assertEquals(-a.z(), b.z(), DELTA, "trådene skal være π ute av fase");
        }

        @Test
        void holderSegInnenforHoeyden() {
            for (Vec3 p : PatternMath.punkter(Pattern.HELIX, 4L, 10, 1.0)) {
                assertTrue(p.y() >= 0.0 && p.y() <= 2.0, "y utenfor [0, 2]: " + p.y());
            }
        }
    }

    @Test
    void alleMoenstreTaalerAntallNull() {
        for (Pattern m : Pattern.values()) {
            assertTrue(PatternMath.punkter(m, 0L, 0, 1.0).isEmpty(),
                    m + " skal gi tom liste ved antall 0");
        }
    }

    @Test
    void alleMoenstreGirEndeligeTall() {
        for (Pattern m : Pattern.values()) {
            for (Vec3 p : PatternMath.punkter(m, 42L, 6, 1.0)) {
                assertFalse(Double.isNaN(p.x()) || Double.isNaN(p.y()) || Double.isNaN(p.z()),
                        m + " produserte NaN");
            }
        }
    }
}
