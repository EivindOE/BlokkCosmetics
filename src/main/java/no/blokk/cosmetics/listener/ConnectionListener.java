package no.blokk.cosmetics.listener;

import java.util.UUID;
import no.blokk.cosmetics.combat.CooldownTracker;
import no.blokk.cosmetics.player.ProfileManager;
import no.blokk.cosmetics.render.ParticleBudget;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Laster profilen ved join og rydder alt spiller-bundet minne ved quit. */
public final class ConnectionListener implements Listener {

    private final ProfileManager profiler;
    private final ParticleBudget budsjett;
    private final CooldownTracker combatTag;
    private final CooldownTracker treffCooldown;

    public ConnectionListener(ProfileManager profiler, ParticleBudget budsjett,
                              CooldownTracker combatTag, CooldownTracker treffCooldown) {
        this.profiler = profiler;
        this.budsjett = budsjett;
        this.combatTag = combatTag;
        this.treffCooldown = treffCooldown;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaJoin(PlayerJoinEvent event) {
        profiler.lastInn(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void paaQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        profiler.lagreOgGlem(id);
        budsjett.glem(id);
        combatTag.glem(id);
        treffCooldown.glem(id);
    }
}
