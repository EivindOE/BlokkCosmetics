package no.blokk.cosmetics.player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StoredProfile;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Holder profiler i minnet og flytter all databasetrafikk utenfor hovedtråden.
 *
 * <p>Dette er det eneste stedet i pluginen som rører {@link Storage}.
 */
public final class ProfileManager {

    private final Plugin plugin;
    private final Storage lagring;
    private final Logger logg;
    private final Map<UUID, PlayerCosmeticProfile> cache = new ConcurrentHashMap<>();

    public ProfileManager(Plugin plugin, Storage lagring, Logger logg) {
        this.plugin = plugin;
        this.lagring = lagring;
        this.logg = logg;
    }

    /** Laster en profil asynkront ved join. Feiler den, får spilleren en tom profil. */
    public void lastInn(UUID uuid) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            final PlayerCosmeticProfile lastet;
            try {
                lastet = lagring.last(uuid)
                        .map(PlayerCosmeticProfile::fraLagret)
                        .orElseGet(() -> new PlayerCosmeticProfile(uuid));
            } catch (Exception e) {
                logg.log(Level.WARNING, "Kunne ikke laste kosmetikkprofil for " + uuid, e);
                // Ikke overskriv: har render-løkka eller spilleren alt opprettet en profil,
                // er den mer verdt enn en tom erstatning. Spilleren får en tom profil bare
                // hvis det ikke finnes noe fra før.
                cache.computeIfAbsent(uuid, PlayerCosmeticProfile::new);
                return;
            }
            cache.compute(uuid, (id, eksisterende) -> {
                // Render-løkka eller et valg kan ha rukket å opprette en profil før
                // lastingen ble ferdig. Har spilleren endret noe, vinner det —
                // ellers ville valget deres forsvunnet uten spor.
                if (eksisterende != null && eksisterende.erSkitten()) {
                    return eksisterende;
                }
                return lastet;
            });
        });
    }

    /**
     * Henter profilen fra minnet. Returnerer en tom profil hvis lastingen ennå
     * ikke er ferdig, slik at rendering aldri blokkerer på databasen.
     */
    public PlayerCosmeticProfile hent(UUID uuid) {
        return cache.computeIfAbsent(uuid, PlayerCosmeticProfile::new);
    }

    /** Lagrer asynkront hvis noe er endret, og fjerner profilen fra cachen. */
    public void lagreOgGlem(UUID uuid) {
        PlayerCosmeticProfile profil = cache.remove(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> skriv(rad));
    }

    /** Lagrer en enkelt profil asynkront. Kalles når spilleren velger noe. */
    public void lagre(UUID uuid) {
        PlayerCosmeticProfile profil = cache.get(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> skriv(rad));
    }

    /**
     * Skriver alt som ligger igjen, synkront. Kalles ved nedkobling, der
     * scheduleren allerede er stengt og asynkrone oppgaver aldri ville kjørt.
     */
    public void lagreAlleSynkront() {
        long naa = System.currentTimeMillis();
        for (PlayerCosmeticProfile profil : cache.values()) {
            if (profil.erSkitten()) {
                skriv(profil.tilLagret(naa));
            }
        }
        cache.clear();
    }

    private void skriv(StoredProfile rad) {
        try {
            lagring.lagre(rad);
        } catch (Exception e) {
            logg.log(Level.WARNING, "Kunne ikke lagre kosmetikkprofil for " + rad.uuid(), e);
            // tilLagret har allerede nullstilt flagget. Marker profilen skitten igjen
            // slik at endringen forsøkes på nytt ved neste lagring framfor å gå tapt.
            // Ved quit er profilen allerede fjernet fra cachen, og da er loggen alt
            // vi har — spilleren er uansett borte.
            PlayerCosmeticProfile profil = cache.get(rad.uuid());
            if (profil != null) {
                profil.merkSkitten();
            }
        }
    }
}
