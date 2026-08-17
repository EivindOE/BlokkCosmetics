package no.blokk.cosmetics.player;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import no.blokk.cosmetics.api.CosmeticType;
import no.blokk.cosmetics.storage.StoredProfile;

/**
 * En spillers valg, i minnet.
 *
 * <p>Rendering leser herfra og aldri fra databasen. Skittent-flagget gjør at vi
 * kun skriver når noe faktisk er endret — uten det ville hver quit gitt en
 * unødig spørring.
 *
 * <p>Bukkit-fri og kun ment for hovedtråden.
 */
public final class PlayerCosmeticProfile {

    private final UUID uuid;
    private final Map<CosmeticType, String> valg = new EnumMap<>(CosmeticType.class);
    private boolean skjulAndre;
    private boolean skitten;

    public PlayerCosmeticProfile(UUID uuid) {
        this.uuid = uuid;
    }

    public static PlayerCosmeticProfile fraLagret(StoredProfile lagret) {
        PlayerCosmeticProfile p = new PlayerCosmeticProfile(lagret.uuid());
        settHvisSatt(p.valg, CosmeticType.AMBIENT, lagret.ambient());
        settHvisSatt(p.valg, CosmeticType.HIT, lagret.hit());
        settHvisSatt(p.valg, CosmeticType.DEATH, lagret.death());
        p.skjulAndre = lagret.skjulAndre();
        p.skitten = false;
        return p;
    }

    public UUID uuid() {
        return uuid;
    }

    public Optional<String> valg(CosmeticType type) {
        return Optional.ofNullable(valg.get(type));
    }

    public void velg(CosmeticType type, String id) {
        if (Objects.equals(valg.get(type), id)) {
            return;
        }
        valg.put(type, id);
        skitten = true;
    }

    public void fjern(CosmeticType type) {
        if (valg.remove(type) != null) {
            skitten = true;
        }
    }

    public boolean skjulAndre() {
        return skjulAndre;
    }

    public void settSkjulAndre(boolean verdi) {
        if (skjulAndre != verdi) {
            skjulAndre = verdi;
            skitten = true;
        }
    }

    public boolean erSkitten() {
        return skitten;
    }

    /** Marker profilen som endret igjen etter en mislykket skriving. */
    public void merkSkitten() {
        skitten = true;
    }

    /** Bygger en lagringsrad og markerer profilen som ren. */
    public StoredProfile tilLagret(long naa) {
        skitten = false;
        return new StoredProfile(
                uuid,
                valg.get(CosmeticType.AMBIENT),
                valg.get(CosmeticType.HIT),
                valg.get(CosmeticType.DEATH),
                skjulAndre,
                naa);
    }

    private static void settHvisSatt(Map<CosmeticType, String> kart,
                                     CosmeticType type, String verdi) {
        if (verdi != null && !verdi.isBlank()) {
            kart.put(type, verdi);
        }
    }
}
