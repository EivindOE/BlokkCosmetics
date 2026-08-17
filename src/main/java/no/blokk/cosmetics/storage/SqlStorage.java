package no.blokk.cosmetics.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;

/** Felles JDBC-implementasjon for SQLite og MySQL. */
public final class SqlStorage implements Storage {

    private static final String SELECT =
            "SELECT ambient, hit, death, hide_others, updated_at "
            + "FROM cosmetic_profiles WHERE uuid = ?";

    private final SqlDialect dialekt;
    private final DataSource kilde;

    public SqlStorage(SqlDialect dialekt, DataSource kilde) {
        this.dialekt = dialekt;
        this.kilde = kilde;
    }

    @Override
    public void initialiser() throws SQLException {
        try (Connection c = kilde.getConnection();
             Statement s = c.createStatement()) {
            s.executeUpdate(dialekt.ddl());
        }
    }

    @Override
    public Optional<StoredProfile> last(UUID uuid) throws SQLException {
        try (Connection c = kilde.getConnection();
             PreparedStatement p = c.prepareStatement(SELECT)) {
            p.setString(1, uuid.toString());
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                return Optional.of(new StoredProfile(
                        uuid,
                        r.getString("ambient"),
                        r.getString("hit"),
                        r.getString("death"),
                        r.getInt("hide_others") != 0,
                        r.getLong("updated_at")));
            }
        }
    }

    @Override
    public void lagre(StoredProfile profil) throws SQLException {
        try (Connection c = kilde.getConnection();
             PreparedStatement p = c.prepareStatement(dialekt.upsert())) {
            p.setString(1, profil.uuid().toString());
            p.setString(2, profil.ambient());
            p.setString(3, profil.hit());
            p.setString(4, profil.death());
            p.setInt(5, profil.skjulAndre() ? 1 : 0);
            p.setLong(6, profil.oppdatert());
            p.executeUpdate();
        }
    }

    @Override
    public void close() {
        // Poolen eies av den som opprettet den (StorageFactory), og lukkes der.
    }
}
