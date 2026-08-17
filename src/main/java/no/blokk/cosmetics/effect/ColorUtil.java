package no.blokk.cosmetics.effect;

import java.util.HexFormat;

/** Fargeberegning uten Bukkit-typer, slik at den kan enhetstestes. */
public final class ColorUtil {

    private static final long FASE_SKALA = 1_000_000L;
    private static final long FULL_SIRKEL = Math.round(Math.TAU * FASE_SKALA);

    private ColorUtil() {
    }

    /**
     * Leser en sekssifret hex-farge, med eller uten ledende {@code #}.
     *
     * @throws IllegalArgumentException hvis verdien ikke er gyldig
     */
    public static int fraHex(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("farge kan ikke være null");
        }
        String reint = hex.startsWith("#") ? hex.substring(1) : hex;
        if (reint.length() != 6) {
            throw new IllegalArgumentException(
                    "farge må være seks hex-siffer, fikk '" + hex + "'");
        }
        try {
            return HexFormat.fromHexDigits(reint);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("ugyldig hex-farge '" + hex + "'", e);
        }
    }

    /**
     * Regnbuefarge for en gitt mønsterfase. Fordi fargen følger fasen, roterer
     * regnbuen jevnt med effekten i stedet for å flimre tilfeldig.
     *
     * @param fase vinkel i radianer; tåler negative verdier og verdier over 2π
     */
    public static int regnbue(double fase) {
        double andel = Math.floorMod((long) Math.round(fase * FASE_SKALA),
                FULL_SIRKEL) / (Math.TAU * FASE_SKALA);
        return fraHsv(andel);
    }

    /** HSV med full metning og lysstyrke, hue som andel av sirkelen [0, 1). */
    private static int fraHsv(double hue) {
        double h = hue * 6.0;
        int sektor = (int) Math.floor(h) % 6;
        double rest = h - Math.floor(h);

        int hoey = 255;
        int stigende = (int) Math.round(rest * 255.0);
        int synkende = 255 - stigende;

        return switch (sektor) {
            case 0 -> pakk(hoey, stigende, 0);
            case 1 -> pakk(synkende, hoey, 0);
            case 2 -> pakk(0, hoey, stigende);
            case 3 -> pakk(0, synkende, hoey);
            case 4 -> pakk(stigende, 0, hoey);
            default -> pakk(hoey, 0, synkende);
        };
    }

    private static int pakk(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }
}
