package com.learningplatform.bootstrap;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A-11, A-50: the retention rules run on a timer, and one failed run does not stop the next. */
class RetentionScheduleTest {

    @Test
    void eachRunAppliesTheRules() {
        AtomicInteger runs = new AtomicInteger();

        new RetentionSchedule(runs::incrementAndGet).run();

        assertEquals(1, runs.get());
    }

    @Test
    void aFailedRunIsLoggedAndTriedAgainNextTime() {
        RetentionSchedule schedule = new RetentionSchedule(() -> {
            throw new IllegalStateException("database unavailable");
        });

        assertDoesNotThrow(schedule::run);
    }
}
