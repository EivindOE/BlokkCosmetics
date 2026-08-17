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
        List<Kandidat> naere = new ArrayList<>();
        Location buffer = new Location(null, 0.0, 0.0, 0.0);

        for (Player p : kilde.getWorld().getNearbyPlayers(origo, avstand)) {
            if (p.equals(kilde) || !oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            naere.add(new Kandidat(p, avstandKvadrert(p, origo, buffer)));
        }

        List<Player> ut = naermeste(naere, maksSeere);
        ut.add(kilde);
        return ut;
    }

    /**
     * Seere for en burst-effekt på et sted.
     *
     * <p>Taket gjelder også her. Cooldownen på treff begrenser hvor <em>ofte</em>
     * en effekt tegnes, men den sier ingenting om seer-multiplikasjonen, som er
     * hele poenget med taket: 15 punkter × 100 seere × 8 treff/s × 30 angripere
     * er en helt annen størrelsesorden enn ambient-budsjettet. Taket er høyere
     * enn ambient sitt fordi bursts er korte og sjeldnere.
     *
     * @param kilde spilleren effekten tilhører — inkluderes alltid og teller ikke
     *              mot taket, og avgjør vanish-filtreringen
     */
    public List<Player> finnSeere(Location origo, double avstand, Player kilde,
                                  int maksSeere) {
        boolean skjult = kilde != null && vanish.erSkjult(kilde);
        List<Kandidat> naere = new ArrayList<>();
        Location buffer = new Location(null, 0.0, 0.0, 0.0);

        for (Player p : origo.getWorld().getNearbyPlayers(origo, avstand)) {
            if (p.equals(kilde) || !oensker(p)) {
                continue;
            }
            if (skjult && !vanish.kanSe(p, kilde)) {
                continue;
            }
            naere.add(new Kandidat(p, avstandKvadrert(p, origo, buffer)));
        }

        List<Player> ut = naermeste(naere, maksSeere);
        if (kilde != null && kilde.isOnline()) {
            ut.add(kilde);
        }
        return ut;
    }

    /** En mulig seer og avstanden til origo, regnet ut nøyaktig én gang. */
    private record Kandidat(Player spiller, double avstandKvadrert) {
    }

    /**
     * Plukker de nærmeste og gir tilbake en liste vi kan legge kilden til i.
     *
     * <p>Avstanden er allerede regnet ut per kandidat.
     * {@code Comparator.comparingDouble(p -> p.getLocation().distanceSquared(origo))}
     * ville kalt nøkkeluttrekkeren på nytt for hver eneste sammenligning, og
     * {@code getLocation()} allokerer en {@code Location} hver gang — med 100
     * kandidater blir det rundt 1200 allokeringer per render per kilde.
     */
    private static List<Player> naermeste(List<Kandidat> kandidater, int maksSeere) {
        if (kandidater.size() > maksSeere) {
            kandidater.sort(Comparator.comparingDouble(Kandidat::avstandKvadrert));
        }
        int antall = Math.min(kandidater.size(), maksSeere);
        List<Player> ut = new ArrayList<>(antall + 1);
        for (int i = 0; i < antall; i++) {
            ut.add(kandidater.get(i).spiller());
        }
        return ut;
    }

    /** Avstand uten å allokere: posisjonen leses inn i en gjenbrukt buffer. */
    private static double avstandKvadrert(Player p, Location origo, Location buffer) {
        p.getLocation(buffer);
        double dx = buffer.getX() - origo.getX();
        double dy = buffer.getY() - origo.getY();
        double dz = buffer.getZ() - origo.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /** Vil denne spilleren i det hele tatt se andres kosmetikk? */
    private boolean oensker(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR
                && !profiler.hent(p.getUniqueId()).skjulAndre();
    }
}
