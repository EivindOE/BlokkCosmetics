package no.blokk.cosmetics.effect;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometrien bak ambient-mønstrene. Rene funksjoner uten tilstand, uten Bukkit.
 *
 * <p>Alle punkter er forskyvninger fra spillerens føtter i lokalt rom
 * ({@code +x} = høyre, {@code +z} = framover). Kun {@link Pattern#FOTSPOR} er
 * retningsavhengig og roteres av rendereren; resten er rotasjonssymmetriske.
 */
public final class PatternMath {

    private static final double SIRKEL_RADIUS = 0.6;
    private static final double SIRKEL_Y = 0.1;

    private static final double SPIRAL_RADIUS = 0.5;
    private static final double SPIRAL_HOEYDE = 2.0;
    private static final double SPIRAL_OMDREININGER = 2.0;

    private static final double FOTSPOR_SIDE = 0.22;
    private static final double FOTSPOR_Y = 0.05;
    private static final int FOTSPOR_MAKS = 2;
    /** Ticks mellom hvert sidebytte. Matcher standard render-intervall. */
    private static final long FOTSPOR_BYTTE_TICKS = 5L;

    private static final double ORBIT_RADIUS = 0.8;
    private static final double ORBIT_Y = 1.0;
    private static final double ORBIT_FART = 2.0;
    private static final int ORBIT_MAKS = 3;

    private static final double PULS_MIN = 0.2;
    private static final double PULS_MAKS = 1.2;
    private static final double PULS_Y = 0.1;

    private static final double HELIX_RADIUS = 0.45;
    private static final double HELIX_HOEYDE = 2.0;
    private static final double HELIX_OMDREININGER = 1.5;

    /** Ticks i én full syklus. Bestemmer hvor fort mønstrene roterer. */
    private static final double SYKLUS_TICKS = 100.0;

    private PatternMath() {
    }

    public static List<Vec3> punkter(Pattern moenster, long tick, int antall, double intensitet) {
        int n = skalertAntall(antall, intensitet);
        if (n <= 0) {
            return List.of();
        }
        double fase = (Math.floorMod(tick, (long) SYKLUS_TICKS) / SYKLUS_TICKS) * Math.TAU;
        return switch (moenster) {
            case SIRKEL -> sirkel(fase, n);
            case SPIRAL -> spiral(fase, n);
            case FOTSPOR -> fotspor(tick, n);
            case ORBIT -> orbit(fase, n);
            case PULS -> puls(fase, n);
            case HELIX -> helix(fase, n);
        };
    }

    /**
     * Skalerer antall punkter etter intensitet. En dempet effekt blir mindre,
     * men forsvinner aldri helt så lenge den var påslått.
     */
    public static int skalertAntall(int antall, double intensitet) {
        if (antall <= 0) {
            return 0;
        }
        if (intensitet >= 1.0) {
            return antall;
        }
        return Math.max(1, (int) Math.round(antall * intensitet));
    }

    private static List<Vec3> sirkel(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = fase + Math.TAU * i / n;
            ut.add(new Vec3(Math.cos(a) * SIRKEL_RADIUS, SIRKEL_Y, Math.sin(a) * SIRKEL_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> spiral(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double t = (i + 1.0) / n;
            double a = fase + t * Math.TAU * SPIRAL_OMDREININGER;
            ut.add(new Vec3(
                    Math.cos(a) * SPIRAL_RADIUS,
                    t * SPIRAL_HOEYDE,
                    Math.sin(a) * SPIRAL_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> fotspor(long tick, int n) {
        int begrenset = Math.min(n, FOTSPOR_MAKS);
        boolean hoeyre = Math.floorMod(tick / FOTSPOR_BYTTE_TICKS, 2L) == 0L;
        List<Vec3> ut = new ArrayList<>(begrenset);
        for (int i = 0; i < begrenset; i++) {
            double side = (hoeyre ? 1.0 : -1.0) * FOTSPOR_SIDE;
            // Andre punkt legges litt bak det første, som et slep etter foten.
            ut.add(new Vec3(side, FOTSPOR_Y, -0.15 * i));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> orbit(double fase, int n) {
        int begrenset = Math.min(n, ORBIT_MAKS);
        List<Vec3> ut = new ArrayList<>(begrenset);
        for (int i = 0; i < begrenset; i++) {
            double a = fase * ORBIT_FART + Math.TAU * i / begrenset;
            ut.add(new Vec3(Math.cos(a) * ORBIT_RADIUS, ORBIT_Y, Math.sin(a) * ORBIT_RADIUS));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> puls(double fase, int n) {
        double svingning = (Math.sin(fase) + 1.0) / 2.0;
        double radius = PULS_MIN + svingning * (PULS_MAKS - PULS_MIN);
        List<Vec3> ut = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = Math.TAU * i / n;
            ut.add(new Vec3(Math.cos(a) * radius, PULS_Y, Math.sin(a) * radius));
        }
        return List.copyOf(ut);
    }

    private static List<Vec3> helix(double fase, int n) {
        List<Vec3> ut = new ArrayList<>(n);
        int par = Math.max(1, n / 2);
        for (int i = 0; i < n; i++) {
            int traad = i % 2;
            double t = (i / 2 + 1.0) / par;
            double a = fase + t * Math.TAU * HELIX_OMDREININGER + traad * Math.PI;
            ut.add(new Vec3(
                    Math.cos(a) * HELIX_RADIUS,
                    Math.min(t, 1.0) * HELIX_HOEYDE,
                    Math.sin(a) * HELIX_RADIUS));
        }
        return List.copyOf(ut);
    }
}
