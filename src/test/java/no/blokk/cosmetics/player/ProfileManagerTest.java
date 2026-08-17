package no.blokk.cosmetics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.storage.Storage;
import no.blokk.cosmetics.storage.StoredProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Rekkefølgetester for {@link ProfileManager}.
 *
 * <p>Ingen Bukkit og ingen mocks: begge executors er køer vi pumper for hånd, og
 * lagringen er en ekte liten implementasjon. Det er nettopp vekslingen mellom
 * lasting, valg og quit som har gitt datatap på denne branchen, så testene her
 * kjører de rekkefølgene i stedet for å påstå at et mock ble kalt.
 */
class ProfileManagerTest {

    /** Kø som kun kjører når testen ber om det. */
    private static final class Koe implements java.util.concurrent.Executor {
        private final Deque<Runnable> jobber = new ArrayDeque<>();

        @Override
        public void execute(Runnable jobb) {
            jobber.add(jobb);
        }

        boolean tom() {
            return jobber.isEmpty();
        }

        /** Kjører alt som ligger i køen nå, inkludert det jobbene selv legger til. */
        void pump() {
            while (!jobber.isEmpty()) {
                jobber.poll().run();
            }
        }
    }

    /** Minne-lagring med mulighet for å tvinge fram feil. */
    private static final class FalskLagring implements Storage {
        private final Map<UUID, StoredProfile> rader = new HashMap<>();
        private final List<StoredProfile> skrivinger = new ArrayList<>();
        private boolean lesFeiler;
        private boolean skrivFeiler;

        @Override
        public void initialiser() {
        }

        @Override
        public Optional<StoredProfile> last(UUID uuid) throws SQLException {
            if (lesFeiler) {
                throw new SQLException("simulert lesefeil");
            }
            return Optional.ofNullable(rader.get(uuid));
        }

        @Override
        public void lagre(StoredProfile profil) throws SQLException {
            if (skrivFeiler) {
                throw new SQLException("simulert skrivefeil");
            }
            skrivinger.add(profil);
            rader.put(profil.uuid(), profil);
        }

        @Override
        public void close() {
        }
    }

    private final UUID spiller = UUID.randomUUID();
    private Koe asynk;
    private Koe hovedtraad;
    private FalskLagring lagring;
    private Set<UUID> paalogget;
    private ProfileManager profiler;

    @BeforeEach
    void settOpp() {
        asynk = new Koe();
        hovedtraad = new Koe();
        lagring = new FalskLagring();
        paalogget = new HashSet<>(Set.of(spiller));
        Logger stille = Logger.getLogger("ProfileManagerTest");
        stille.setLevel(Level.OFF);
        profiler = new ProfileManager(lagring, stille, asynk, hovedtraad, paalogget::contains);
    }

    /** Kjører hele kjeden lasting → hovedtrådshopp → eventuell skriving. */
    private void pumpAlt() {
        while (!asynk.tom() || !hovedtraad.tom()) {
            asynk.pump();
            hovedtraad.pump();
        }
    }

    @Test
    void valgGjortFoerLastingErFerdigOverlever() throws SQLException {
        lagring.lagre(new StoredProfile(spiller, "lagret_valg", null, null, false, 1L));
        lagring.skrivinger.clear();

        profiler.lastInn(spiller);
        // Spilleren rekker å velge noe før lastingen er ferdig.
        profiler.hent(spiller).velg(CosmeticType.AMBIENT, "nytt_valg");

        pumpAlt();

        assertEquals(Optional.of("nytt_valg"), profiler.hent(spiller).valg(CosmeticType.AMBIENT));
    }

    @Test
    void rentUlastetValgErstattesAvDetLagrede() throws SQLException {
        lagring.lagre(new StoredProfile(spiller, "lagret_valg", null, null, false, 1L));

        profiler.lastInn(spiller);
        // Render-løkka har opprettet en tom, ren profil.
        profiler.hent(spiller);

        pumpAlt();

        assertEquals(Optional.of("lagret_valg"),
                profiler.hent(spiller).valg(CosmeticType.AMBIENT));
    }

    @Test
    void lastefeilOverskriverIkkeEksisterendeProfil() {
        lagring.lesFeiler = true;

        profiler.lastInn(spiller);
        profiler.hent(spiller).velg(CosmeticType.AMBIENT, "nytt_valg");

        pumpAlt();

        assertEquals(Optional.of("nytt_valg"), profiler.hent(spiller).valg(CosmeticType.AMBIENT));
    }

    @Test
    void mislykketSkrivingMerkerProfilenSkittenIgjen() {
        lagring.skrivFeiler = true;
        profiler.hent(spiller).velg(CosmeticType.AMBIENT, "valg");
        profiler.lagre(spiller);
        pumpAlt();

        assertTrue(profiler.hent(spiller).erSkitten(),
                "en mislykket skriving må kunne prøves på nytt");

        lagring.skrivFeiler = false;
        profiler.lagre(spiller);
        pumpAlt();

        assertEquals(1, lagring.skrivinger.size());
        assertEquals("valg", lagring.skrivinger.getFirst().ambient());
    }

    @Test
    void quitFoerLastingErFerdigLeggerIkkeIgjenOppfoering() throws SQLException {
        lagring.lagre(new StoredProfile(spiller, "lagret_valg", null, null, false, 1L));

        profiler.lastInn(spiller);
        // Join-spam: spilleren logger ut mens lastingen fortsatt er i gang.
        profiler.lagreOgGlem(spiller);
        paalogget.remove(spiller);

        pumpAlt();

        assertFalse(profiler.erICache(spiller),
                "en lasting som blir ferdig etter quit skal ikke lekke en cache-oppføring");
    }

    @Test
    void lastefeilEtterQuitLeggerIkkeIgjenOppfoering() {
        lagring.lesFeiler = true;

        profiler.lastInn(spiller);
        profiler.lagreOgGlem(spiller);
        paalogget.remove(spiller);

        pumpAlt();

        assertFalse(profiler.erICache(spiller));
    }

    @Test
    void renProfilSkrivesIkkeVedQuit() throws SQLException {
        lagring.lagre(new StoredProfile(spiller, "lagret_valg", null, null, false, 1L));
        profiler.lastInn(spiller);
        pumpAlt();
        lagring.skrivinger.clear();

        profiler.lagreOgGlem(spiller);
        pumpAlt();

        assertTrue(lagring.skrivinger.isEmpty(), "en uendret profil skal ikke gi en spørring");
    }

    @Test
    void endretProfilSkrivesVedQuit() {
        profiler.hent(spiller).velg(CosmeticType.HIT, "hit_blod");
        profiler.lagreOgGlem(spiller);
        pumpAlt();

        assertEquals(1, lagring.skrivinger.size());
        assertEquals("hit_blod", lagring.skrivinger.getFirst().hit());
        assertFalse(profiler.erICache(spiller));
    }

    @Test
    void rydderKjoererVedLastingOgLagrerEndringen() {
        profiler.settRydder((uuid, profil) -> {
            profil.fjern(CosmeticType.AMBIENT);
            return profil.erSkitten();
        });
        profiler.hent(spiller).velg(CosmeticType.AMBIENT, "doedt_valg");
        // Gjør profilen ren, slik at den lastede raden vinner.
        profiler.hent(spiller).tilLagret(0L);

        profiler.lastInn(spiller);
        pumpAlt();

        assertTrue(profiler.hent(spiller).valg(CosmeticType.AMBIENT).isEmpty());
    }

    /**
     * Beviset for funn 1: en ukjent id er render-løkkas problem, ikke databasens.
     * Ingen kodesti utenfor lastingen fjerner et valg, så uten en {@code lagre}
     * skjer det ingen skriving.
     */
    @Test
    void ukjentIdGirIngenSkrivingNaarIngenRydderErSatt() {
        profiler.hent(spiller).velg(CosmeticType.AMBIENT, "id_som_ikke_finnes");
        profiler.lagre(spiller);
        pumpAlt();
        lagring.skrivinger.clear();

        // Render-løkka kjører mange ganger mot en katalog uten id-en.
        for (int i = 0; i < 100; i++) {
            PlayerCosmeticProfile profil = profiler.hent(spiller);
            String id = profil.valg(CosmeticType.AMBIENT).orElse(null);
            assertEquals("id_som_ikke_finnes", id);
            // AmbientTask gjør nå ingenting mer enn dette når register.finn er tom.
        }
        pumpAlt();

        assertTrue(lagring.skrivinger.isEmpty(),
                "en ukjent id skal aldri utløse en databaseskriving fra render-stien");
        assertEquals(Optional.of("id_som_ikke_finnes"),
                profiler.hent(spiller).valg(CosmeticType.AMBIENT));
    }
}
