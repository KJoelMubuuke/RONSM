package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** The audit log of important administrative actions (SRS 7.3, 10.1 "AuditLogs"), kept in memory for now. */
public final class InMemoryAuditTrail implements AuditTrail {

    private final List<AuditEntry> entries = new CopyOnWriteArrayList<>();

    @Override
    public void record(AuditEntry entry) {
        entries.add(entry);
    }

    /** Oldest first. */
    public List<AuditEntry> entries() {
        return List.copyOf(entries);
    }
}
