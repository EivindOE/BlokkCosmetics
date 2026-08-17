package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.kyori.adventure.text.Component;
import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.EffectContext;
import no.blokk.cosmetics.api.Rarity;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class CosmeticRegistryTest {

    /** Minimal effekt. Rører aldri Bukkit, så testen trenger ingen server. */
    private record Falsk(String id, CosmeticType type, Rarity rarity)
            implements CosmeticEffect {

        @Override
        public Component visningsnavn() {
            return null;
        }

        @Override
        public Material ikon() {
            return null;
        }

        @Override
        public void spill(EffectContext kontekst) {
            // gjør ingenting
        }
    }

    private CosmeticEffect e(String id, CosmeticType type, Rarity rarity) {
        return new Falsk(id, type, rarity);
    }

    @Test
    void finnerEffektPaaId() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertEquals("a", r.finn("a").orElseThrow().id());
    }

    @Test
    void ukjentIdGirTomt() {
        CosmeticRegistry r = new CosmeticRegistry(List.of());
        assertTrue(r.finn("finnes_ikke").isEmpty());
    }

    @Test
    void oppslagErUfoelsomtForStoreBokstaver() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("smaragd_spiral", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertTrue(r.finn("SMARAGD_SPIRAL").isPresent());
    }

    @Test
    void nullIdGirTomt() {
        assertTrue(new CosmeticRegistry(List.of()).finn(null).isEmpty());
    }

    @Test
    void filtrererPaaType() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("h", CosmeticType.HIT, Rarity.VANLIG),
                e("d", CosmeticType.DEATH, Rarity.VANLIG)));
        assertEquals(1, r.avType(CosmeticType.AMBIENT).size());
        assertEquals("h", r.avType(CosmeticType.HIT).getFirst().id());
    }

    @Test
    void tomTypeGirTomListe() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        assertTrue(r.avType(CosmeticType.DEATH).isEmpty());
    }

    @Test
    void sorteresEtterSjeldenhetSaaId() {
        // Menyen skal se lik ut hver gang, uavhengig av rekkefølgen i YAML.
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("z_vanlig", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("legendarisk", CosmeticType.AMBIENT, Rarity.LEGENDARISK),
                e("a_vanlig", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("episk", CosmeticType.AMBIENT, Rarity.EPISK)));

        assertEquals(List.of("a_vanlig", "z_vanlig", "episk", "legendarisk"),
                r.avType(CosmeticType.AMBIENT).stream().map(CosmeticEffect::id).toList());
    }

    @Test
    void stoerrelseTellerAlt() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("h", CosmeticType.HIT, Rarity.VANLIG)));
        assertEquals(2, r.stoerrelse());
    }

    @Test
    void listeneErUforanderlige() {
        CosmeticRegistry r = new CosmeticRegistry(
                List.of(e("a", CosmeticType.AMBIENT, Rarity.VANLIG)));
        List<CosmeticEffect> liste = r.avType(CosmeticType.AMBIENT);
        assertThrows(UnsupportedOperationException.class, () -> liste.add(null));
    }

    @Test
    void alleIderKanListes() {
        CosmeticRegistry r = new CosmeticRegistry(List.of(
                e("a", CosmeticType.AMBIENT, Rarity.VANLIG),
                e("b", CosmeticType.HIT, Rarity.VANLIG)));
        assertEquals(List.of("a", "b"), r.alleIder().stream().sorted().toList());
    }
}
