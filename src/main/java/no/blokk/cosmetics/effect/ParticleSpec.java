package no.blokk.cosmetics.effect;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Hvordan én partikkel ser ut, og det eneste stedet i pluginen som kaller
 * Bukkits partikkel-API.
 *
 * <p>Vi sender ett punkt per pakke framfor å bruke Bukkits {@code count}. Det
 * er dyrere, men {@code count} sprer partiklene tilfeldig innenfor
 * offset-boksen, og da forsvinner formen på en spiral fullstendig.
 *
 * @param fastFarge RGB, eller null hvis partikkelen ikke er farget
 * @param regnbue   true hvis fargen skal følge mønsterets fase
 */
public record ParticleSpec(
        Particle partikkel,
        Integer fastFarge,
        boolean regnbue,
        Integer tilFarge,
        float stoerrelse,
        Material materiale,
        int antallPerPunkt,
        double offsetX,
        double offsetY,
        double offsetZ,
        double fart) {

    /**
     * Sender ett punkt til alle seere.
     *
     * @param data ferdig utregnet partikkeldata fra {@link #data(double)}. Fasen
     *             er konstant gjennom en render, så dataen regnes ut én gang per
     *             effekt framfor én gang per punkt — ellers allokerte en
     *             6-punkts DUST-kosmetikk seks like DustOptions og seks Color
     *             per spiller per render.
     */
    public void send(List<Player> seere, Location punkt, Object data) {
        for (Player seer : seere) {
            seer.spawnParticle(partikkel, punkt, antallPerPunkt,
                    offsetX, offsetY, offsetZ, fart, data);
        }
    }

    /** Partikkeldata for gjeldende fase, eller null for partikler uten data. */
    public Object data(double fase) {
        if (partikkel == Particle.DUST) {
            return new Particle.DustOptions(farge(fase), stoerrelse);
        }
        if (partikkel == Particle.DUST_COLOR_TRANSITION) {
            Color fra = farge(fase);
            Color til = tilFarge != null ? Color.fromRGB(tilFarge) : fra;
            return new Particle.DustTransition(fra, til, stoerrelse);
        }
        if (partikkel == Particle.ITEM && materiale != null) {
            return new ItemStack(materiale);
        }
        if ((partikkel == Particle.BLOCK || partikkel == Particle.FALLING_DUST)
                && materiale != null) {
            return materiale.createBlockData();
        }
        return null;
    }

    private Color farge(double fase) {
        if (regnbue) {
            return Color.fromRGB(ColorUtil.regnbue(fase));
        }
        return Color.fromRGB(fastFarge != null ? fastFarge : 0xFFFFFF);
    }
}
