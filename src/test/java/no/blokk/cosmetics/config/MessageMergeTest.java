package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MessageMergeTest {

    private Map<String, Object> kart(Object... parvis) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < parvis.length; i += 2) {
            m.put((String) parvis[i], parvis[i + 1]);
        }
        return m;
    }

    @Test
    void beholderEksisterendeVerdier() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("hilsen", "Min egen tekst"),
                kart("hilsen", "Standardtekst"));
        assertEquals("Min egen tekst", r.flettet().get("hilsen"));
        assertTrue(r.lagtTil().isEmpty());
    }

    @Test
    void leggerTilManglendeNoekler() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("a", "min"),
                kart("a", "std", "b", "ny"));
        assertEquals("min", r.flettet().get("a"));
        assertEquals("ny", r.flettet().get("b"));
        assertEquals(1, r.lagtTil().size());
        assertEquals("b", r.lagtTil().getFirst());
    }

    @Test
    void fletterNestedeSeksjoner() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("gui", kart("tittel", "Min tittel")),
                kart("gui", kart("tittel", "Std", "neste", "Neste side")));

        @SuppressWarnings("unchecked")
        Map<String, Object> gui = (Map<String, Object>) r.flettet().get("gui");
        assertEquals("Min tittel", gui.get("tittel"));
        assertEquals("Neste side", gui.get("neste"));
        assertEquals("gui.neste", r.lagtTil().getFirst(), "stien skal være punktnotert");
    }

    @Test
    void beholderEkstraNoeklerBrukerenHarLagtTil() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("min_egen", "beholdes"),
                kart("std", "ny"));
        assertEquals("beholdes", r.flettet().get("min_egen"));
        assertEquals("ny", r.flettet().get("std"));
    }

    @Test
    void tomEksisterendeGirAlleStandardverdier() {
        MessageMerge.Resultat r = MessageMerge.flett(kart(), kart("a", "1", "b", "2"));
        assertEquals(2, r.flettet().size());
        assertEquals(2, r.lagtTil().size());
    }

    @Test
    void identiskeKartGirIngenEndringer() {
        MessageMerge.Resultat r = MessageMerge.flett(kart("a", "1"), kart("a", "1"));
        assertTrue(r.lagtTil().isEmpty());
    }

    @Test
    void seksjonSomManglerHeltLeggesTilMedAlleBarn() {
        MessageMerge.Resultat r = MessageMerge.flett(
                kart(),
                kart("gui", kart("a", "1", "b", "2")));
        assertEquals(2, r.lagtTil().size());
        assertTrue(r.lagtTil().contains("gui.a"));
        assertTrue(r.lagtTil().contains("gui.b"));
    }

    @Test
    void brukerVerdiVinnerOverStandardSeksjon() {
        // Har brukeren erstattet en seksjon med en enkel verdi, skal vi ikke
        // overstyre valget deres.
        MessageMerge.Resultat r = MessageMerge.flett(
                kart("gui", "min tekst"),
                kart("gui", kart("a", "1")));
        assertEquals("min tekst", r.flettet().get("gui"));
        assertTrue(r.lagtTil().isEmpty());
    }
}
