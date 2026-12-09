package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;

import java.util.List;

/**
 * The audit trail as the platform sees it: modules only write to it (through {@link AuditTrail}), while
 * administrators and debugging also read it (SRS 7.3).
 */
public interface AuditLog extends AuditTrail {

    /** Oldest first. */
    List<AuditEntry> entries();
}
