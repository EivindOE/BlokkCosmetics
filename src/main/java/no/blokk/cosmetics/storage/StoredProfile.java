package no.blokk.cosmetics.storage;

import java.util.UUID;

/**
 * Én rad i cosmetic_profiles.
 *
 * <p>Kun <em>valg</em> lagres. Opplåsning er permissions, så det finnes ingen
 * unlocks-tabell — kista tildeler tilgang via LuckPerms og rører aldri denne
 * databasen.
 *
 * @param ambient id på valgt ambient-kosmetikk, eller null
 * @param hit     id på valgt treffeffekt, eller null
 * @param death   id på valgt dødseffekt, eller null
 */
public record StoredProfile(
        UUID uuid,
        String ambient,
        String hit,
        String death,
        boolean skjulAndre,
        long oppdatert) {
}
