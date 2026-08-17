package no.blokk.cosmetics.player;

import java.util.UUID;

/**
 * Validerer en spillers valg mot katalogen og permissions.
 *
 * <p>Ligger bak et grensesnitt fordi {@link ProfileManager} lever gjennom
 * reloads mens katalogen bygges på nytt, og fordi ProfileManager da kan testes
 * uten Bukkit.
 */
@FunctionalInterface
public interface ValgRydder {

    /** Rydder ingenting. Brukes før wiring er ferdig, og i tester. */
    ValgRydder INGEN = (uuid, profil) -> false;

    /**
     * Rydder ugyldige valg i profilen.
     *
     * @return true hvis noe ble endret og profilen bør lagres
     */
    boolean rydd(UUID uuid, PlayerCosmeticProfile profil);
}
