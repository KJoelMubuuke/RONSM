package com.learningplatform.bootstrap.storage;

import com.learningplatform.bootstrap.JdbcAuditTrail;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The audit trail of administrative actions, kept in PostgreSQL (SRS 7.3, 17.2). */
class PostgresAuditTrailTest {

    private static final Instant NOW = Instant.parse("2026-03-02T07:00:00Z");

    private final JdbcAuditTrail audit = new JdbcAuditTrail(TestDatabase.jdbc());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Test
    void anEntryKeepsEveryField() {
        AuditEntry entry = new AuditEntry(UserId.generate(), "PUBLISH", "lesson:42", NOW);

        audit.record(entry);

        assertEquals(List.of(entry), audit.entries());
    }

    @Test
    void entriesComeBackOldestFirst() {
        UserId admin = UserId.generate();
        AuditEntry first = new AuditEntry(admin, "APPROVE", "guide:1", NOW);
        AuditEntry second = new AuditEntry(admin, "PUBLISH", "guide:1", NOW.plusSeconds(1));
        AuditEntry third = new AuditEntry(admin, "SET_PRICE", "guide:1", NOW.plusSeconds(2));

        audit.record(first);
        audit.record(second);
        audit.record(third);

        assertEquals(List.of(first, second, third), audit.entries());
    }

    @Test
    void entriesOutliveTheObjectThatWroteThem() { // SRS 7.3: the log must survive a restart
        AuditEntry entry = new AuditEntry(UserId.generate(), "ASSIGN_ROLE", "user:7", NOW);
        audit.record(entry);

        assertEquals(List.of(entry), new JdbcAuditTrail(TestDatabase.jdbc()).entries());
    }
}
