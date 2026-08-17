package no.blokk.cosmetics.effect;

import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.EffectDefinition;
import no.blokk.cosmetics.config.PartikkelDefinisjon;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;

/**
 * Gjør en definisjon om til en kjørbar effekt.
 *
 * <p>Her, og bare her, oversettes navn fra YAML til Bukkit-typer. Ugyldige navn
 * gir {@link IllegalArgumentException}, som kalleren logger som en hoppet-over
 * oppføring framfor å la den velte hele katalogen.
 */
public final class EffectFactory {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private EffectFactory() {
    }

    public static CosmeticEffect bygg(EffectDefinition d) {
        Component navn = MM.deserialize(d.navn());
        Material ikon = materiale(d.ikon(), "ikon");
        ParticleSpec spec = partikkel(d.partikkel());

        if (d.type() == CosmeticType.AMBIENT) {
            return new AmbientEffect(d.id(), d.rarity(), navn, ikon,
                    d.moenster(), d.antall(), spec);
        }
        return new BurstEffect(d.id(), d.type(), d.rarity(), navn, ikon,
                d.form(), d.antall(), d.radius(), lyd(d.lyd()), spec);
    }

    private static ParticleSpec partikkel(PartikkelDefinisjon p) {
        Particle partikkel;
        try {
            partikkel = Particle.valueOf(p.partikkel());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "'" + p.partikkel() + "' er ikke en kjent partikkel");
        }

        boolean regnbue = "rainbow".equalsIgnoreCase(p.farge());
        Integer fastFarge = (p.farge() == null || regnbue) ? null : ColorUtil.fraHex(p.farge());
        Integer tilFarge = p.tilFarge() == null ? null : ColorUtil.fraHex(p.tilFarge());
        Material materiale = p.materiale() == null ? null : materiale(p.materiale(), "material");

        return new ParticleSpec(partikkel, fastFarge, regnbue, tilFarge,
                (float) p.stoerrelse(), materiale, p.antallPerPunkt(),
                p.offsetX(), p.offsetY(), p.offsetZ(), p.fart());
    }

    private static Material materiale(String navn, String felt) {
        Material m = Material.matchMaterial(navn);
        if (m == null) {
            throw new IllegalArgumentException("'" + navn + "' er ikke et kjent " + felt);
        }
        return m;
    }

    /**
     * Slår opp en lyd. Godtar både {@code ENTITY_WITHER_SPAWN} og
     * {@code entity.wither.spawn}, siden begge skrivemåter er utbredt.
     */
    private static Sound lyd(String navn) {
        if (navn == null || navn.isBlank()) {
            return null;
        }
        String noekkel = navn.trim().toLowerCase(Locale.ROOT).replace('_', '.');
        Sound s = Registry.SOUNDS.get(NamespacedKey.minecraft(noekkel));
        if (s == null) {
            throw new IllegalArgumentException("'" + navn + "' er ikke en kjent lyd");
        }
        return s;
    }
}
