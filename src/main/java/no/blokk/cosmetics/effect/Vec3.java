package no.blokk.cosmetics.effect;

/** Bukkit-fri forskyvning. Brukes av all geometri slik at den kan enhetstestes. */
public record Vec3(double x, double y, double z) {

    public double lengde() {
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** Lengde i horisontalplanet. Brukes til å verifisere radius i mønstre. */
    public double lengdeXZ() {
        return Math.sqrt(x * x + z * z);
    }
}
