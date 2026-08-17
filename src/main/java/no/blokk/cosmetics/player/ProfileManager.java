package no.blokk.cosmetics.player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StoredProfile;

/**
 * Holder profiler i minnet og flytter all databasetrafikk utenfor hovedtråden.
 *
 * <p>Dette er det eneste stedet i pluginen som rører {@link Storage}.
 *
 * <p>Klassen tar trådhoppene sine som konstruktørargumenter framfor å kalle
 * {@code Bukkit.getScheduler()} selv. Det er ikke abstraksjon for abstraksjonens
 * skyld: rekkefølgen mellom lasting, valg og quit er der feilene har oppstått, og
 * med injiserte executors kan nøyaktig de rekkefølgene skrives som vanlige tester.
 */
public final class ProfileManager {

    private final Storage lagring;
    private final Logger logg;
    private final Executor asynk;
    private final Executor hovedtraad;
    private final Predicate<UUID> erPaalogget;
    private final Map<UUID, PlayerCosmeticProfile> cache = new ConcurrentHashMap<>();

    /** Byttes ut ved hver reload, siden katalogen den validerer mot bygges på nytt. */
    private volatile ValgRydder rydder = ValgRydder.INGEN;

    /**
     * @param asynk       kjører databasearbeid utenfor hovedtråden
     * @param hovedtraad  kjører tilbakekall som rører cachen på hovedtråden
     * @param erPaalogget om en spiller fortsatt er inne; hindrer at en lasting som
     *                    blir ferdig etter quit legger igjen en oppføring i cachen
     */
    public ProfileManager(Storage lagring, Logger logg, Executor asynk,
                          Executor hovedtraad, Predicate<UUID> erPaalogget) {
        this.lagring = lagring;
        this.logg = logg;
        this.asynk = asynk;
        this.hovedtraad = hovedtraad;
        this.erPaalogget = erPaalogget;
    }

    /** Setter rydderen som validerer valg ved lasting. Kalles ved oppstart og reload. */
    public void settRydder(ValgRydder ny) {
        this.rydder = ny != null ? ny : ValgRydder.INGEN;
    }

    /** Laster en profil asynkront ved join. Feiler den, får spilleren en tom profil. */
    public void lastInn(UUID uuid) {
        asynk.execute(() -> {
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
                hovedtraad.execute(() -> {
                    if (erPaalogget.test(uuid)) {
                        cache.computeIfAbsent(uuid, PlayerCosmeticProfile::new);
                    }
                });
                return;
            }
            hovedtraad.execute(() -> settInn(uuid, lastet));
        });
    }

    private void settInn(UUID uuid, PlayerCosmeticProfile lastet) {
        if (!erPaalogget.test(uuid)) {
            // Spilleren logget ut mens lastingen pågikk. Quit har allerede ryddet
            // cachen, så en innsetting nå ville blitt liggende for alltid.
            return;
        }
        PlayerCosmeticProfile gjeldende = cache.compute(uuid, (id, eksisterende) -> {
            // Render-løkka eller et valg kan ha rukket å opprette en profil før
            // lastingen ble ferdig. Har spilleren endret noe, vinner det —
            // ellers ville valget deres forsvunnet uten spor.
            if (eksisterende != null && eksisterende.erSkitten()) {
                return eksisterende;
            }
            return lastet;
        });
        // Døde og låste valg ryddes her, ved lasting — ikke i render-løkka, som
        // kjører mot en katalog som med vilje kan være delvis lastet.
        if (rydder.rydd(uuid, gjeldende)) {
            lagre(uuid);
        }
    }

    /**
     * Henter profilen fra minnet. Returnerer en tom profil hvis lastingen ennå
     * ikke er ferdig, slik at rendering aldri blokkerer på databasen.
     */
    public PlayerCosmeticProfile hent(UUID uuid) {
        return cache.computeIfAbsent(uuid, PlayerCosmeticProfile::new);
    }

    /** Ligger spilleren i cachen? Synlig for testene i samme pakke. */
    boolean erICache(UUID uuid) {
        return cache.containsKey(uuid);
    }

    /** Lagrer asynkront hvis noe er endret, og fjerner profilen fra cachen. */
    public void lagreOgGlem(UUID uuid) {
        PlayerCosmeticProfile profil = cache.remove(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        asynk.execute(() -> skriv(rad));
    }

    /** Lagrer en enkelt profil asynkront. Kalles når spilleren velger noe. */
    public void lagre(UUID uuid) {
        PlayerCosmeticProfile profil = cache.get(uuid);
        if (profil == null || !profil.erSkitten()) {
            return;
        }
        StoredProfile rad = profil.tilLagret(System.currentTimeMillis());
        asynk.execute(() -> skriv(rad));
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
            // Hoppet til hovedtråden er poenget: skrivingen skjer asynkront, og
            // profilen eies av hovedtråden.
            hovedtraad.execute(() -> {
                // Ved quit er profilen allerede fjernet fra cachen, og da er loggen
                // alt vi har — spilleren er uansett borte.
                PlayerCosmeticProfile profil = cache.get(rad.uuid());
                if (profil != null) {
                    profil.merkSkitten();
                }
            });
        }
    }
}
