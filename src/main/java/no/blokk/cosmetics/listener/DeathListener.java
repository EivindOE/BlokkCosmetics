package no.blokk.cosmetics.listener;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.config.PluginConfig;
import no.blokk.cosmetics.effect.CosmeticRegistry;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.player.UnlockService;
import no.blokk.cosmetics.render.ViewerResolver;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Dødseffekter.
 *
 * <p>Effekten tilhører <em>drapsmannen</em>, men vises der offeret døde. Den
 * har ingen budsjettbøtte: død er sjelden nok i seg selv, og hadde den delt
 * bøtte med ambient, kunne en travel ambient-effekt sultet den ut akkurat i
 * sekundet den skulle vises.
 */
public final class DeathListener implements Listener {

    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final ViewerResolver seere;

    public DeathListener(PluginConfig config, CosmeticRegistry register,
                         ProfileManager profiler, UnlockService opplaasing,
                         ViewerResolver seere) {
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.seere = seere;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaDoed(PlayerDeathEvent event) {
        Player offer = event.getEntity();
        Player drapsmann = offer.getKiller();
        if (drapsmann == null || drapsmann.equals(offer)) {
            return;
        }
        if (!config.verdenTillatt(offer.getWorld().getName())) {
            return;
        }

        String id = profiler.hent(drapsmann.getUniqueId()).valg(CosmeticType.DEATH).orElse(null);
        if (id == null) {
            return;
        }
        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null || !opplaasing.harLaastOpp(drapsmann, effekt)) {
            return;
        }

        Location origo = offer.getLocation().clone().add(0.0, 1.0, 0.0);
        List<Player> mottakere = seere.finnSeere(origo,
                config.ytelse().doedsavstand(), drapsmann,
                config.ytelse().maksSeerePerBurst());

        // Dødseffekter er sjeldne, så de får hele antallet fra config.
        effekt.spill(new EffectContext(origo, 0.0f, mottakere, 0L, 1.0, Integer.MAX_VALUE));
    }
}
