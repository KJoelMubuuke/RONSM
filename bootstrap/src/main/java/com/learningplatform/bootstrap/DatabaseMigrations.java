package com.learningplatform.bootstrap;

import org.flywaydb.core.Flyway;

import javax.sql.DataSource;
import java.util.List;

/**
 * Creates and updates the tables. Each module owns one PostgreSQL schema, named after it, with its own Flyway
 * history, so a module can change its tables without touching another's. A module's scripts live in that module,
 * under {@code src/main/resources/db/migration/<schema>/}, named {@code V1__what_it_does.sql}, {@code V2__...}.
 * <p>
 * Modules refer to each other's data by id only: there are no foreign keys between schemas, just as there are no
 * imports between modules' internals.
 */
public final class DatabaseMigrations {

    /** "platform" holds what belongs to no module (the audit trail); the rest follow the module order. */
    public static final List<String> SCHEMAS = List.of(
            "platform", "curriculum", "entitlements", "accounts", "content", "commerce", "learning", "support",
            "notifications");

    private DatabaseMigrations() {
    }

    /** Safe to run on every start: scripts that already ran are skipped. */
    public static void migrate(DataSource dataSource) {
        for (String schema : SCHEMAS) {
            Flyway.configure()
                    .dataSource(dataSource)
                    .schemas(schema)
                    .locations("classpath:db/migration/" + schema)
                    .failOnMissingLocations(false)
                    .load()
                    .migrate();
        }
    }
}
