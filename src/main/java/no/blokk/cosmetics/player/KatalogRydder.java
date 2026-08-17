package no.blokk.cosmetics.player;

import java.util.UUID;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.config.Messages;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Validerer valg mot katalogen og permissions — spec § 9.
 *
 * <p>Døde valg ryddes kun når katalogen lastet uten feil. En delvis katalog er
 * et lovlig utfall: én ødelagt oppføring skal ikke velte de andre. Da vet vi
 * ikke om et valg er dødt eller om oppføringa bare mangler akkurat nå, og da er
 * det å la det stå den eneste ikke-destruktive handlingen.
 */
public final class KatalogRydder implements ValgRydder {

    private final CosmeticRegistry register;
    private final UnlockService opplaasing;
    private final Messages meldinger;
    private final boolean katalogPaalitelig;

    public KatalogRydder(CosmeticRegistry register, UnlockService opplaasing,
                         Messages meldinger, boolean katalogPaalitelig) {
        this.register = register;
        this.opplaasing = opplaasing;
        this.meldinger = meldinger;
        this.katalogPaalitelig = katalogPaalitelig;
    }

    /** Ved lasting: rydder både døde valg og valg spilleren ikke har tilgang til. */
    @Override
    public boolean rydd(UUID uuid, PlayerCosmeticProfile profil) {
        Player spiller = Bukkit.getPlayer(uuid);
        if (spiller == null) {
            return false;
        }
        return rydd(spiller, profil, katalogPaalitelig);
    }

    /**
     * Ved revalidering: rydder kun valg spilleren har mistet tilgang til. Døde
     * valg hører hjemme i lastingen, ikke i en løkke som kjører hvert 5. tick.
     */
    public boolean ryddManglendeTilgang(Player spiller, PlayerCosmeticProfile profil) {
        return rydd(spiller, profil, false);
    }

    private boolean rydd(Player spiller, PlayerCosmeticProfile profil, boolean fjernDoede) {
        boolean endret = false;
        for (CosmeticType type : CosmeticType.values()) {
            String id = profil.valg(type).orElse(null);
            if (id == null) {
                continue;
            }
            CosmeticEffect effekt = register.finn(id).orElse(null);
            if (effekt == null) {
                if (fjernDoede) {
                    // Kosmetikken finnes ikke lenger. Ingen melding: spilleren har
                    // ikke gjort noe galt, og katalogendringen er ikke deres sak.
                    profil.fjern(type);
                    endret = true;
                }
                continue;
            }
            if (!opplaasing.harLaastOpp(spiller, effekt)) {
                profil.fjern(type);
                meldinger.send(spiller, "kommando.mistet-tilgang",
                        Messages.plassholder("kosmetikk", effekt.visningsnavn()));
                endret = true;
            }
        }
        return endret;
    }
}
