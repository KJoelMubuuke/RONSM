package com.learningplatform.bootstrap.storage;

import com.learningplatform.bootstrap.DatabaseMigrations;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each module owns its tables in its own PostgreSQL schema, created and updated by Flyway (SRS 10.1). */
class DatabaseMigrationsTest {

    @Test
    void everyModuleHasItsOwnSchema() {
        List<String> schemas = TestDatabase.jdbc()
                .sql("select schema_name from information_schema.schemata").query(String.class).list();

        assertTrue(schemas.containsAll(DatabaseMigrations.SCHEMAS), schemas.toString());
    }

    @Test
    void everySchemaKeepsItsOwnMigrationHistory() { // modules can change their tables independently
        for (String schema : DatabaseMigrations.SCHEMAS) {
            Integer histories = TestDatabase.jdbc().sql("""
                            select count(*) from information_schema.tables
                            where table_schema = :schema and table_name = 'flyway_schema_history'""")
                    .param("schema", schema).query(Integer.class).single();
            assertEquals(1, histories, schema);
        }
    }

    @Test
    void migratingAgainChangesNothing() { // every start of the application runs the migrations
        assertDoesNotThrow(() -> DatabaseMigrations.migrate(TestDatabase.dataSource()));
    }
}
