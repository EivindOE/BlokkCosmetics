package no.blokk.cosmetics.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import no.blokk.cosmetics.player.ProfileManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Finner hvem som skal se en effekt.
 *
 * <p>Kostnaden ved kosmetikk er punkter <em>ganger</em> seere, så uten et tak
 * vokser lasten kvadratisk når spillere samler seg — altså nøyaktig under en
 * clanfight. Derfor kappes ambient til de nærmeste seerne.
 */
public final class ViewerResolver {

    private final ProfileManager profiler;
    private final VanishService vanish;

    public ViewerResolver(ProfileManager profiler, VanishService vanish) {
        this.profiler = profiler;
        this.vanish = vanish;
    }

    /**
     * Seere for en ambient-effekt. Kilden ser alltid sin egen kosmetikk og
     * teller ikke mot taket — ellers ville en spiller midt i en folkemengde
     * mistet nettopp den effekten hen har låst opp.
     */
    public List<Player> finnSeere(Player kilde, double avstand, int maksSeere) {
        Location origo = kilde.getLocation();
        // Rask sti: er kilden ikke vanish'et, spør vi aldri per seer.
        boolean skjult = vanish.erSkjult(kilde);
        List<Player> naere = new ArrayList<>();

        for (Player p : kilde.getWorld().getNearbyPlayers(origo, avstand)) {
            if (p.equals(kilde) || !oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            naere.add(p);
        }

        if (naere.size() > maksSeere) {
            naere.sort(Comparator.comparingDouble(
                    p -> p.getLocation().distanceSquared(origo)));
            naere = new ArrayList<>(naere.subList(0, maksSeere));
        }

        naere.add(kilde);
        return naere;
    }

    /**
     * Seere for en burst-effekt på et sted. Ingen seer-tak: treff og død er
     * sjeldne nok til at de ikke trenger det, og en dødseffekt bør sees av alle
     * som står rundt.
     *
     * @param kilde spilleren effekten tilhører — inkluderes alltid, og avgjør
     *              vanish-filtreringen
     */
    public List<Player> finnSeere(Location origo, double avstand, Player kilde) {
        boolean skjult = kilde != null && vanish.erSkjult(kilde);
        List<Player> ut = new ArrayList<>();

        for (Player p : origo.getWorld().getNearbyPlayers(origo, avstand)) {
            if (!oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            ut.add(p);
        }

        if (kilde != null && kilde.isOnline() && !ut.contains(kilde)) {
            ut.add(kilde);
        }
        return ut;
    }

    /** Vil denne spilleren i det hele tatt se andres kosmetikk? */
    private boolean oensker(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR
                && !profiler.hent(p.getUniqueId()).skjulAndre();
    }
}
