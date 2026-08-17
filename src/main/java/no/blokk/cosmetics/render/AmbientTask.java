package no.blokk.cosmetics.render;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.AmbientEffect;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.effect.Pattern;
import no.blokk.cosmetics.player.KatalogRydder;
import no.blokk.cosmetics.player.PlayerCosmeticProfile;
import no.blokk.cosmetics.player.ProfileManager;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Den eneste repeterende tasken i pluginen.
 *
 * <p>Én løkke over spillere med valgt ambient-kosmetikk. Ingen task per spiller,
 * ingen {@code PlayerMoveEvent} — fotspor avgjøres ved å sammenligne posisjon
 * mot forrige render, som er gratis sammenlignet med et move-listener på en
 * PvP-server.
 */
public final class AmbientTask implements Runnable {

    /** Hvor ofte permissions revalideres, i ticks. */
    private static final long REVALIDER_INTERVALL = 100L;
    /** Hvor langt spilleren må ha flyttet seg for at fotspor skal tegnes. */
    private static final double BEVEGELSE_TERSKEL_KVADRERT = 0.0025;

    private final Plugin plugin;
    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final KatalogRydder rydder;
    private final ViewerResolver seere;
    private final ParticleBudget budsjett;
    private final CooldownTracker combatTag;
    private final Logger logg;

    private final Map<UUID, Location> sisteSted = new HashMap<>();
    private long tick;
    private BukkitTask oppgave;
    private boolean harLoggetFeil;

    public AmbientTask(Plugin plugin, PluginConfig config, CosmeticRegistry register,
                       ProfileManager profiler, KatalogRydder rydder,
                       ViewerResolver seere, ParticleBudget budsjett,
                       CooldownTracker combatTag, Logger logg) {
        this.plugin = plugin;
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.rydder = rydder;
        this.seere = seere;
        this.budsjett = budsjett;
        this.combatTag = combatTag;
        this.logg = logg;
    }

    public void start() {
        long intervall = config.ytelse().ambientIntervalTicks();
        oppgave = Bukkit.getScheduler().runTaskTimer(plugin, this, intervall, intervall);
    }

    public void stopp() {
        if (oppgave != null) {
            oppgave.cancel();
            oppgave = null;
        }
        sisteSted.clear();
    }

    @Override
    public void run() {
        long intervall = config.ytelse().ambientIntervalTicks();
        tick += intervall;
        boolean skalRevalidere = tick % REVALIDER_INTERVALL < intervall;

        for (Player spiller : Bukkit.getOnlinePlayers()) {
            try {
                tegnFor(spiller, skalRevalidere);
            } catch (Exception e) {
                // Et unntak for én spiller skal aldri stoppe kosmetikken for alle.
                if (!harLoggetFeil) {
                    harLoggetFeil = true;
                    logg.log(Level.WARNING, "Feil under rendering for "
                            + spiller.getName() + ". Videre feil undertrykkes midlertidig.", e);
                }
            }
        }

        if (skalRevalidere) {
            combatTag.ryddUtloepte();
            sisteSted.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
            // Slipp loggen løs igjen, slik at en vedvarende feil er synlig
            // framfor å forsvinne etter den aller første forekomsten.
            harLoggetFeil = false;
        }
    }

    private void tegnFor(Player spiller, boolean skalRevalidere) {
        PlayerCosmeticProfile profil = profiler.hent(spiller.getUniqueId());

        // Revalidering gjelder alle tre kategoriene: et låst valg som bare ligger
        // i databasen viser seg fortsatt som «✓ Valgt» i menyen.
        if (skalRevalidere && rydder.ryddManglendeTilgang(spiller, profil)) {
            profiler.lagre(spiller.getUniqueId());
        }

        String id = profil.valg(CosmeticType.AMBIENT).orElse(null);
        if (id == null) {
            return;
        }

        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null) {
            // Ukjent id betyr «ikke tegn», og ingenting mer. Katalogen har lov til
            // å være delvis lastet, og en render-løkke skal aldri skrive et valg
            // bort på grunn av en skrivefeil operatøren kan rette om et halvminutt.
            // Døde valg ryddes ved lasting, der vi vet om katalogen er til å stole på.
            return;
        }

        if (spiller.getGameMode() == GameMode.SPECTATOR
                || !config.verdenTillatt(spiller.getWorld().getName())) {
            return;
        }

        Location naa = spiller.getLocation();
        boolean fotspor = effekt instanceof AmbientEffect ambient
                && ambient.moenster() == Pattern.FOTSPOR;

        if (fotspor) {
            // Kun fotspor leser forrige posisjon, så kun de betaler for kloningen.
            Location forrige = sisteSted.put(spiller.getUniqueId(), naa.clone());
            if (!harBevegetSeg(spiller, forrige, naa)) {
                return;
            }
        }

        double intensitet = combatTag.erAktiv(spiller.getUniqueId())
                ? config.ytelse().combatIntensitet()
                : 1.0;

        int oensket = Math.min(oenskedeAntall(effekt), config.ytelse().maksPunkterPerEffekt());
        int innvilget = budsjett.tillat(spiller.getUniqueId(), oensket);
        if (innvilget <= 0) {
            return;
        }

        List<Player> mottakere = seere.finnSeere(spiller,
                config.ytelse().synsavstand(), config.ytelse().maksSeerePerEffekt());

        effekt.spill(new EffectContext(naa, naa.getYaw(), mottakere,
                tick, intensitet, innvilget));
    }

    private int oenskedeAntall(CosmeticEffect effekt) {
        return effekt instanceof AmbientEffect a
                ? a.antall()
                : config.ytelse().maksPunkterPerEffekt();
    }

    // isOnGround() er klient-styrt og kan spoofes, men konsekvensen er
    // kosmetisk: en jukser sine fotspor ser litt feil ut. Alternativet -
    // et blokkoppslag under spilleren hver tick for hver gående spiller -
    // koster mer enn det er verdt, og bommer uansett på plater, trapper og
    // vann. Kosmetisk unøyaktighet er en akseptabel pris her.
    @SuppressWarnings("deprecation")
    private boolean harBevegetSeg(Player spiller, Location forrige, Location naa) {
        if (forrige == null || !forrige.getWorld().equals(naa.getWorld())) {
            // Første render eller verdensbytte: ingen meningsfull forrige posisjon.
            // Vi har allerede lagret gjeldende, så neste tick har noe å måle mot.
            return false;
        }
        return spiller.isOnGround()
                && forrige.distanceSquared(naa) > BEVEGELSE_TERSKEL_KVADRERT;
    }
}
