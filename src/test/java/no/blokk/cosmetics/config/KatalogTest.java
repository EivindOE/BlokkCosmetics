package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.effect.EffectFactory;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/**
 * Verifiserer at den faktiske katalogen som skipes i jaren (cosmetics.yml)
 * laster uten feil og at hver oppforing kan bygges til en ekte effekt.
 *
 * <p>Leser filen direkte fra kildetreet (ikke classpath) siden main-ressurser
 * ikke ligger pa test-classpath med mindre build-oppsettet endres.
 */
class KatalogTest {

    private static final Path KATALOG_STI = Path.of("src/main/resources/cosmetics.yml");

    private CosmeticLoader.Resultat lastKatalog() {
        String yaml;
        try {
            yaml = Files.readString(KATALOG_STI);
        } catch (IOException e) {
            throw new AssertionError("kunne ikke lese " + KATALOG_STI, e);
        }
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(KATALOG_STI + " er ikke gyldig YAML", e);
        }
        return CosmeticLoader.last(cfg);
    }

    @Test
    void hovedkatalogenLasterUtenFeilOgHarRiktigAntall() {
        CosmeticLoader.Resultat r = lastKatalog();

        assertTrue(r.feil().isEmpty(), "cosmetics.yml ga feil: " + r.feil());
        assertEquals(43, r.definisjoner().size(),
                "forventet 43 kosmetikker, fant " + r.definisjoner().size());

        long ambient = r.definisjoner().stream()
                .filter(d -> d.type() == CosmeticType.AMBIENT).count();
        long hit = r.definisjoner().stream()
                .filter(d -> d.type() == CosmeticType.HIT).count();
        long death = r.definisjoner().stream()
                .filter(d -> d.type() == CosmeticType.DEATH).count();

        assertEquals(24, ambient, "forventet 24 ambient-kosmetikker, fant " + ambient);
        assertEquals(7, hit, "forventet 7 treffeffekter, fant " + hit);
        assertEquals(12, death, "forventet 12 dødseffekter, fant " + death);
    }

    // Dødseffektene har 'lyd', og Registry.SOUNDS kaster IllegalStateException
    // i en hodelos test-JVM uten en kjørende server. De testes derfor ikke her;
    // partikkel-/materiale-/lyd-navnene deres er uverifisert inntil manuell
    // testing pa server.
    @Test
    void ambientOgHitByggerUtenAaKaste() {
        CosmeticLoader.Resultat r = lastKatalog();
        assertTrue(r.feil().isEmpty(), "cosmetics.yml ga feil: " + r.feil());

        r.definisjoner().stream()
                .filter(d -> d.type() == CosmeticType.AMBIENT || d.type() == CosmeticType.HIT)
                .forEach(d -> assertDoesNotThrow(() -> EffectFactory.bygg(d),
                        "klarte ikke bygge '" + d.id() + "'"));
    }
}
