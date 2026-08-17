package no.blokk.cosmetics.effect;

import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Location;
import org.bukkit.Material;

/**
 * Ambient-kosmetikk: et mønster tegnet med en partikkel.
 *
 * <p>Alle varianter av «spiral» deler denne klassen. Forskjellen mellom
 * smaragdspiral og flammespiral er to linjer YAML.
 */
public final class AmbientEffect implements CosmeticEffect {

    private final String id;
    private final Rarity rarity;
    private final Component navn;
    private final Material ikon;
    private final Pattern moenster;
    private final int antall;
    private final ParticleSpec partikkel;

    public AmbientEffect(String id, Rarity rarity, Component navn, Material ikon,
                         Pattern moenster, int antall, ParticleSpec partikkel) {
        this.id = id;
        this.rarity = rarity;
        this.navn = navn;
        this.ikon = ikon;
        this.moenster = moenster;
        this.antall = antall;
        this.partikkel = partikkel;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public CosmeticType type() {
        return CosmeticType.AMBIENT;
    }

    @Override
    public Rarity rarity() {
        return rarity;
    }

    @Override
    public Component visningsnavn() {
        return navn;
    }

    @Override
    public Material ikon() {
        return ikon;
    }

    public Pattern moenster() {
        return moenster;
    }

    public int antall() {
        return antall;
    }

    @Override
    public void spill(EffectContext k) {
        int oensket = Math.min(antall, k.maksPunkter());
        List<Vec3> punkter = PatternMath.punkter(moenster, k.tick(), oensket, k.intensitet());
        if (punkter.isEmpty() || k.seere().isEmpty()) {
            return;
        }

        double fase = k.tick() * 0.05;
        // Fasen er konstant gjennom hele effekten, så dataen regnes ut én gang.
        Object data = partikkel.data(fase);
        // Kun fotspor er retningsavhengige. De øvrige mønstrene er
        // rotasjonssymmetriske, så å rotere dem ville vært regnekraft uten effekt.
        boolean roter = moenster == Pattern.FOTSPOR;
        double kos = 1.0;
        double sin = 0.0;
        if (roter) {
            double radianer = Math.toRadians(k.yaw());
            kos = Math.cos(radianer);
            sin = Math.sin(radianer);
        }

        Location punkt = k.origo().clone();
        for (Vec3 v : punkter) {
            double x = roter ? v.x() * kos - v.z() * sin : v.x();
            double z = roter ? v.x() * sin + v.z() * kos : v.z();
            punkt.setX(k.origo().getX() + x);
            punkt.setY(k.origo().getY() + v.y());
            punkt.setZ(k.origo().getZ() + z);
            partikkel.send(k.seere(), punkt, data);
        }
    }
}
