package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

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

    private long levels() {
        return database().sql("select count(*) from curriculum.education_level").query(Long.class).single();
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
        long levelsBefore = levels();

        for (ApplicationRunner task : startUpTasks) {
            task.run(new DefaultApplicationArguments());
        }

        // other tests share this database and may add classes of their own, so count only the seeded S1-S6
        assertEquals(levelsBefore, levels(), "starting again added classes");
        assertEquals(6, database().sql("select count(*) from curriculum.education_level where code in ('S1','S2','S3','S4','S5','S6')")
                .query(Long.class).single());
        signIn(ADMIN); // the first administrator is unchanged
    }

    /**
     * One request, one transaction: when a request fails part-way, nothing it changed is kept. Assigning a role
     * saves the account and then audits it (SRS 7.3, 17.2); here the database refuses the audit entry, so the role change
     * must be undone too.
     */
    @Test
    void aRequestThatFailsPartWayKeepsNoneOfItsChanges() {
        String adminToken = signIn(ADMIN);
        String token = signIn(registered());
        String userId = http.get("/api/auth/session", token).text("userId");
        database().sql("""
                alter table platform.audit_entry add constraint refuse_role_changes
                check (action <> 'ASSIGN_ROLE') not valid""").update();
        try {
            Http.Reply reply = http.put("/api/admin/users/" + userId + "/role", Map.of("role", "CONTENT_CREATOR"), adminToken);

            assertEquals(500, reply.status());
        } finally {
            database().sql("alter table platform.audit_entry drop constraint refuse_role_changes").update();
        }
        assertEquals("STUDENT", http.get("/api/auth/session", token).text("role"));
    }
}
