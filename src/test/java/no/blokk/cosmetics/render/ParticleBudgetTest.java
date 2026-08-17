package no.blokk.cosmetics.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ParticleBudgetTest {

    private final AtomicLong klokke = new AtomicLong(0L);
    private final UUID spiller = UUID.randomUUID();
    private final UUID annen = UUID.randomUUID();

    private ParticleBudget budsjett(int perSekund) {
        return new ParticleBudget(perSekund, klokke::get);
    }

    @Test
    void nySpillerFaarHeleForespoerselen() {
        assertEquals(6, budsjett(80).tillat(spiller, 6));
    }

    @Test
    void kapperVedTaket() {
        ParticleBudget b = budsjett(10);
        assertEquals(10, b.tillat(spiller, 25), "kan ikke gi mer enn kapasiteten");
    }

    @Test
    void toemmesVedGjentattBruk() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        assertEquals(0, b.tillat(spiller, 5), "bøtta er tom innenfor samme sekund");
    }

    @Test
    void fyllesPaaOverTid() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        klokke.addAndGet(500L);
        assertEquals(5, b.tillat(spiller, 10), "et halvt sekund gir halv kapasitet");
    }

    @Test
    void fyllesAldriOverKapasitet() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);        // oppretter bøtta og tømmer den
        klokke.addAndGet(60_000L);    // et helt minutt uten bruk
        assertEquals(10, b.tillat(spiller, 50),
                "et minutt uten bruk gir ikke et minutts lager");
    }

    @Test
    void spillereErUavhengige() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        assertEquals(10, b.tillat(annen, 10), "en spillers forbruk skal ikke ramme andre");
    }

    @Test
    void nullForespoerselGirNull() {
        assertEquals(0, budsjett(80).tillat(spiller, 0));
    }

    @Test
    void negativForespoerselGirNull() {
        assertEquals(0, budsjett(80).tillat(spiller, -5));
    }

    @Test
    void glemFrigjoerTilstand() {
        ParticleBudget b = budsjett(10);
        b.tillat(spiller, 10);
        b.glem(spiller);
        assertEquals(10, b.tillat(spiller, 10), "etter quit skal spilleren starte på nytt");
    }

    @Test
    void realistiskAmbientBrukTreffserAldriTaket() {
        // 6 punkter hvert 5. tick = 24 punkter per sekund mot et tak på 80.
        ParticleBudget b = budsjett(80);
        int totalt = 0;
        for (int i = 0; i < 40; i++) {
            totalt += b.tillat(spiller, 6);
            klokke.addAndGet(250L);
        }
        assertTrue(totalt >= 240, "normal ambient-bruk skal ikke bli strupet, fikk " + totalt);
    }
}
