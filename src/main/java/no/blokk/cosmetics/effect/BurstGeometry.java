package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Geometrien bak treff- og dødseffekter. Punktene er forskyvninger fra
 * effektens origo. Bukkit-fri og dermed enhetstestbar.
 */
public final class BurstGeometry {

    /** Hvor smal en søyle er i forhold til radien. */
    private static final double SOEYLE_BREDDE = 0.3;
    /** Hvor høy en søyle er i forhold til radien. */
    private static final double SOEYLE_HOEYDE = 2.0;

    private BurstGeometry() {
    }

    public static List<Vec3> punkter(BurstShape form, int antall, double radius,
                                     RandomGenerator tilfeldig) {
        if (antall <= 0) {
            return List.of();
        }
        return switch (form) {
            case PUNKT -> punkt(antall, radius, tilfeldig);
            case RING -> ring(antall, radius);
            case KULE -> kule(antall, radius);
            case SOEYLE -> soeyle(antall, radius, tilfeldig);
        };
    }

    /** Jevnt fordelt inne i en kule. Kubikkroten hindrer klumping i sentrum. */
    private static List<Vec3> punkt(int antall, double radius, RandomGenerator tilfeldig) {
        List<Vec3> ut = new ArrayList<>(antall);
        for (int i = 0; i < antall; i++) {
            double u = tilfeldig.nextDouble();
            double r = radius * Math.cbrt(u);
            double theta = tilfeldig.nextDouble() * Math.TAU;
            double kosPhi = 2.0 * tilfeldig.nextDouble() - 1.0;
            double sinPhi = Math.sqrt(Math.max(0.0, 1.0 - kosPhi * kosPhi));
            ut.add(new Vec3(
                    r * sinPhi * Math.cos(theta),
                    r * kosPhi,
                    r * sinPhi * Math.sin(theta)));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> ring(int antall, double radius) {
        List<Vec3> ut = new ArrayList<>(antall);
        for (int i = 0; i < antall; i++) {
            double a = Math.TAU * i / antall;
            ut.add(new Vec3(Math.cos(a) * radius, 0.0, Math.sin(a) * radius));
        }
        return List.copyOf(ut);
    }

    /**
     * Fibonacci-kule: jevnt fordelte punkter på overflaten uten klumping ved
     * polene, som en naiv lengde-/breddegrad-løkke ville gitt.
     */
    private static List<Vec3> kule(int antall, double radius) {
        List<Vec3> ut = new ArrayList<>(antall);
        double gyldenVinkel = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < antall; i++) {
            double y = antall == 1 ? 0.0 : 1.0 - (2.0 * i) / (antall - 1.0);
            double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double a = gyldenVinkel * i;
            ut.add(new Vec3(
                    Math.cos(a) * r * radius,
                    y * radius,
                    Math.sin(a) * r * radius));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> soeyle(int antall, double radius, RandomGenerator tilfeldig) {
        List<Vec3> ut = new ArrayList<>(antall);
        double bredde = radius * SOEYLE_BREDDE;
        double hoeyde = radius * SOEYLE_HOEYDE;
        for (int i = 0; i < antall; i++) {
            double t = antall == 1 ? 0.0 : (double) i / (antall - 1.0);
            double a = tilfeldig.nextDouble() * Math.TAU;
            double r = bredde * Math.sqrt(tilfeldig.nextDouble());
            ut.add(new Vec3(Math.cos(a) * r, t * hoeyde, Math.sin(a) * r));
        }
        return List.copyOf(ut);
    }
}
