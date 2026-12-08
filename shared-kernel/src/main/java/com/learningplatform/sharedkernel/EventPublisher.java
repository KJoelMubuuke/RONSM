package com.learningplatform.sharedkernel;

/**
 * Port for announcing domain events. Modules depend on this interface;
 * the bootstrap module supplies the implementation (an in-memory, synchronous event bus).
 */
@FunctionalInterface
public interface EventPublisher {
    void publish(DomainEvent event);
}
