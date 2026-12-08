package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.DomainEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InMemoryEventBusTest {

    private record Ping(Instant occurredAt) implements DomainEvent { }

    private record Pong(Instant occurredAt) implements DomainEvent { }

    private final InMemoryEventBus bus = new InMemoryEventBus();
    private final List<String> calls = new ArrayList<>();
    private final Ping ping = new Ping(Instant.parse("2026-03-01T08:00:00Z"));

    @Test
    void anEventReachesEveryHandlerOfItsTypeInSubscriptionOrder() {
        bus.subscribe(Ping.class, event -> calls.add("first"));
        bus.subscribe(Ping.class, event -> calls.add("second"));

        bus.publish(ping);

        assertEquals(List.of("first", "second"), calls);
    }

    @Test
    void handlersOfOtherEventTypesAreNotCalled() {
        bus.subscribe(Pong.class, event -> calls.add("pong"));

        bus.publish(ping);

        assertEquals(List.of(), calls);
    }

    @Test
    void handlersReceiveTheEventItself() {
        List<Ping> received = new ArrayList<>();
        bus.subscribe(Ping.class, received::add);

        bus.publish(ping);

        assertEquals(List.of(ping), received);
    }

    @Test
    void everyPublishedEventIsKeptForDebugging() {
        bus.publish(ping);

        assertEquals(List.of(ping), bus.published());
    }
}
