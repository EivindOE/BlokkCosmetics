package no.blokk.cosmetics.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.storage.StoredProfile;
import org.junit.jupiter.api.Test;

class PlayerCosmeticProfileTest {

    private final UUID id = UUID.randomUUID();

    @Test
    void nyProfilHarIngenValg() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        for (CosmeticType t : CosmeticType.values()) {
            assertTrue(p.valg(t).isEmpty(), t + " skulle vært tom");
        }
        assertFalse(p.skjulAndre());
    }

    @Test
    void nyProfilErIkkeSkitten() {
        assertFalse(new PlayerCosmeticProfile(id).erSkitten(),
                "en uendret profil skal ikke utløse en database-skriving");
    }

    @Test
    void velgSetterValgetOgMarkererSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "smaragd_spiral");
        assertEquals("smaragd_spiral", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertTrue(p.erSkitten());
    }

    @Test
    void aaVelgeSammeIgjenMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", null, null, false, 0L));
        p.velg(CosmeticType.AMBIENT, "a");
        assertFalse(p.erSkitten(), "et valg uten endring skal ikke gi unødig skriving");
    }

    @Test
    void typerErUavhengige() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.velg(CosmeticType.HIT, "h");
        assertEquals("a", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertEquals("h", p.valg(CosmeticType.HIT).orElseThrow());
        assertTrue(p.valg(CosmeticType.DEATH).isEmpty());
    }

    @Test
    void fjernTommerValgetOgMarkererSkittent() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", null, null, false, 0L));
        p.fjern(CosmeticType.AMBIENT);
        assertTrue(p.valg(CosmeticType.AMBIENT).isEmpty());
        assertTrue(p.erSkitten());
    }

    @Test
    void aaFjerneEtTomtValgMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.fjern(CosmeticType.AMBIENT);
        assertFalse(p.erSkitten());
    }

    @Test
    void skjulAndreKanSlaasPaa() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.settSkjulAndre(true);
        assertTrue(p.skjulAndre());
        assertTrue(p.erSkitten());
    }

    @Test
    void sammeSkjulVerdiMarkererIkkeSkittent() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.settSkjulAndre(false);
        assertFalse(p.erSkitten());
    }

    @Test
    void fraLagretGjenoppretterAlt() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", "h", "d", true, 99L));
        assertEquals("a", p.valg(CosmeticType.AMBIENT).orElseThrow());
        assertEquals("h", p.valg(CosmeticType.HIT).orElseThrow());
        assertEquals("d", p.valg(CosmeticType.DEATH).orElseThrow());
        assertTrue(p.skjulAndre());
        assertFalse(p.erSkitten(), "en nettopp lastet profil er ikke endret");
    }

    @Test
    void tilLagretGjengirValgene() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.settSkjulAndre(true);

        StoredProfile s = p.tilLagret(555L);
        assertEquals(id, s.uuid());
        assertEquals("a", s.ambient());
        assertTrue(s.skjulAndre());
        assertEquals(555L, s.oppdatert());
    }

    @Test
    void tilLagretNullstillerSkittentFlagget() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        p.tilLagret(1L);
        assertFalse(p.erSkitten(), "etter skriving skal profilen regnes som ren");
    }

    @Test
    void rundturenOverlagringBevarerAlt() {
        PlayerCosmeticProfile foer = new PlayerCosmeticProfile(id);
        foer.velg(CosmeticType.DEATH, "death_lyn");
        PlayerCosmeticProfile etter = PlayerCosmeticProfile.fraLagret(foer.tilLagret(1L));
        assertEquals("death_lyn", etter.valg(CosmeticType.DEATH).orElseThrow());
    }

    @Test
    void merkSkittenGjoerProfilenSkittenIgjen() {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(id);
        p.velg(CosmeticType.AMBIENT, "a");
        assertTrue(p.erSkitten());
        p.tilLagret(1L);
        assertFalse(p.erSkitten(), "tilLagret skal nullstille flagget");
        p.merkSkitten();
        assertTrue(p.erSkitten(), "merkSkitten skal markere profilen skitten igjen");
    }

    @Test
    void merkSkittenPaaRenProfilMarkererSkittent() {
        PlayerCosmeticProfile p = PlayerCosmeticProfile.fraLagret(
                new StoredProfile(id, "a", null, null, false, 0L));
        assertFalse(p.erSkitten(), "en nettopp lastet profil er ren");
        p.merkSkitten();
        assertTrue(p.erSkitten(), "merkSkitten skal gjøre en ren profil skitten");
    }
}
