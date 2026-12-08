package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.EventPublisher;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Delivers domain events to the modules that subscribed to them, synchronously and in subscription order.
 * <p>
 * Synchronous delivery keeps debugging simple: a handler runs inside the call that published the event, so a
 * stack trace shows the whole chain, and an exception in a handler reaches the caller instead of being lost.
 * A message broker or an outbox can replace this class later without changing any module.
 */
public final class InMemoryEventBus implements EventPublisher {

    private record Subscription<E extends DomainEvent>(Class<E> type, Consumer<? super E> handler) {

        void deliver(DomainEvent event) {
            if (type.isInstance(event)) {
                handler.accept(type.cast(event));
            }
        }
    }

    private final List<Subscription<?>> subscriptions = new CopyOnWriteArrayList<>();
    private final List<DomainEvent> published = new CopyOnWriteArrayList<>();

    public <E extends DomainEvent> void subscribe(Class<E> type, Consumer<? super E> handler) {
        subscriptions.add(new Subscription<>(type, handler));
    }

    @Override
    public void publish(DomainEvent event) {
        published.add(event);
        for (Subscription<?> subscription : subscriptions) {
            subscription.deliver(event);
        }
    }

    /** Every event published so far, oldest first. Handy in a debugger or a test. */
    public List<DomainEvent> published() {
        return List.copyOf(published);
    }
}
