package com.learningplatform.sharedkernel;

/** The requested thing does not exist, or is not visible to this actor. A future HTTP layer maps it to 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
