package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The running system keeps its data in PostgreSQL (SRS 7.3), and starting it again sets nothing up twice. */
class DatabaseApiTest extends ApiTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    List<ApplicationRunner> startUpTasks;

    private JdbcClient database() {
        return JdbcClient.create(dataSource);
    }

    @Test
    void aUserRegisteredThroughTheApiIsStoredInPostgreSQL() { // FR-001
        String contact = registered();

        assertEquals(1, database().sql("select count(*) from accounts.user_account where contact = :contact")
                .param("contact", contact).query(Long.class).single());
    }

    /** A-12, A-01: every start after the first finds the administrator and the curriculum already there. */
    @Test
    void startingAgainOnTheSameDatabaseSetsNothingUpTwice() throws Exception {
        assertFalse(startUpTasks.isEmpty());

        for (ApplicationRunner task : startUpTasks) {
            task.run(new DefaultApplicationArguments());
        }

        assertEquals(6, database().sql("select count(*) from curriculum.education_level").query(Long.class).single()); // S1-S6
        signIn(ADMIN); // the first administrator is unchanged
    }
}
