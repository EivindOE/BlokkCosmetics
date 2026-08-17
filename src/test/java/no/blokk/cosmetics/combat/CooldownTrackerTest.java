package no.blokk.cosmetics.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CooldownTrackerTest {

    private final AtomicLong klokke = new AtomicLong(1_000L);
    private final UUID spiller = UUID.randomUUID();
    private final UUID annen = UUID.randomUUID();

    private CooldownTracker tracker(long varighet) {
        return new CooldownTracker(varighet, klokke::get);
    }

    @Test
    void foersteBrukTillates() {
        assertTrue(tracker(120L).proevBruk(spiller));
    }

    @Test
    void andreBrukInnenforVinduetAvvises() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        klokke.addAndGet(50L);
        assertFalse(t.proevBruk(spiller), "høy CPS skal ikke slippe gjennom");
    }

    @Test
    void brukTillatesIgjenEtterVinduet() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        klokke.addAndGet(121L);
        assertTrue(t.proevBruk(spiller));
    }

    @Test
    void spillereErUavhengige() {
        CooldownTracker t = tracker(120L);
        t.proevBruk(spiller);
        assertTrue(t.proevBruk(annen), "en spillers cooldown skal ikke ramme andre");
    }

    @Test
    void fornyStarterVinduetPaaNytt() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        klokke.addAndGet(9_000L);
        t.forny(spiller);
        klokke.addAndGet(2_000L);
        assertTrue(t.erAktiv(spiller), "ny skade skal forlenge combat-taggen");
    }

    @Test
    void erAktivBlirFalskEtterUtloep() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        klokke.addAndGet(10_001L);
        assertFalse(t.erAktiv(spiller));
    }

    @Test
    void erAktivErFalskForUkjentSpiller() {
        assertFalse(tracker(10_000L).erAktiv(spiller));
    }

    @Test
    void glemFjernerTilstand() {
        CooldownTracker t = tracker(10_000L);
        t.forny(spiller);
        t.glem(spiller);
        assertFalse(t.erAktiv(spiller));
    }

    @Test
    void ryddUtloepteFjernerBareUtloepte() {
        CooldownTracker t = tracker(1_000L);
        t.forny(spiller);
        klokke.addAndGet(1_500L);
        t.forny(annen);
        t.ryddUtloepte();
        assertFalse(t.erAktiv(spiller));
        assertTrue(t.erAktiv(annen));
        assertEquals(1, t.stoerrelse());
    }
}
