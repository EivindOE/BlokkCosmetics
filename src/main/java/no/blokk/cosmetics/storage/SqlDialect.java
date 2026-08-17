package no.blokk.cosmetics.storage;

/**
 * Dialektforskjellene, samlet ett sted. Resten av lagringslaget er felles.
 */
public enum SqlDialect {

    SQLITE("""
            CREATE TABLE IF NOT EXISTS cosmetic_profiles (
                uuid        CHAR(36)    NOT NULL PRIMARY KEY,
                ambient     VARCHAR(64),
                hit         VARCHAR(64),
                death       VARCHAR(64),
                hide_others INTEGER     NOT NULL DEFAULT 0,
                updated_at  BIGINT      NOT NULL
            )
            """,
            """
            INSERT INTO cosmetic_profiles (uuid, ambient, hit, death, hide_others, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                ambient     = excluded.ambient,
                hit         = excluded.hit,
                death       = excluded.death,
                hide_others = excluded.hide_others,
                updated_at  = excluded.updated_at
            """),

    MYSQL("""
            CREATE TABLE IF NOT EXISTS cosmetic_profiles (
                uuid        CHAR(36)    NOT NULL PRIMARY KEY,
                ambient     VARCHAR(64) NULL,
                hit         VARCHAR(64) NULL,
                death       VARCHAR(64) NULL,
                hide_others TINYINT     NOT NULL DEFAULT 0,
                updated_at  BIGINT      NOT NULL
            )
            """,
            """
            INSERT INTO cosmetic_profiles (uuid, ambient, hit, death, hide_others, updated_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                ambient     = VALUES(ambient),
                hit         = VALUES(hit),
                death       = VALUES(death),
                hide_others = VALUES(hide_others),
                updated_at  = VALUES(updated_at)
            """);

    private final String ddl;
    private final String upsert;

    SqlDialect(String ddl, String upsert) {
        this.ddl = ddl;
        this.upsert = upsert;
    }

    public String ddl() {
        return ddl;
    }

    public String upsert() {
        return upsert;
    }
}
