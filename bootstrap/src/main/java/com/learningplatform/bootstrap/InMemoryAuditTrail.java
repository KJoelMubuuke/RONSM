package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.AuditEntry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The audit log of important administrative actions (SRS 7.3, 10.1 "AuditLogs"), kept in memory (journey tests and debugging). */
public final class InMemoryAuditTrail implements AuditLog {

    private final List<AuditEntry> entries = new CopyOnWriteArrayList<>();

    @Override
    public void record(AuditEntry entry) {
        entries.add(entry);
    }

    @Override
    public List<AuditEntry> entries() {
        return List.copyOf(entries);
    }
}
