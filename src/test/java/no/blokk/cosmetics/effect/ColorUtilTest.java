package no.blokk.cosmetics.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColorUtilTest {

    @Test
    void leserHexMedFirkant() {
        assertEquals(0x39FF14, ColorUtil.fraHex("#39FF14"));
    }

    @Test
    void leserHexUtenFirkant() {
        assertEquals(0x39FF14, ColorUtil.fraHex("39FF14"));
    }

    @Test
    void erUfoelsomForStoreOgSmaaBokstaver() {
        assertEquals(ColorUtil.fraHex("#abcdef"), ColorUtil.fraHex("#ABCDEF"));
    }

    @Test
    void leserSvartOgHvitt() {
        assertEquals(0x000000, ColorUtil.fraHex("#000000"));
        assertEquals(0xFFFFFF, ColorUtil.fraHex("#FFFFFF"));
    }

    @Test
    void avviserForKortHex() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("#FFF"));
    }

    @Test
    void avviserSoeppel() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("#ZZZZZZ"));
    }

    @Test
    void avviserTom() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex(""));
    }

    @Test
    void avviserNull() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex(null));
    }

    @Test
    void regnbueStarterPaaRoedt() {
        assertEquals(0xFF0000, ColorUtil.regnbue(0.0));
    }

    @Test
    void regnbueTreffserGroenntPaaEnTredel() {
        assertEquals(0x00FF00, ColorUtil.regnbue(Math.TAU / 3.0));
    }

    @Test
    void regnbueTreffserBlaattPaaToTredeler() {
        assertEquals(0x0000FF, ColorUtil.regnbue(2.0 * Math.TAU / 3.0));
    }

    @Test
    void regnbueGaarRundt() {
        assertEquals(ColorUtil.regnbue(0.3), ColorUtil.regnbue(0.3 + Math.TAU));
    }

    @Test
    void regnbueTaalerNegativFase() {
        int farge = ColorUtil.regnbue(-1.0);
        assertTrue(farge >= 0 && farge <= 0xFFFFFF, "fargen skal være innenfor RGB");
    }

    @Test
    void avviserNegativtFortegn() {
        // Seks tegn, men Integer.parseInt ville godtatt fortegnet og gitt et negativt tall.
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("-FFFFF"));
    }

    @Test
    void avviserPositivtFortegn() {
        assertThrows(IllegalArgumentException.class, () -> ColorUtil.fraHex("+3456A"));
    }
}
