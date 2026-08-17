package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class PluginConfigTest {

    private PluginConfig fra(String yaml) {
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError("testens YAML var ugyldig", e);
        }
        return PluginConfig.fra(cfg);
    }

    @Test
    void tomConfigGirSpecensStandardverdier() {
        PluginConfig c = fra("");
        assertEquals(5, c.ytelse().ambientIntervalTicks());
        assertEquals(32.0, c.ytelse().synsavstand(), 1e-9);
        assertEquals(48.0, c.ytelse().doedsavstand(), 1e-9);
        assertEquals(12, c.ytelse().maksPunkterPerEffekt());
        assertEquals(80, c.ytelse().maksPunkterPerSekund());
        assertEquals(8, c.ytelse().maksSeerePerEffekt());
        assertEquals(16, c.ytelse().maksSeerePerBurst());
        assertEquals(0.35, c.ytelse().combatIntensitet(), 1e-9);
        assertEquals(10_000L, c.combatTagMillis());
        assertEquals(120L, c.treffCooldownMillis());
    }

    @Test
    void leserOppgitteVerdier() {
        PluginConfig c = fra("""
                performance:
                  ambient-interval-ticks: 10
                  view-distance: 24
                  death-view-distance: 40
                  max-particles-per-effect: 8
                  max-particles-per-player-per-second: 60
                  max-viewers-per-effect: 4
                  max-viewers-per-burst: 9
                  combat-intensity: 0.5
                combat:
                  tag-duration-seconds: 15
                hit:
                  cooldown-millis: 150
                """);
        assertEquals(10, c.ytelse().ambientIntervalTicks());
        assertEquals(24.0, c.ytelse().synsavstand(), 1e-9);
        assertEquals(4, c.ytelse().maksSeerePerEffekt());
        assertEquals(9, c.ytelse().maksSeerePerBurst());
        assertEquals(0.5, c.ytelse().combatIntensitet(), 1e-9);
        assertEquals(15_000L, c.combatTagMillis());
        assertEquals(150L, c.treffCooldownMillis());
    }

    @Test
    void intervallUnderEnTickLoeftesTilEn() {
        // Et intervall på 0 ville betydd hver tick, som er nøyaktig det vi
        // designet oss bort fra.
        assertEquals(1, fra("performance:\n  ambient-interval-ticks: 0\n")
                .ytelse().ambientIntervalTicks());
    }

    @Test
    void negativSynsavstandKlemmesTilNull() {
        assertEquals(0.0, fra("performance:\n  view-distance: -5\n")
                .ytelse().synsavstand(), 1e-9);
    }

    @Test
    void combatIntensitetKlemmesTilOmraadet() {
        assertEquals(1.0, fra("performance:\n  combat-intensity: 4.0\n")
                .ytelse().combatIntensitet(), 1e-9);
        assertEquals(0.0, fra("performance:\n  combat-intensity: -1.0\n")
                .ytelse().combatIntensitet(), 1e-9);
    }

    @Test
    void seertakUnderEnLoeftesTilEn() {
        assertEquals(1, fra("performance:\n  max-viewers-per-effect: 0\n")
                .ytelse().maksSeerePerEffekt());
        assertEquals(1, fra("performance:\n  max-viewers-per-burst: -3\n")
                .ytelse().maksSeerePerBurst());
    }

    @Test
    void avstanderKvadreresForBilligeSammenligninger() {
        PluginConfig c = fra("performance:\n  view-distance: 32\n  death-view-distance: 48\n");
        assertEquals(1024.0, c.ytelse().synsavstandKvadrert(), 1e-9);
        assertEquals(2304.0, c.ytelse().doedsavstandKvadrert(), 1e-9);
    }

    @Test
    void svartelisteSperrerOppfoerteVerdener() {
        PluginConfig c = fra("""
                worlds:
                  mode: BLACKLIST
                  list: [ build, lobby ]
                """);
        assertFalse(c.verdenTillatt("build"));
        assertTrue(c.verdenTillatt("world"));
    }

    @Test
    void hvitlisteSlipperKunOppfoerteVerdener() {
        PluginConfig c = fra("""
                worlds:
                  mode: WHITELIST
                  list: [ arena ]
                """);
        assertTrue(c.verdenTillatt("arena"));
        assertFalse(c.verdenTillatt("world"));
    }

    @Test
    void tomSvartelisteTillaterAlt() {
        assertTrue(fra("").verdenTillatt("hva-som-helst"));
    }

    @Test
    void verdensnavnErUfoelsomtForStoreBokstaver() {
        PluginConfig c = fra("""
                worlds:
                  mode: BLACKLIST
                  list: [ Lobby ]
                """);
        assertFalse(c.verdenTillatt("lobby"));
    }

    @Test
    void ukjentModusBehandlesSomSvarteliste() {
        // Trygt fallback: en skrivefeil skal ikke skru av kosmetikk overalt.
        PluginConfig c = fra("""
                worlds:
                  mode: TULL
                  list: [ lobby ]
                """);
        assertFalse(c.verdenTillatt("lobby"));
        assertTrue(c.verdenTillatt("world"));
    }
}
