package no.blokk.cosmetics.storage;

import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/**
 * Blokkerende lagringsgrensesnitt.
 *
 * <p>Kallere har ansvar for å kjøre utenfor hovedtråden. ProfileManager er den
 * eneste kalleren og gjør nettopp det.
 */
public interface Storage extends AutoCloseable {

    void initialiser() throws SQLException;

    Optional<StoredProfile> last(UUID uuid) throws SQLException;

    void lagre(StoredProfile profil) throws SQLException;

    @Override
    void close();
}
