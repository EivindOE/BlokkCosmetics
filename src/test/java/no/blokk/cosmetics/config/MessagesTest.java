package no.blokk.cosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessagesTest {

    @Test
    void flatKeyRoundTrips() {
        Map<String, Object> kart = Map.of("prefix", "abc");
        YamlConfiguration cfg = Messages.tilConfig(kart);
        assertEquals("abc", cfg.getString("prefix"));
    }

    @Test
    void nestedKeyRoundTrips() {
        // Regression guard for the nested section bug
        Map<String, Object> innerMap = new LinkedHashMap<>();
        innerMap.put("navn", "Sjelden");
        innerMap.put("farge", "<aqua>");

        Map<String, Object> rarityMap = new LinkedHashMap<>();
        rarityMap.put("SJELDEN", innerMap);

        Map<String, Object> kart = new LinkedHashMap<>();
        kart.put("rarity", rarityMap);

        YamlConfiguration cfg = Messages.tilConfig(kart);
        assertEquals("<aqua>", cfg.getString("rarity.SJELDEN.farge"));
        assertEquals("Sjelden", cfg.getString("rarity.SJELDEN.navn"));
    }

    @Test
    void nestedConfigurationSectionsExist() {
        Map<String, Object> innerMap = new LinkedHashMap<>();
        innerMap.put("navn", "Sjelden");
        innerMap.put("farge", "<aqua>");

        Map<String, Object> rarityMap = new LinkedHashMap<>();
        rarityMap.put("SJELDEN", innerMap);

        Map<String, Object> kart = new LinkedHashMap<>();
        kart.put("rarity", rarityMap);

        YamlConfiguration cfg = Messages.tilConfig(kart);

        assertNotNull(cfg.getConfigurationSection("rarity"),
                "rarity section should be a ConfigurationSection");
        assertNotNull(cfg.getConfigurationSection("rarity.SJELDEN"),
                "rarity.SJELDEN section should be a ConfigurationSection");
    }

    @Test
    void emptyNestedMapProducesSection() {
        Map<String, Object> innerMap = new LinkedHashMap<>();
        Map<String, Object> kart = new LinkedHashMap<>();
        kart.put("empty", innerMap);

        YamlConfiguration cfg = Messages.tilConfig(kart);

        assertNotNull(cfg.getConfigurationSection("empty"),
                "empty nested map should produce a ConfigurationSection, not null");
    }

    @Test
    void listValuedKeyServives() {
        List<String> liste = Arrays.asList("alpha", "beta", "gamma");
        Map<String, Object> kart = Map.of("messages", liste);

        YamlConfiguration cfg = Messages.tilConfig(kart);

        assertEquals(liste, cfg.getList("messages"));
    }
}
