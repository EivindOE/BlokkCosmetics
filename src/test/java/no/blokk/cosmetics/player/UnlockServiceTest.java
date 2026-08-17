package no.blokk.cosmetics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class UnlockServiceTest {

    @Test
    void byggerPermissionMedRiktigPrefiks() {
        assertEquals("blokkcosmetics.cosmetic.smaragd_spiral",
                UnlockService.permissionFor("smaragd_spiral"));
    }

    @Test
    void tvingerSmaaBokstaver() {
        // LuckPerms behandler permissions som små bokstaver; ellers ville
        // en id med store bokstaver aldri kunne låses opp.
        assertEquals("blokkcosmetics.cosmetic.void_helix",
                UnlockService.permissionFor("VOID_HELIX"));
    }

    @Test
    void wildcardErDokumentert() {
        assertEquals("blokkcosmetics.cosmetic.*", UnlockService.WILDCARD);
    }
}
