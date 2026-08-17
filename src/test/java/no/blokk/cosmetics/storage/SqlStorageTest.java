package no.blokk.cosmetics.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqlStorageTest {

    @TempDir
    Path mappe;

    private HikariDataSource kilde;
    private SqlStorage lagring;

    @BeforeEach
    void settOpp() throws SQLException {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:sqlite:" + mappe.resolve("test.db"));
        cfg.setMaximumPoolSize(1);
        kilde = new HikariDataSource(cfg);
        lagring = new SqlStorage(SqlDialect.SQLITE, kilde);
        lagring.initialiser();
    }

    @AfterEach
    void riv() {
        lagring.close();
        kilde.close();
    }

    @Test
    void ukjentSpillerGirTomtResultat() throws SQLException {
        assertTrue(lagring.last(UUID.randomUUID()).isEmpty());
    }

    @Test
    void lagreOgLastGirSammeVerdier() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "smaragd_spiral", "hit_blod",
                "death_lyn", true, 12_345L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertEquals(id, hentet.uuid());
        assertEquals("smaragd_spiral", hentet.ambient());
        assertEquals("hit_blod", hentet.hit());
        assertEquals("death_lyn", hentet.death());
        assertTrue(hentet.skjulAndre());
        assertEquals(12_345L, hentet.oppdatert());
    }

    @Test
    void nullValgLagresSomNull() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, null, null, null, false, 1L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertNull(hentet.ambient());
        assertNull(hentet.hit());
        assertNull(hentet.death());
        assertFalse(hentet.skjulAndre());
    }

    @Test
    void lagringOverskriverEksisterendeRad() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "foerste", null, null, false, 1L));
        lagring.lagre(new StoredProfile(id, "andre", null, null, true, 2L));

        StoredProfile hentet = lagring.last(id).orElseThrow();
        assertEquals("andre", hentet.ambient());
        assertTrue(hentet.skjulAndre());
        assertEquals(2L, hentet.oppdatert());
    }

    @Test
    void spillereErIsolerte() throws SQLException {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        lagring.lagre(new StoredProfile(a, "a_valg", null, null, false, 1L));
        lagring.lagre(new StoredProfile(b, "b_valg", null, null, false, 1L));

        assertEquals("a_valg", lagring.last(a).orElseThrow().ambient());
        assertEquals("b_valg", lagring.last(b).orElseThrow().ambient());
    }

    @Test
    void initialiserErIdempotent() throws SQLException {
        // Kjøres ved hver oppstart; må tåle at tabellen finnes fra før.
        lagring.initialiser();
        lagring.initialiser();
        assertTrue(lagring.last(UUID.randomUUID()).isEmpty());
    }

    @Test
    void dataOverleverEnNyTilkobling() throws SQLException {
        UUID id = UUID.randomUUID();
        lagring.lagre(new StoredProfile(id, "varig", null, null, false, 1L));
        lagring.close();

        SqlStorage ny = new SqlStorage(SqlDialect.SQLITE, kilde);
        ny.initialiser();
        Optional<StoredProfile> hentet = ny.last(id);
        assertEquals("varig", hentet.orElseThrow().ambient());
        ny.close();
    }

    @Test
    void beggeDialekterHarSqlSomIkkeErTom() {
        for (SqlDialect d : SqlDialect.values()) {
            assertFalse(d.ddl().isBlank(), d + " mangler DDL");
            assertFalse(d.upsert().isBlank(), d + " mangler upsert");
        }
    }
}
