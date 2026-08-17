package no.blokk.cosmetics.effect;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;

/**
 * Treff- og dødseffekter. Samme klasse for begge — forskjellen er antall,
 * radius, seer-avstand og eventuell lyd, som alt sammen står i config.
 */
public final class BurstEffect implements CosmeticEffect {

    private final String id;
    private final CosmeticType type;
    private final Rarity rarity;
    private final Component navn;
    private final Material ikon;
    private final BurstShape form;
    private final int antall;
    private final double radius;
    private final Sound lyd;
    private final ParticleSpec partikkel;

    public BurstEffect(String id, CosmeticType type, Rarity rarity, Component navn,
                       Material ikon, BurstShape form, int antall, double radius,
                       Sound lyd, ParticleSpec partikkel) {
        this.id = id;
        this.type = type;
        this.rarity = rarity;
        this.navn = navn;
        this.ikon = ikon;
        this.form = form;
        this.antall = antall;
        this.radius = radius;
        this.lyd = lyd;
        this.partikkel = partikkel;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public CosmeticType type() {
        return type;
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

    @Override
    public void spill(EffectContext k) {
        if (k.seere().isEmpty()) {
            return;
        }
        int oensket = Math.min(antall, k.maksPunkter());
        List<Vec3> punkter = BurstGeometry.punkter(
                form, oensket, radius, ThreadLocalRandom.current());

        double fase = k.tick() * 0.05;
        // Fasen er konstant gjennom hele effekten, så dataen regnes ut én gang.
        Object data = partikkel.data(fase);
        Location punkt = k.origo().clone();
        for (Vec3 v : punkter) {
            punkt.setX(k.origo().getX() + v.x());
            punkt.setY(k.origo().getY() + v.y());
            punkt.setZ(k.origo().getZ() + v.z());
            partikkel.send(k.seere(), punkt, data);
        }

        if (lyd != null) {
            for (var seer : k.seere()) {
                seer.playSound(k.origo(), lyd, 0.7f, 1.0f);
            }
        }
    }
}
