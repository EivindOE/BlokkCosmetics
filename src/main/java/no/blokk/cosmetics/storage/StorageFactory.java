package no.blokk.cosmetics.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.File;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;

/** Bygger riktig lagring ut fra config.yml. */
public final class StorageFactory {

    private StorageFactory() {
    }

    public static Storage opprett(ConfigurationSection lagring, File datamappe) {
        String type = lagring == null
                ? "SQLITE"
                : lagring.getString("type", "SQLITE").toUpperCase(Locale.ROOT);

        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("BlokkCosmetics");
        SqlDialect dialekt;

        if ("MYSQL".equals(type)) {
            ConfigurationSection m = lagring.getConfigurationSection("mysql");
            if (m == null) {
                throw new IllegalStateException(
                        "storage.type er MYSQL, men storage.mysql-seksjonen mangler");
            }
            dialekt = SqlDialect.MYSQL;
            cfg.setJdbcUrl("jdbc:mysql://" + m.getString("host", "localhost")
                    + ":" + m.getInt("port", 3306)
                    + "/" + m.getString("database", "blokkcosmetics")
                    + "?useSSL=false&allowPublicKeyRetrieval=true");
            cfg.setUsername(m.getString("username", "root"));
            cfg.setPassword(m.getString("password", ""));
            cfg.setMaximumPoolSize(Math.max(1, m.getInt("pool-size", 6)));
        } else {
            dialekt = SqlDialect.SQLITE;
            if (!datamappe.exists() && !datamappe.mkdirs()) {
                throw new IllegalStateException(
                        "kunne ikke opprette datamappen " + datamappe);
            }
            cfg.setJdbcUrl("jdbc:sqlite:" + new File(datamappe, "data.db"));
            // SQLite tåler ikke skriving fra flere tilkoblinger samtidig.
            cfg.setMaximumPoolSize(1);
        }

        HikariDataSource kilde = new HikariDataSource(cfg);
        return new PoolEiendeLagring(new SqlStorage(dialekt, kilde), kilde);
    }

    /** Wrapper som sørger for at poolen faktisk lukkes ved nedkobling. */
    private record PoolEiendeLagring(SqlStorage delegat, HikariDataSource kilde)
            implements Storage {

        @Override
        public void initialiser() throws SQLException {
            delegat.initialiser();
        }

        @Override
        public Optional<StoredProfile> last(UUID uuid) throws SQLException {
            return delegat.last(uuid);
        }

        @Override
        public void lagre(StoredProfile profil) throws SQLException {
            delegat.lagre(profil);
        }

        @Override
        public void close() {
            delegat.close();
            kilde.close();
        }
    }
}
