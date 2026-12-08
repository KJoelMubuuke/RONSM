package com.learningplatform.sharedkernel;

/** Port for recording administrative actions. Implemented in the bootstrap module. */
@FunctionalInterface
public interface AuditTrail {
    void record(AuditEntry entry);
}
