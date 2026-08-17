package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import no.blokk.cosmetics.api.CosmeticEffect;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.api.Rarity;
import no.blokk.cosmetics.config.EffectDefinition;
import no.blokk.cosmetics.config.PartikkelDefinisjon;
import org.junit.jupiter.api.Test;

class EffectFactoryTest {

    private PartikkelDefinisjon partikkel(String navn, String materiale) {
        return new PartikkelDefinisjon(navn, null, null, 1.0, materiale, 1, 0, 0, 0, 0);
    }

    private EffectDefinition burst(PartikkelDefinisjon p) {
        return new EffectDefinition("test", CosmeticType.HIT, Rarity.VANLIG,
                "<white>Test</white>", "STICK", null, BurstShape.KULE, 5, 1.0, null, p);
    }

    @Test
    void itemPartikkelUtenMaterialeBlirAvvist() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EffectFactory.bygg(burst(partikkel("ITEM", null))));
        assertTrue(e.getMessage().contains("ITEM"), "meldingen skal nevne partikkelen: " + e.getMessage());
    }

    @Test
    void blockPartikkelUtenMaterialeBlirAvvist() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EffectFactory.bygg(burst(partikkel("BLOCK", null))));
        assertTrue(e.getMessage().contains("BLOCK"), "meldingen skal nevne partikkelen: " + e.getMessage());
    }

    @Test
    void itemPartikkelMedGyldigMaterialeByggerSeg() {
        CosmeticEffect effekt = assertDoesNotThrow(
                () -> EffectFactory.bygg(burst(partikkel("ITEM", "DIAMOND"))));
        assertTrue(effekt instanceof BurstEffect);
    }

    @Test
    void ukjentPartikkelBlirAvvist() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EffectFactory.bygg(burst(partikkel("IKKE_EN_PARTIKKEL", null))));
        assertTrue(e.getMessage().contains("IKKE_EN_PARTIKKEL"),
                "meldingen skal nevne den ukjente verdien: " + e.getMessage());
    }

    @Test
    void ukjentMaterialeBlirAvvist() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EffectFactory.bygg(burst(partikkel("ITEM", "IKKE_ET_MATERIALE"))));
        assertTrue(e.getMessage().contains("IKKE_ET_MATERIALE"),
                "meldingen skal nevne den ukjente verdien: " + e.getMessage());
    }

    // Merk: en test som løser "entity.wither.spawn" via Registry.SOUNDS ble
    // forsøkt, men Registry.SOUNDS krever en kjørende server for å bli
    // populert (ExceptionInInitializerError / IllegalStateException i en
    // headless test-JVM). Droppet per instruksjon; lydoppslag verifiseres
    // manuelt på server i stedet.
}
