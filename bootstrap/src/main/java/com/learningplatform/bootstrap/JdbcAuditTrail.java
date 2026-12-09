package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The audit trail in PostgreSQL, table {@code platform.audit_entry} (SRS 7.3, 17.2). Entries are never changed. */
public final class JdbcAuditTrail implements AuditLog {

    private final JdbcClient jdbc;

    public JdbcAuditTrail(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void record(AuditEntry entry) {
        jdbc.sql("""
                        insert into platform.audit_entry (actor, action, target, occurred_at)
                        values (:actor, :action, :target, :occurredAt)""")
                .param("actor", entry.actor().value())
                .param("action", entry.action())
                .param("target", entry.target())
                .param("occurredAt", OffsetDateTime.ofInstant(entry.occurredAt(), ZoneOffset.UTC))
                .update();
    }

    @Override
    public List<AuditEntry> entries() {
        return jdbc.sql("select actor, action, target, occurred_at from platform.audit_entry order by position")
                .query((row, number) -> new AuditEntry(
                        new UserId(row.getObject("actor", UUID.class)),
                        row.getString("action"),
                        row.getString("target"),
                        row.getObject("occurred_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
