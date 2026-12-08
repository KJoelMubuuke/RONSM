package com.learningplatform.sharedkernel;

/**
 * The request clashes with existing data (e.g. an email already registered, a payment already in progress).
 * A future HTTP layer maps it to 409.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
