package com.learningplatform.bootstrap.storage;

import com.learningplatform.bootstrap.DatabaseMigrations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import javax.sql.DataSource;

/**
 * One throwaway PostgreSQL 16 in Docker for every storage test in this run, with every module's tables created.
 * Testcontainers removes the container when the tests end; no installed database is touched.
 */
final class TestDatabase {

    private static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer("postgres:16-alpine");
    private static DataSource dataSource;

    private TestDatabase() {
    }

    static synchronized DataSource dataSource() {
        if (dataSource == null) {
            CONTAINER.start();
            dataSource = new DriverManagerDataSource(CONTAINER.getJdbcUrl(), CONTAINER.getUsername(), CONTAINER.getPassword());
            DatabaseMigrations.migrate(dataSource);
        }
        return dataSource;
    }

    static JdbcClient jdbc() {
        return JdbcClient.create(dataSource());
    }

    /** Empties every module's tables (not the migration history), so each test starts from nothing. */
    static void reset() {
        List<String> tables = jdbc().sql("""
                        select table_schema || '.' || table_name from information_schema.tables
                        where table_schema in (:schemas) and table_name <> 'flyway_schema_history'
                          and table_type = 'BASE TABLE'""")
                .param("schemas", DatabaseMigrations.SCHEMAS)
                .query(String.class).list();
        if (!tables.isEmpty()) {
            jdbc().sql("truncate table " + String.join(", ", tables)).update();
        }
    }
}
