package no.blokk.cosmetics.listener;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.combat.CooldownTracker;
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
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Treffeffekter og combat-tag.
 *
 * <p>Cooldownen er det som gjør dette forsvarlig i PvP: uten den ville høy CPS
 * produsert et partikkelbyge per klikk.
 */
public final class CombatListener implements Listener {

    private final PluginConfig config;
    private final CosmeticRegistry register;
    private final ProfileManager profiler;
    private final UnlockService opplaasing;
    private final ViewerResolver seere;
    private final CooldownTracker combatTag;
    private final CooldownTracker treffCooldown;

    public CombatListener(PluginConfig config, CosmeticRegistry register,
                          ProfileManager profiler, UnlockService opplaasing,
                          ViewerResolver seere, CooldownTracker combatTag,
                          CooldownTracker treffCooldown) {
        this.config = config;
        this.register = register;
        this.profiler = profiler;
        this.opplaasing = opplaasing;
        this.seere = seere;
        this.combatTag = combatTag;
        this.treffCooldown = treffCooldown;
    }

    /**
     * MONITOR + ignoreCancelled: vi vil se det endelige utfallet og aldri påvirke
     * det. En avbrutt skade skal ikke gi partikler.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void paaSkade(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player offer)
                || !(event.getDamager() instanceof Player angriper)) {
            return;
        }

        combatTag.forny(angriper.getUniqueId());
        combatTag.forny(offer.getUniqueId());

        if (!config.verdenTillatt(offer.getWorld().getName())) {
            return;
        }

        // Billig tidlig avvisning: ved høy CPS slipper vi resten av kjeden.
        if (treffCooldown.erAktiv(angriper.getUniqueId())) {
            return;
        }

        String id = profiler.hent(angriper.getUniqueId()).valg(CosmeticType.HIT).orElse(null);
        if (id == null) {
            return;
        }
        CosmeticEffect effekt = register.finn(id).orElse(null);
        if (effekt == null || !opplaasing.harLaastOpp(angriper, effekt)) {
            return;
        }

        // Arm først når effekten faktisk spilles, slik at en spiller uten
        // treffeffekt ikke bruker opp vinduet for et senere valg.
        treffCooldown.forny(angriper.getUniqueId());

        // Brystposisjon framfor føttene: det er der treffet oppleves.
        Location origo = offer.getLocation().clone().add(0.0, 1.0, 0.0);
        List<Player> mottakere = seere.finnSeere(origo,
                config.ytelse().synsavstand(), angriper,
                config.ytelse().maksSeerePerBurst());

        effekt.spill(new EffectContext(origo, offer.getLocation().getYaw(), mottakere,
                0L, 1.0, config.ytelse().maksPunkterPerEffekt() * 2));
    }
}
