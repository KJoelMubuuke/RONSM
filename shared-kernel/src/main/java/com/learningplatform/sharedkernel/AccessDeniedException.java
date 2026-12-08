package com.learningplatform.sharedkernel;

/**
 * The actor is not allowed to do this (wrong role, not the owner, no entitlement, bad credentials).
 * A future HTTP layer maps it to 401/403.
 */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
