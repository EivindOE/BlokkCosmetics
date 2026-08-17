package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.effect.BurstShape;
import no.blokk.cosmetics.effect.Pattern;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class CosmeticLoaderTest {

    private CosmeticLoader.Resultat last(String yaml) {
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError("testens YAML var ugyldig", e);
        }
        return CosmeticLoader.last(cfg);
    }

    private EffectDefinition finn(CosmeticLoader.Resultat r, String id) {
        return r.definisjoner().stream()
                .filter(d -> d.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("fant ikke " + id));
    }

    @Test
    void leserEnAmbientKosmetikk() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  smaragd_spiral:
                    navn: "<green>Smaragdspiral"
                    rarity: SJELDEN
                    ikon: EMERALD
                    monster: SPIRAL
                    punkter: 6
                    partikkel:
                      particle: DUST
                      color: "#39FF14"
                      size: 0.8
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "smaragd_spiral");
        assertEquals(CosmeticType.AMBIENT, d.type());
        assertEquals(Rarity.SJELDEN, d.rarity());
        assertEquals("<green>Smaragdspiral", d.navn());
        assertEquals("EMERALD", d.ikon());
        assertEquals(Pattern.SPIRAL, d.moenster());
        assertNull(d.form(), "ambient skal ikke ha burst-form");
        assertEquals(6, d.antall());
        assertEquals("DUST", d.partikkel().partikkel());
        assertEquals("#39FF14", d.partikkel().farge());
        assertEquals(0.8, d.partikkel().stoerrelse(), 1e-9);
    }

    @Test
    void leserEnDoedseffekt() {
        CosmeticLoader.Resultat r = last("""
                death:
                  blodmaane:
                    navn: "<dark_red>Blodmåne"
                    rarity: LEGENDARISK
                    ikon: REDSTONE_BLOCK
                    form: KULE
                    antall: 40
                    radius: 1.6
                    lyd: ENTITY_WITHER_SPAWN
                    partikkel:
                      particle: DUST
                      color: "#8B0000"
                      size: 1.4
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "blodmaane");
        assertEquals(CosmeticType.DEATH, d.type());
        assertEquals(BurstShape.KULE, d.form());
        assertNull(d.moenster(), "burst skal ikke ha ambient-mønster");
        assertEquals(40, d.antall());
        assertEquals(1.6, d.radius(), 1e-9);
        assertEquals("ENTITY_WITHER_SPAWN", d.lyd());
    }

    @Test
    void leserEnTreffeffekt() {
        CosmeticLoader.Resultat r = last("""
                hit:
                  hit_blod:
                    navn: "<red>Blod"
                    rarity: VANLIG
                    ikon: REDSTONE
                    form: PUNKT
                    antall: 10
                    radius: 0.5
                    partikkel:
                      particle: DUST
                      color: "#AA0000"
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "hit_blod");
        assertEquals(CosmeticType.HIT, d.type());
        assertNull(d.lyd(), "lyd er valgfri");
    }

    @Test
    void bruklerStandardverdierNaarValgfrieFelterMangler() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  enkel:
                    navn: "Enkel"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);

        assertTrue(r.feil().isEmpty(), "uventede feil: " + r.feil());
        EffectDefinition d = finn(r, "enkel");
        assertEquals(6, d.antall(), "standard antall punkter");
        assertEquals(1, d.partikkel().antallPerPunkt());
        assertEquals(1.0, d.partikkel().stoerrelse(), 1e-9);
        assertEquals(0.0, d.partikkel().fart(), 1e-9);
        assertNull(d.partikkel().farge());
    }

    @Test
    void enOedelagtOppfoeringStopperIkkeResten() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  god:
                    navn: "God"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                  daarlig:
                    navn: "Dårlig"
                    rarity: VANLIG
                    ikon: STONE
                    monster: BANANSPIRAL
                    partikkel:
                      particle: FLAME
                """);

        assertEquals(1, r.definisjoner().size(), "den gode skal fortsatt lastes");
        assertEquals(1, r.feil().size());
        assertTrue(r.feil().getFirst().contains("daarlig"),
                "feilmeldingen må navngi oppføringen: " + r.feil().getFirst());
        assertNotNull(finn(r, "god"));
    }

    @Test
    void ukjentRarityGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: MYTISK
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void manglendePartikkelGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void negativtAntallGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    punkter: -3
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void ambientUtenMoensterGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void burstUtenFormGirFeil() {
        CosmeticLoader.Resultat r = last("""
                death:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
    }

    @Test
    void duplikatIdPaaTversAvSeksjonerGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  duplikat:
                    navn: "A"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                hit:
                  duplikat:
                    navn: "B"
                    rarity: VANLIG
                    ikon: STONE
                    form: PUNKT
                    partikkel:
                      particle: FLAME
                """);
        assertEquals(1, r.definisjoner().size(), "kun den første skal beholdes");
        assertEquals(1, r.feil().size());
    }

    @Test
    void tomFilGirTomtResultatUtenFeil() {
        CosmeticLoader.Resultat r = last("ambient: {}\nhit: {}\ndeath: {}\n");
        assertTrue(r.definisjoner().isEmpty());
        assertTrue(r.feil().isEmpty());
    }

    @Test
    void manglendeSeksjonerTolereres() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        assertEquals(1, r.definisjoner().size());
        assertTrue(r.feil().isEmpty());
    }

    @Test
    void feilmeldingerErLesbare() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: TULL
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                """);
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("x"), "må navngi oppføringen: " + feil);
        assertTrue(feil.contains("TULL"), "må vise den ugyldige verdien: " + feil);
    }

    @Test
    void listenErUforanderlig() {
        CosmeticLoader.Resultat r = last("ambient: {}\n");
        List<EffectDefinition> d = r.definisjoner();
        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class,
                () -> d.add(null));
    }

    @Test
    void punkterSomTekstGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    punkter: seks
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("punkter"), "må navngi feltet: " + feil);
        assertTrue(feil.contains("seks"), "må vise den ugyldige verdien: " + feil);
    }

    @Test
    void radiusSomTekstGirFeil() {
        CosmeticLoader.Resultat r = last("""
                death:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    form: KULE
                    radius: mye
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("radius"), "må navngi feltet: " + feil);
        assertTrue(feil.contains("mye"), "må vise den ugyldige verdien: " + feil);
    }

    @Test
    void speedSomTekstGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                      speed: fort
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("speed"), "må navngi feltet: " + feil);
        assertTrue(feil.contains("fort"), "må vise den ugyldige verdien: " + feil);
    }

    @Test
    void offsetMedUgyldigElementGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                      offset: [oops, 1, 2]
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("offset"), "må navngi feltet: " + feil);
    }

    @Test
    void offsetMedFeilAntallElementerGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  x:
                    navn: "X"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                      offset: [1, 2]
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("offset"), "må navngi feltet: " + feil);
        assertTrue(feil.contains("tre"), "må forklare kravet: " + feil);
    }

    @Test
    void seksjonSomSkalarGirFeil() {
        CosmeticLoader.Resultat r = last("""
                ambient: "oops"
                hit: {}
                death: {}
                """);
        assertTrue(r.definisjoner().isEmpty());
        assertEquals(1, r.feil().size());
        String feil = r.feil().getFirst();
        assertTrue(feil.contains("ambient"), "må navngi seksjonen: " + feil);
    }

    @Test
    void duplikatIdBeholderForsteForekomst() {
        CosmeticLoader.Resultat r = last("""
                ambient:
                  duplikat:
                    navn: "Ambient"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    partikkel:
                      particle: FLAME
                hit:
                  duplikat:
                    navn: "Hit"
                    rarity: VANLIG
                    ikon: STONE
                    form: PUNKT
                    partikkel:
                      particle: FLAME
                """);
        assertEquals(1, r.definisjoner().size());
        EffectDefinition d = finn(r, "duplikat");
        assertEquals(CosmeticType.AMBIENT, d.type(), "første forekomst skal beholdes");
        assertEquals("Ambient", d.navn());
    }

    @Test
    void maksAntallGrense() {
        CosmeticLoader.Resultat r200 = last("""
                ambient:
                  grensen:
                    navn: "Grensen"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    punkter: 200
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r200.feil().isEmpty(), "200 skal være OK: " + r200.feil());

        CosmeticLoader.Resultat r201 = last("""
                ambient:
                  over_grensen:
                    navn: "Over"
                    rarity: VANLIG
                    ikon: STONE
                    monster: SIRKEL
                    punkter: 201
                    partikkel:
                      particle: FLAME
                """);
        assertTrue(r201.definisjoner().isEmpty(), "201 skal være avvist");
        assertEquals(1, r201.feil().size());
        String feil = r201.feil().getFirst();
        assertTrue(feil.contains("200"), "må vise grensen: " + feil);
    }
}
