package com.learningplatform.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Runs the account retention rules (A-11, A-50) every hour, starting ten minutes after the server starts so the
 * start itself stays quick. A failed run is logged and the next run tries again.
 */
@Component
public class RetentionSchedule {

    private static final Logger log = LoggerFactory.getLogger(RetentionSchedule.class);

    private final Runnable rules;

    @Autowired
    public RetentionSchedule(Platform platform) {
        this(platform.retention()::apply);
    }

    RetentionSchedule(Runnable rules) {
        this.rules = Objects.requireNonNull(rules);
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    public void run() {
        try {
            rules.run();
        } catch (RuntimeException failure) {
            log.error("Account retention run failed; it runs again in an hour", failure);
        }
    }
}
